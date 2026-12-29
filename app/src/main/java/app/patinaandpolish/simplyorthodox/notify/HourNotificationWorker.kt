package app.patinaandpolish.simplyorthodox.notify

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import app.patinaandpolish.simplyorthodox.data.Hour

/**
 * Posts the reminder for a single prayer [Hour], then schedules that hour's next
 * occurrence so the chain continues. The hour to post is passed as input data.
 */
class HourNotificationWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val context = applicationContext
        val reminders = Reminders.create(context)
        val name = inputData.getString(KEY_HOUR)
        val job = ReminderJob.entries.firstOrNull { it.hour != null && it.hour.name == name }
        if (job?.hour != null && reminders.isOn(ReminderKind.HOURS)) {
            OrthoNotifications.showHour(context, job.hour)
            // Re-arm just this hour for tomorrow.
            reminders.rearm(job)
        }
        return Result.success()
    }

    companion object {
        const val KEY_HOUR = "hour"
    }
}
