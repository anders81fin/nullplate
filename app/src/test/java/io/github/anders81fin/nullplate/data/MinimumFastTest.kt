package io.github.anders81fin.nullplate.data

import io.github.anders81fin.nullplate.domain.FastEntry
import io.github.anders81fin.nullplate.domain.FastingState
import io.github.anders81fin.nullplate.domain.finishFast
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MinimumFastTest {
    private val running = FastingState(fasting = true, startedAt = 1_000, targetHours = 16.0)

    @Test
    fun `a fast under twelve hours is not logged and stops the clock`() {
        val finished = finishFast(running, 1_000 + 11 * 3600)
        assertNull(finished.entry)
        assertEquals(FastingState(targetHours = 16.0, idle = true), finished.state)
    }

    @Test
    fun `a twelve hour fast is logged and opens the eating window`() {
        val finished = finishFast(running, 1_000 + 12 * 3600)
        assertEquals(12.0, finished.entry!!.actualHours, 0.0)
        assertEquals(false, finished.state.idle)
    }

    @Test
    fun `a stored short entry affects nothing`() {
        val real = FastEntry(start = 1, end = 100, targetHours = 16.0, actualHours = 17.0)
        val short = FastEntry(start = 200, end = 300, targetHours = 16.0, actualHours = 2.6)
        val status = fastingStatus(FastingState(), listOf(real, short))
        assertEquals(1, status.streak)
        assertEquals(100L, status.lastEnd)
        assertEquals(listOf(real), status.recent)
        assertEquals(listOf(real), status.longest)
    }
}
