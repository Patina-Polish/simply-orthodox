package app.patinaandpolish.simplyorthodox.notify

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import app.patinaandpolish.simplyorthodox.data.Hour
import java.time.LocalTime
import java.time.ZonedDateTime

private const val PREFS = "app.patinaandpolish.simplyorthodox"

/** The reminders a user can switch on. File and key names are saved on phones: never rename them. */
enum class ReminderKind(internal val file: String, internal val onKey: String) {
    DAILY("$PREFS.Notifications", "enabled"),
    FOLLOW("$PREFS.Follows", "alerts_enabled"),
    HOURS("$PREFS.Hours", "notify"),
}

/**
 * One reminder that fires each day. Only prayer hours have an [hour]; the other
 * two share the daily notification's time. Names identify queued alarms, so renaming
 * one would leave the old alarm firing.
 */
enum class ReminderJob(
    val kind: ReminderKind,
    /** What versions before alarms queued it as, in WorkManager. */
    val workName: String,
    val hour: Hour? = null,
) {
    DAILY(ReminderKind.DAILY, "ortho_daily_notification"),
    FOLLOW(ReminderKind.FOLLOW, "ortho_follow_alert"),
    FIRST_HOUR(ReminderKind.HOURS, "ortho_hour_FIRST", Hour.FIRST),
    THIRD_HOUR(ReminderKind.HOURS, "ortho_hour_THIRD", Hour.THIRD),
    SIXTH_HOUR(ReminderKind.HOURS, "ortho_hour_SIXTH", Hour.SIXTH),
    NINTH_HOUR(ReminderKind.HOURS, "ortho_hour_NINTH", Hour.NINTH),
}

/** Holds each [ReminderJob]'s next run; alarms in the app, a map in tests. */
interface ReminderQueue {
    /** Replaces any run already queued for [job]. */
    fun enqueue(job: ReminderJob, at: ZonedDateTime)
    fun cancel(job: ReminderJob)

    /** Whether the user lets runs fire to the minute. */
    val exact: Boolean
}

/**
 * Every reminder's on/off setting, time and schedule. Changing a setting here also
 * re-arms whatever depends on it, so callers never schedule anything themselves.
 *
 * Each job fires once, and [ReminderReceiver] calls [rearm] for the next day.
 */
class Reminders(
    private val prefs: (file: String) -> SharedPreferences,
    private val queue: ReminderQueue,
    private val now: () -> ZonedDateTime = ZonedDateTime::now,
) {

    fun isOn(kind: ReminderKind): Boolean = prefs(kind.file).getBoolean(kind.onKey, false)

    fun setOn(kind: ReminderKind, on: Boolean) {
        prefs(kind.file).edit().putBoolean(kind.onKey, on).apply()
        ReminderJob.entries.filter { it.kind == kind }.forEach(::rearm)
    }

    fun time(job: ReminderJob): LocalTime {
        val prefs = timePrefs(job)
        return LocalTime.of(
            prefs.getInt("hour${job.keySuffix}", job.hour?.defaultHour ?: 7),
            prefs.getInt("minute${job.keySuffix}", job.hour?.defaultMinute ?: 0),
        )
    }

    /** Sets the time for [job] and any job sharing it (see [ReminderJob]). */
    fun setTime(job: ReminderJob, time: LocalTime) {
        timePrefs(job).edit()
            .putInt("hour${job.keySuffix}", time.hour)
            .putInt("minute${job.keySuffix}", time.minute)
            .apply()
        ReminderJob.entries.filter { it.hour == job.hour }.forEach(::rearm)
    }

    /** The prayer hour whose time was the last to pass today; the First before any has. */
    fun latestHour(): Hour {
        val now = now().toLocalTime()
        return ReminderJob.entries.filter { it.hour != null && time(it) <= now }.maxByOrNull(::time)?.hour ?: Hour.FIRST
    }

    /** Queues [job]'s next run, or cancels it if its kind is off. */
    fun rearm(job: ReminderJob) {
        if (!isOn(job.kind)) return queue.cancel(job)
        val now = now()
        val today = now.with(time(job))
        val next = if (today.isAfter(now)) today else now.plusDays(1).with(time(job))
        queue.enqueue(job, next)
    }

    /**
     * For when queued runs are lost or wrong: a reboot, app update, or clock or time
     * zone change, or exact alarms being allowed. A run that is due but was held back
     * moves to tomorrow.
     */
    fun rearmAll() = ReminderJob.entries.forEach(::rearm)

    /**
     * Whether to ask the user to allow exact alarms. Call this whenever they may be back from
     * Android's settings: allowing them re-arms by broadcast, but taking them back only drops
     * the alarms, so this re-arms them.
     */
    fun needExactAlarms(): Boolean {
        val prefs = prefs(ReminderKind.DAILY.file)
        val exact = queue.exact
        // Never checked before counts as allowed: re-arming for nothing is harmless.
        if (prefs.getBoolean(KEY_EXACT, true) && !exact) rearmAll()
        prefs.edit().putBoolean(KEY_EXACT, exact).apply()
        return !exact && ReminderKind.entries.any(::isOn)
    }

    private fun timePrefs(job: ReminderJob) =
        prefs((if (job.hour == null) ReminderKind.DAILY else ReminderKind.HOURS).file)

    private val ReminderJob.keySuffix get() = hour?.let { "_${it.name}" }.orEmpty()

    companion object {
        /** Whether exact alarms were allowed when last checked. */
        private const val KEY_EXACT = "exact_alarms"

        fun create(context: Context): Reminders {
            val app = context.applicationContext
            return Reminders(
                prefs = { app.getSharedPreferences(it, Context.MODE_PRIVATE) },
                queue = AlarmQueue(app),
            )
        }
    }
}

/**
 * Alarms rather than WorkManager, which Android 16 lets run up to 31 minutes late.
 * They go when the user force-stops the app, and nothing restores them until a reboot,
 * an update or a changed setting.
 */
private class AlarmQueue(private val context: Context) : ReminderQueue {

    private val alarms = context.getSystemService(AlarmManager::class.java)

    override val exact get() = alarms.canScheduleExactAlarms()

    override fun enqueue(job: ReminderJob, at: ZonedDateTime) {
        val millis = at.toInstant().toEpochMilli()
        if (exact) {
            alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, intent(job))
        } else {
            // The narrowest window Android gives without permission; Doze can still hold it.
            alarms.setWindow(AlarmManager.RTC_WAKEUP, millis, WINDOW_MILLIS, intent(job))
        }
    }

    override fun cancel(job: ReminderJob) = alarms.cancel(intent(job))

    /** The action tells the jobs apart, so setting one again replaces it. */
    private fun intent(job: ReminderJob) = PendingIntent.getBroadcast(
        context, 0,
        Intent(context, ReminderReceiver::class.java).setAction(job.name),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private companion object {
        const val WINDOW_MILLIS = 10 * 60 * 1000L
    }
}
