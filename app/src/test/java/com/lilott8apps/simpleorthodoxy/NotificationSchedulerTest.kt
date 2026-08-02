package com.lilott8apps.simpleorthodoxy

import com.lilott8apps.simpleorthodoxy.notify.NotificationScheduler
import org.junit.Assert.assertEquals
import java.util.Calendar
import java.util.TimeZone
import org.junit.Test

class NotificationSchedulerTest {

    private fun calendarAt(hour: Int, minute: Int): Calendar =
        Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(2026, Calendar.JUNE, 18, hour, minute, 0)
        }

    @Test
    fun targetLaterTodayWaitsUntilThatTime() {
        val now = calendarAt(6, 0) // 06:00, target 07:00
        val oneHour = 60 * 60 * 1000L
        assertEquals(oneHour, NotificationScheduler.nextOccurrenceDelayMillis(7, 0, now))
    }

    @Test
    fun targetAlreadyPassedRollsToTomorrow() {
        val now = calendarAt(8, 0) // 08:00, target 07:00 already gone today
        val dayMs = 24 * 60 * 60 * 1000L
        val oneHour = 60 * 60 * 1000L
        assertEquals(dayMs - oneHour, NotificationScheduler.nextOccurrenceDelayMillis(7, 0, now))
    }

    @Test
    fun targetExactlyNowRollsToTomorrow() {
        val now = calendarAt(7, 0)
        val dayMs = 24 * 60 * 60 * 1000L
        assertEquals(dayMs, NotificationScheduler.nextOccurrenceDelayMillis(7, 0, now))
    }
}
