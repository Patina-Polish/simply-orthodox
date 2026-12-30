package app.patinaandpolish.simplyorthodox.notify

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.work.CoroutineWorker
import androidx.work.OneTimeWorkRequest
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager

/** A [ReminderJob]'s alarm went off: queues tomorrow's, then shows today's reminder. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val job = ReminderJob.entries.firstOrNull { it.name == intent.action } ?: return
        val reminders = Reminders.create(context)
        reminders.rearm(job) // first, so nothing below can break the chain
        if (!reminders.isOn(job.kind)) return

        when (job.kind) {
            ReminderKind.HOURS -> job.hour?.let { OrthoNotifications.showHour(context, it) }
            ReminderKind.DAILY -> run(context, DailyNotificationWorker::class.java)
            ReminderKind.FOLLOW -> run(context, FollowAlertWorker::class.java)
        }
    }

    /** These may have to download the day, which is too slow for a receiver. */
    private fun run(context: Context, worker: Class<out CoroutineWorker>) {
        val request = OneTimeWorkRequest.Builder(worker)
            .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
            .build()
        WorkManager.getInstance(context).enqueue(request)
    }
}
