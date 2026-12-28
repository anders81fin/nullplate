package io.github.anders81fin.nullplate.domain

/**
 * Anything shorter is not a fast: it is not logged, and entries like it that are
 * already in the history are ignored.
 */
const val MIN_FAST_HOURS = 12.0

/**
 * The entries that count. Applied when reading, never when storing: the stored
 * history keeps everything, so nothing is lost from it or from a backup.
 */
fun countedFasts(entries: List<FastEntry>): List<FastEntry> =
    entries.filter { it.actualHours >= MIN_FAST_HOURS }

/** What ending a fast leaves behind: the new state, and the entry to log, if any. */
data class FinishedFast(val state: FastingState, val entry: FastEntry?)

fun finishFast(state: FastingState, now: Long): FinishedFast {
    val entry = completedEntry(state, now).takeIf { it.actualHours >= MIN_FAST_HOURS }
    return FinishedFast(
        // A logged fast opens the eating window. A too-short one leaves the clock
        // stopped, the same outcome as discarding it.
        state = state.copy(fasting = false, startedAt = 0, idle = entry == null),
        entry = entry,
    )
}
