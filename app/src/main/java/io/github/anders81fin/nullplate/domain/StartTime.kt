package io.github.anders81fin.nullplate.domain

import java.time.Instant
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import kotlin.math.abs

/** How far back the start of a running fast may be moved. */
const val MAX_BACKDATE_SECONDS = 14L * 86_400

/** The moments a typed clock time can stand for, oldest first, and the default one. */
data class StartOptions(val candidates: List<Long>, val pick: Int)

/**
 * The start to store when [requested] is asked for, or null if it cannot be
 * honoured: in the future, before the previous fast ended, or too far back.
 */
fun resolveStart(requested: Long, current: Long, previousEnd: Long, now: Long): Long? {
    // The editor works in whole minutes; the stored times have seconds. The same
    // minute as now stored is no change, and must not be range checked: a fast
    // already older than the limit would otherwise be refused.
    if (requested / 60 == current / 60) return current

    // Likewise the minute the previous fast ended in means "when it ended".
    val start = if (requested < previousEnd && requested / 60 == previousEnd / 60) {
        previousEnd
    } else {
        requested
    }
    val earliest = maxOf(previousEnd, now - MAX_BACKDATE_SECONDS)
    return start.takeIf { it in earliest..now }
}

/**
 * Every usable moment reading [time] on the wall clock. The default is the
 * current start if that already reads the same -- saving an untouched time must
 * never move it -- and otherwise the one nearest to it.
 */
fun startCandidates(
    time: LocalTime,
    current: Long,
    previousEnd: Long,
    now: Long,
    zone: ZoneId,
): StartOptions {
    val today = Instant.ofEpochSecond(now).atZone(zone).toLocalDate()
    val candidates = (15 downTo 0).flatMap { daysBack ->
        val local = LocalDateTime.of(today.minusDays(daysBack.toLong()), time)
        // No offset in the hour skipped in spring, two in the one repeated in autumn.
        zone.rules.getValidOffsets(local).map { local.toEpochSecond(it) }
    }
        .filter { it / 60 != current / 60 }
        .mapNotNull { resolveStart(it, current, previousEnd, now) }
        .toMutableList()

    val currentTime = Instant.ofEpochSecond(current).atZone(zone).toLocalTime()
    if (currentTime.hour == time.hour && currentTime.minute == time.minute) candidates.add(current)
    candidates.sort()

    val pick = candidates.indices.minByOrNull { abs(candidates[it] - current) } ?: 0
    return StartOptions(candidates, pick)
}
