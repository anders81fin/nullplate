package io.github.anders81fin.nullplate.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset

class StartTimeTest {
    private val zone = ZoneId.of("Europe/Helsinki")

    private fun at(month: Int, day: Int, hour: Int, minute: Int, second: Int = 0): Long =
        LocalDateTime.of(2026, month, day, hour, minute, second).atZone(zone).toEpochSecond()

    private val now = at(6, 20, 12, 0)

    @Test
    fun `the same minute changes nothing, however old the start`() {
        val current = now - 20 * 86_400 + 30
        assertEquals(current, resolveStart(current - 30, current, 0, now))
    }

    @Test
    fun `the minute the last fast ended means when it ended`() {
        val end = at(6, 20, 8, 0, 30)
        assertEquals(end, resolveStart(end - 30, at(6, 20, 10, 0), end, now))
        assertNull(resolveStart(end - 90, at(6, 20, 10, 0), end, now))
    }

    @Test
    fun `future and too old starts are refused`() {
        val current = now - 3600
        assertNull(resolveStart(now + 60, current, 0, now))
        assertNull(resolveStart(now - MAX_BACKDATE_SECONDS - 60, current, 0, now))
    }

    @Test
    fun `a later clock time than now means yesterday`() {
        val options = startCandidates(LocalTime.of(21, 30), at(6, 20, 8, 0), 0, now, zone)
        assertEquals(at(6, 19, 21, 30), options.candidates[options.pick])
    }

    @Test
    fun `an untouched time keeps the current start`() {
        val current = at(6, 19, 9, 15, 42)
        val options = startCandidates(LocalTime.of(9, 15), current, 0, now, zone)
        assertEquals(current, options.candidates[options.pick])
    }

    @Test
    fun `nothing is offered from before the last fast ended`() {
        val end = at(6, 20, 9, 0)
        val options = startCandidates(LocalTime.of(8, 0), at(6, 20, 10, 0), end, now, zone)
        assertEquals(emptyList<Long>(), options.candidates)
    }

    @Test
    fun `the hour skipped in spring is not offered for that day`() {
        val after = at(3, 29, 12, 0)
        val options = startCandidates(LocalTime.of(3, 30), after - 3600, 0, after, zone)
        assertEquals(at(3, 28, 3, 30), options.candidates.last())
    }

    @Test
    fun `the hour repeated in autumn is offered twice`() {
        val after = at(10, 25, 12, 0)
        val options = startCandidates(LocalTime.of(3, 30), after - 3600, 0, after, zone)
        val local = LocalDateTime.of(2026, 10, 25, 3, 30)
        assertEquals(
            listOf(3, 2).map { local.toEpochSecond(ZoneOffset.ofHours(it)) },
            options.candidates.takeLast(2),
        )
    }
}
