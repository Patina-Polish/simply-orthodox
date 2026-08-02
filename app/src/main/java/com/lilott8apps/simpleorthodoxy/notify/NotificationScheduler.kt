package com.lilott8apps.simpleorthodoxy.notify

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.lilott8apps.simpleorthodoxy.data.NotificationPreferences
import java.util.Calendar
import java.util.concurrent.TimeUnit

/**
 * Schedules the daily notification via WorkManager. Like the widget refresh, it
 * chains a fresh one-time job each day at the user's chosen time.
 */
object NotificationScheduler {

    private const val WORK = "ortho_daily_notification"

    /** (Re)schedules the next notification, or cancels if disabled. */
    fun reschedule(context: Context, now: Calendar = Calendar.getInstance()) {
        if (!NotificationPreferences.isEnabled(context)) {
            cancel(context)
            return
        }
        val delay = nextOccurrenceDelayMillis(
            NotificationPreferences.hour(context),
            NotificationPreferences.minute(context),
            now,
        )
        val request = OneTimeWorkRequestBuilder<DailyNotificationWorker>()
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .build()
        WorkManager.getInstance(context)
            .enqueueUniqueWork(WORK, ExistingWorkPolicy.REPLACE, request)
    }

    fun cancel(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(WORK)
    }

    /** Milliseconds from [now] until the next [hour]:[minute] (today or tomorrow). */
    fun nextOccurrenceDelayMillis(hour: Int, minute: Int, now: Calendar): Long {
        val next = (now.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (next.timeInMillis <= now.timeInMillis) {
            next.add(Calendar.DAY_OF_YEAR, 1)
        }
        return next.timeInMillis - now.timeInMillis
    }
}
