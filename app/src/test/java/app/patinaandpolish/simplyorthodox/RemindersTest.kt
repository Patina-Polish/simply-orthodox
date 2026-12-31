package app.patinaandpolish.simplyorthodox

import android.content.SharedPreferences
import app.patinaandpolish.simplyorthodox.data.Hour
import app.patinaandpolish.simplyorthodox.notify.ReminderJob
import app.patinaandpolish.simplyorthodox.notify.ReminderJob.DAILY
import app.patinaandpolish.simplyorthodox.notify.ReminderJob.FIRST_HOUR
import app.patinaandpolish.simplyorthodox.notify.ReminderJob.FOLLOW
import app.patinaandpolish.simplyorthodox.notify.ReminderJob.NINTH_HOUR
import app.patinaandpolish.simplyorthodox.notify.ReminderJob.SIXTH_HOUR
import app.patinaandpolish.simplyorthodox.notify.ReminderJob.THIRD_HOUR
import app.patinaandpolish.simplyorthodox.notify.ReminderKind
import app.patinaandpolish.simplyorthodox.notify.ReminderQueue
import app.patinaandpolish.simplyorthodox.notify.Reminders
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

class RemindersTest {

    private var now = ZonedDateTime.of(2026, 6, 18, 6, 30, 0, 0, ZoneId.of("America/New_York"))

    /** When each queued job will fire. */
    private val queued = mutableMapOf<ReminderJob, ZonedDateTime>()
    private val queue = object : ReminderQueue {
        override fun enqueue(job: ReminderJob, at: ZonedDateTime) {
            queued[job] = at
        }
        override fun cancel(job: ReminderJob) {
            queued.remove(job)
        }
        override var exact = false
    }

    private val files = mutableMapOf<String, FakePrefs>()
    private fun file(name: String) =
        files.getOrPut("app.patinaandpolish.simplyorthodox.$name") { FakePrefs() }

    private val reminders = Reminders(
        prefs = { files.getOrPut(it) { FakePrefs() } },
        queue = queue,
        now = { now },
    )

    private fun queuedTimes() = queued.mapValues { it.value.toLocalTime().toString() }

    @Test
    fun everythingIsOffAtFirst() {
        reminders.rearmAll()

        assertTrue(ReminderKind.entries.none(reminders::isOn))
        assertTrue(queued.isEmpty())
    }

    @Test
    fun turningAKindOnQueuesItsJobsAndOffCancelsThem() {
        reminders.setOn(ReminderKind.HOURS, true)
        assertTrue(reminders.isOn(ReminderKind.HOURS))
        assertEquals(
            mapOf(FIRST_HOUR to "06:00", THIRD_HOUR to "09:00", SIXTH_HOUR to "12:00", NINTH_HOUR to "15:00"),
            queuedTimes(),
        )

        reminders.setOn(ReminderKind.HOURS, false)
        assertFalse(reminders.isOn(ReminderKind.HOURS))
        assertTrue(queued.isEmpty())
    }

    @Test
    fun latestHour_isTheLastOneWhoseTimeHasPassed() {
        fun at(hour: Int, minute: Int = 0): Hour {
            now = now.withHour(hour).withMinute(minute)
            return reminders.latestHour()
        }
        assertEquals(Hour.FIRST, at(5))
        assertEquals(Hour.FIRST, at(6))
        assertEquals(Hour.THIRD, at(11, 59))
        assertEquals(Hour.NINTH, at(23))

        reminders.setTime(FIRST_HOUR, LocalTime.of(10, 0))
        assertEquals(Hour.THIRD, at(9, 30))
        assertEquals(Hour.FIRST, at(10, 30))
    }

    @Test
    fun aTimeStillAheadFiresTodayAndOnePassedFiresTomorrow() {
        reminders.setOn(ReminderKind.DAILY, true)
        assertEquals(now.toLocalDate(), queued[DAILY]?.toLocalDate())

        now = now.withHour(8)
        reminders.rearmAll()
        assertEquals(now.toLocalDate().plusDays(1), queued[DAILY]?.toLocalDate())
    }

    @Test
    fun aJobRearmingAsItFiresWaitsForTomorrow() {
        reminders.setOn(ReminderKind.DAILY, true)
        now = now.withHour(7).withMinute(0)

        reminders.rearm(DAILY)

        assertEquals(now.plusDays(1), queued[DAILY])
    }

    @Test
    fun changingTheDailyTimeMovesTheFollowAlertToo() {
        reminders.setOn(ReminderKind.DAILY, true)
        reminders.setOn(ReminderKind.FOLLOW, true)

        reminders.setTime(DAILY, LocalTime.of(20, 15))

        assertEquals(mapOf(DAILY to "20:15", FOLLOW to "20:15"), queuedTimes())
    }

    @Test
    fun followAlertTimeCanChangeWithTheDailyNotificationOff() {
        reminders.setOn(ReminderKind.FOLLOW, true)

        reminders.setTime(DAILY, LocalTime.of(20, 15))

        assertEquals(mapOf(FOLLOW to "20:15"), queuedTimes())
    }

