package app.patinaandpolish.simplyorthodox.notify

import android.content.Context
import android.content.SharedPreferences
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequest
import androidx.work.WorkManager
import androidx.work.workDataOf
import app.patinaandpolish.simplyorthodox.data.Hour
import java.time.Duration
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
 * two share the daily notification's time. Work names are saved on phones too.
 */
enum class ReminderJob(
    val kind: ReminderKind,
    val workName: String,
    internal val worker: Class<out CoroutineWorker>,
    val hour: Hour? = null,
) {
    DAILY(ReminderKind.DAILY, "ortho_daily_notification", DailyNotificationWorker::class.java),
    FOLLOW(ReminderKind.FOLLOW, "ortho_follow_alert", FollowAlertWorker::class.java),
    FIRST_HOUR(ReminderKind.HOURS, "ortho_hour_FIRST", HourNotificationWorker::class.java, Hour.FIRST),
    THIRD_HOUR(ReminderKind.HOURS, "ortho_hour_THIRD", HourNotificationWorker::class.java, Hour.THIRD),
    SIXTH_HOUR(ReminderKind.HOURS, "ortho_hour_SIXTH", HourNotificationWorker::class.java, Hour.SIXTH),
    NINTH_HOUR(ReminderKind.HOURS, "ortho_hour_NINTH", HourNotificationWorker::class.java, Hour.NINTH),
}

/** Holds each [ReminderJob]'s next run; WorkManager in the app, a map in tests. */
interface ReminderQueue {
    /** Replaces any run already queued for [job]. */
    fun enqueue(job: ReminderJob, delay: Duration)
    fun cancel(job: ReminderJob)
}

/**
 * Every reminder's on/off setting, time and schedule. Changing a setting here also
 * re-arms whatever depends on it, so callers never schedule anything themselves.
 *
 * Each job runs once and its worker calls [rearm] for the next day.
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

    /** Queues [job]'s next run, or cancels it if its kind is off. */
    fun rearm(job: ReminderJob) {
        if (!isOn(job.kind)) return queue.cancel(job)
        val now = now()
        val today = now.with(time(job))
        val next = if (today.isAfter(now)) today else now.plusDays(1).with(time(job))
        queue.enqueue(job, Duration.between(now, next))
    }

    /**
     * For when queued runs are lost or wrong: a reboot, app update, or clock or time
     * zone change. A run that is due but was held back by Doze moves to tomorrow.
     */
    fun rearmAll() = ReminderJob.entries.forEach(::rearm)

    private fun timePrefs(job: ReminderJob) =
        prefs((if (job.hour == null) ReminderKind.DAILY else ReminderKind.HOURS).file)

    private val ReminderJob.keySuffix get() = hour?.let { "_${it.name}" }.orEmpty()

    companion object {
        fun create(context: Context): Reminders {
            val app = context.applicationContext
            return Reminders(
                prefs = { app.getSharedPreferences(it, Context.MODE_PRIVATE) },
                queue = WorkManagerQueue(app),
            )
        }
    }
}

private class WorkManagerQueue(private val context: Context) : ReminderQueue {

    override fun enqueue(job: ReminderJob, delay: Duration) {
        val request = OneTimeWorkRequest.Builder(job.worker)
            .setInitialDelay(delay)
            .setInputData(workDataOf(HourNotificationWorker.KEY_HOUR to job.hour?.name))
            .build()
        WorkManager.getInstance(context)
            .enqueueUniqueWork(job.workName, ExistingWorkPolicy.REPLACE, request)
    }

    override fun cancel(job: ReminderJob) {
        WorkManager.getInstance(context).cancelUniqueWork(job.workName)
    }
}
