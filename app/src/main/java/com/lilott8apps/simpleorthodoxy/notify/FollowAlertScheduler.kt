package com.lilott8apps.simpleorthodoxy.notify

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.lilott8apps.simpleorthodoxy.data.FollowPreferences
import com.lilott8apps.simpleorthodoxy.data.NotificationPreferences
import java.util.Calendar
import java.util.concurrent.TimeUnit

/**
 * Schedules the daily check for commemorations of followed items. Mirrors
 * [NotificationScheduler]: a fresh one-time job chained each day, fired at the
 * same time of day as the daily notification (reusing [NotificationPreferences]'
 * time so there's no separate picker). Independent of the daily-notification
 * toggle — it runs whenever follow alerts are enabled.
 */
object FollowAlertScheduler {

    private const val WORK = "ortho_follow_alert"

    /** (Re)schedules the next check, or cancels if follow alerts are off. */
    fun reschedule(context: Context, now: Calendar = Calendar.getInstance()) {
        if (!FollowPreferences.alertsEnabled(context)) {
            cancel(context)
            return
        }
        val delay = NotificationScheduler.nextOccurrenceDelayMillis(
            NotificationPreferences.hour(context),
            NotificationPreferences.minute(context),
            now,
        )
        val request = OneTimeWorkRequestBuilder<FollowAlertWorker>()
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .build()
        WorkManager.getInstance(context)
            .enqueueUniqueWork(WORK, ExistingWorkPolicy.REPLACE, request)
    }

    fun cancel(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(WORK)
    }
}