    @Test
    fun changingOneHourLeavesTheOthers() {
        reminders.setOn(ReminderKind.HOURS, true)

        reminders.setTime(THIRD_HOUR, LocalTime.of(9, 45))

        assertEquals(LocalTime.of(9, 45), reminders.time(THIRD_HOUR))
        assertEquals(
            mapOf(FIRST_HOUR to "06:00", THIRD_HOUR to "09:45", SIXTH_HOUR to "12:00", NINTH_HOUR to "15:00"),
            queuedTimes(),
        )
    }

    @Test
    fun rearmingAfterATimeZoneChangeKeepsTheLocalTime() {
        ReminderKind.entries.forEach { reminders.setOn(it, true) }
        val before = queuedTimes()

        now = now.withZoneSameInstant(ZoneId.of("Europe/Athens"))
        reminders.rearmAll()

        assertEquals(6, queued.size)
        assertEquals(before, queuedTimes())
    }

    @Test
    fun theLocalTimeHoldsAcrossADaylightSavingChange() {
        now = ZonedDateTime.of(2026, 3, 7, 8, 0, 0, 0, ZoneId.of("America/New_York"))

        reminders.setOn(ReminderKind.DAILY, true)

        assertEquals("07:00", queuedTimes()[DAILY])
    }

    @Test
    fun asksForExactAlarmsOnlyWhenAReminderNeedsThem() {
        assertFalse(reminders.needExactAlarms())
        reminders.setOn(ReminderKind.DAILY, true)
        assertTrue(reminders.needExactAlarms())
        queue.exact = true
        assertFalse(reminders.needExactAlarms())
    }

    @Test
    fun takingExactAlarmsBackQueuesTheRemindersAgain() {
        reminders.setOn(ReminderKind.DAILY, true)
        queue.exact = true
        reminders.needExactAlarms()

        queue.exact = false
        queued.clear() // Android drops them
        reminders.needExactAlarms()
        assertEquals(setOf(DAILY), queued.keys)

        queued.clear()
        reminders.needExactAlarms() // already handled
        assertTrue(queued.isEmpty())
    }

    /** Such as after an update, when they were taken back before the app was opened. */
    @Test
    fun theFirstCheckQueuesRemindersAgainWithoutExactAlarms() {
        reminders.setOn(ReminderKind.DAILY, true)
        queued.clear()
        reminders.needExactAlarms()
        assertEquals(setOf(DAILY), queued.keys)
    }

    /** These names are on people's phones; changing one silently resets a setting. */
    @Test
    fun readsSettingsSavedByEarlierVersions() {
        file("Notifications").values += mapOf("enabled" to true, "hour" to 5, "minute" to 10)
        file("Hours").values += mapOf("notify" to true, "hour_NINTH" to 16, "minute_NINTH" to 20)
        file("Follows").values += mapOf("alerts_enabled" to true)

        assertTrue(ReminderKind.entries.all(reminders::isOn))
        assertEquals(LocalTime.of(5, 10), reminders.time(DAILY))
        assertEquals(LocalTime.of(16, 20), reminders.time(NINTH_HOUR))
        assertEquals(
            listOf(
                "ortho_daily_notification", "ortho_follow_alert",
                "ortho_hour_FIRST", "ortho_hour_THIRD", "ortho_hour_SIXTH", "ortho_hour_NINTH",
            ),
            ReminderJob.entries.map { it.workName },
        )
    }
}

/** In-memory [SharedPreferences]; edits apply immediately. */
private class FakePrefs : SharedPreferences, SharedPreferences.Editor {
    val values = mutableMapOf<String, Any?>()

    override fun getAll() = values
    override fun getString(key: String, default: String?) = values[key] as String? ?: default
    override fun getStringSet(key: String, default: Set<String>?) = throw UnsupportedOperationException()
    override fun getInt(key: String, default: Int) = values[key] as Int? ?: default
    override fun getLong(key: String, default: Long) = values[key] as Long? ?: default
    override fun getFloat(key: String, default: Float) = values[key] as Float? ?: default
    override fun getBoolean(key: String, default: Boolean) = values[key] as Boolean? ?: default
    override fun contains(key: String) = key in values
    override fun edit() = this
    override fun registerOnSharedPreferenceChangeListener(l: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit
    override fun unregisterOnSharedPreferenceChangeListener(l: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit

    override fun putString(key: String, value: String?) = apply { values[key] = value }
    override fun putStringSet(key: String, value: Set<String>?) = apply { values[key] = value }
    override fun putInt(key: String, value: Int) = apply { values[key] = value }
    override fun putLong(key: String, value: Long) = apply { values[key] = value }
    override fun putFloat(key: String, value: Float) = apply { values[key] = value }
    override fun putBoolean(key: String, value: Boolean) = apply { values[key] = value }
    override fun remove(key: String) = apply { values.remove(key) }
    override fun clear() = apply { values.clear() }
    override fun commit() = true
    override fun apply() = Unit
}
