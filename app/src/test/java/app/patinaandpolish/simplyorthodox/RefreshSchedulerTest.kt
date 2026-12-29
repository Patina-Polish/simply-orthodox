package app.patinaandpolish.simplyorthodox

import app.patinaandpolish.simplyorthodox.widget.RefreshScheduler
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import java.util.Calendar
import java.util.TimeZone
import org.junit.Test

class RefreshSchedulerTest {

    private fun calendarAt(
        year: Int, month: Int, day: Int, hour: Int, minute: Int,
        tz: String = "UTC",
    ): Calendar = Calendar.getInstance(TimeZone.getTimeZone(tz)).apply {
        clear()
        set(year, month - 1, day, hour, minute, 0)
    }

    @Test
    fun delayIsTimeUntilNextMidnightPlusBuffer() {
        val now = calendarAt(2026, 6, 18, 23, 0) // 23:00 → 1h to midnight
        val oneHour = 60 * 60 * 1000L
        val buffer = 60 * 1000L
        assertEquals(oneHour + buffer, RefreshScheduler.nextMidnightDelayMillis(now))
    }

    @Test
    fun justAfterMidnightWaitsNearlyAFullDay() {
        val now = calendarAt(2026, 6, 18, 0, 1) // 00:01 → almost 24h to next midnight
        val delay = RefreshScheduler.nextMidnightDelayMillis(now)
        val dayMs = 24 * 60 * 60 * 1000L
        assertTrue("expected close to a full day, was $delay", delay > dayMs - 2 * 60 * 1000L)
        assertTrue(delay <= dayMs + 60 * 1000L)
    }

    @Test
    fun delayIsAlwaysPositive() {
        val now = calendarAt(2026, 12, 31, 23, 59)
        assertTrue(RefreshScheduler.nextMidnightDelayMillis(now) > 0)
    }
}
