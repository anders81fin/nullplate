package io.github.anders81fin.nullplate.data

import android.content.Context
import io.github.anders81fin.nullplate.domain.FastEntry
import io.github.anders81fin.nullplate.domain.FastingState
import io.github.anders81fin.nullplate.domain.computeStreak
import io.github.anders81fin.nullplate.domain.countedFasts
import io.github.anders81fin.nullplate.domain.finishFast
import io.github.anders81fin.nullplate.domain.longestFasts
import io.github.anders81fin.nullplate.domain.recentFasts
import io.github.anders81fin.nullplate.domain.resolveStart
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class FastingStatus(
    val state: FastingState = FastingState(),
    val streak: Int = 0,
    val lastEnd: Long = 0,
    val recent: List<FastEntry> = emptyList(),
    val longest: List<FastEntry> = emptyList(),
)

/**
 * The eating window is counting up from the last completed fast.
 *
 * Every surface — screen, widget, ongoing notification, nudge scheduler —
 * needs this same question answered, so it is defined once here. Spelling it
 * out in each of them is how one of them ends up forgetting [FastingState.idle]
 * and quietly keeps counting after the user stopped the clock.
 */
val FastingStatus.eatingWindowOpen: Boolean
    get() = !state.fasting && !state.idle && lastEnd > 0

/** Something is on the clock: either a fast or an open eating window. */
val FastingStatus.counting: Boolean
    get() = state.fasting || eatingWindowOpen

fun nowEpochSeconds(): Long = System.currentTimeMillis() / 1000

/** The status as the surfaces see it: only the fasts that count. */
fun fastingStatus(state: FastingState, history: List<FastEntry>): FastingStatus {
    val entries = countedFasts(history)
    return FastingStatus(
        state = state,
        streak = computeStreak(entries),
        // The newest entry as written, not the largest end — the Python
        // backend read entries[-1] and the eating window counts from there.
        lastEnd = entries.lastOrNull()?.end ?: 0,
        recent = recentFasts(entries),
        longest = longestFasts(entries),
    )
}

// One writer at a time, across every repository instance: ending a fast and
// moving its start each read before they write, and interleaved they could log a
// fast twice or with its old start.
private val writes = Mutex()

class FastingRepository(context: Context) {
    private val appContext = context.applicationContext

    val status: Flow<FastingStatus> =
        combine(appContext.stateDataStore.data, appContext.historyDataStore.data, ::fastingStatus)

    suspend fun start(targetHours: Double, now: Long = nowEpochSeconds()): Unit = writes.withLock {
        appContext.stateDataStore.updateData { state ->
            if (state.fasting) state
            else FastingState(
                fasting = true,
                startedAt = now,
                targetHours = targetHours,
                idle = false,
            )
        }
    }

    suspend fun setTarget(targetHours: Double): Unit = writes.withLock {
        appContext.stateDataStore.updateData { it.copy(targetHours = targetHours) }
    }

    suspend fun exportBackup(): Backup = Backup(
        exportedAt = nowEpochSeconds(),
        state = appContext.stateDataStore.data.first(),
        history = appContext.historyDataStore.data.first(),
    )

    suspend fun importBackup(backup: Backup): Unit = writes.withLock {
        // Merged by start instant rather than replaced, so importing onto a
        // device that already has history cannot silently discard it.
        appContext.historyDataStore.updateData { existing ->
            (existing + backup.history).distinctBy { it.start }.sortedBy { it.end }
        }

        // A fast running on this device outranks whatever the file says.
        if (!appContext.stateDataStore.data.first().fasting) {
            appContext.stateDataStore.updateData { backup.state }
        }
    }

    suspend fun stop(now: Long = nowEpochSeconds()): Unit = writes.withLock {
        val state = appContext.stateDataStore.data.first()
        if (!state.fasting) return@withLock
        val finished = finishFast(state, now)
        finished.entry?.let { entry ->
            appContext.historyDataStore.updateData { it + entry }
        }
        appContext.stateDataStore.updateData { finished.state }
    }

    /** Correct when the running fast began. False if the time cannot be used. */
    suspend fun setStart(requested: Long, now: Long = nowEpochSeconds()): Boolean = writes.withLock {
        val lastEnd = status.first().lastEnd
        var accepted = false
        appContext.stateDataStore.updateData { state ->
            val start = if (state.fasting) {
                resolveStart(requested, state.startedAt, lastEnd, now)
            } else {
                null
            }
            accepted = start != null
            if (start == null) state else state.copy(startedAt = start)
        }
        accepted
    }

    /**
     * Stop the clock without recording anything.
     *
     * Two situations, one outcome: a running fast is discarded — it never
     * reaches history, so a mistaken start cannot pad the streak — and an open
     * eating window is simply closed. Kept separate from [stop] so that losing
     * a 20-hour fast always takes a deliberate second button.
     */
    suspend fun stopCounter(): Unit = writes.withLock {
        appContext.stateDataStore.updateData {
            it.copy(fasting = false, startedAt = 0, idle = true)
        }
    }
}
