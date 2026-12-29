package app.patinaandpolish.simplyorthodox.notify

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import app.patinaandpolish.simplyorthodox.data.OrthoRepository

/**
 * Fetches the day's data and posts the daily notification, then schedules
 * tomorrow's. If the fetch fails (e.g. offline), it skips today's notification
 * but still reschedules so the chain continues.
 */
class DailyNotificationWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val context = applicationContext
        val reminders = Reminders.create(context)
        if (reminders.isOn(ReminderKind.DAILY)) {
            try {
                OrthoRepository.create(context).load()?.let { OrthoNotifications.showDaily(context, it) }
            } catch (e: Exception) {
                // Skip today's notification; tomorrow's is still scheduled below.
            }
            reminders.rearm(ReminderJob.DAILY)
        }
        return Result.success()
    }
}
