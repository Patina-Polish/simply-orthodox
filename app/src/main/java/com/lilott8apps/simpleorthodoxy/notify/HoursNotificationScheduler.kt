package com.lilott8apps.simpleorthodoxy.notify

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.lilott8apps.simpleorthodoxy.data.Hour
import com.lilott8apps.simpleorthodoxy.data.HoursPreferences
import java.util.Calendar
import java.util.concurrent.TimeUnit

/**
 * Schedules the per-[Hour] reminders via WorkManager. Each hour gets its own
 * unique chained job (like the daily notification), reset to the next occurrence
 * of the user's chosen time. Re-chained after each fire by [HourNotificationWorker].
 */
object HoursNotificationScheduler {

    const val KEY_HOUR = "hour"

    /** (Re)schedules every hour's reminder, or cancels them all if disabled. */
    fun reschedule(context: Context, now: Calendar = Calendar.getInstance()) {
        if (!HoursPreferences.isNotifyEnabled(context)) {
            cancel(context)
            return
        }
        Hour.entries.forEach { scheduleOne(context, it, now) }
    }

    /** (Re)schedules a single hour's reminder for its next occurrence. */
    fun scheduleOne(context: Context, hour: Hour, now: Calendar = Calendar.getInstance()) {
        val delay = NotificationScheduler.nextOccurrenceDelayMillis(
            HoursPreferences.hour(context, hour),
            HoursPreferences.minute(context, hour),
            now,
        )
        val request = OneTimeWorkRequestBuilder<HourNotificationWorker>()
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .setInputData(workDataOf(KEY_HOUR to hour.name))
            .build()
        WorkManager.getInstance(context)
            .enqueueUniqueWork(workName(hour), ExistingWorkPolicy.REPLACE, request)
    }

    fun cancel(context: Context) {
        val wm = WorkManager.getInstance(context)
        Hour.entries.forEach { wm.cancelUniqueWork(workName(it)) }
    }

    private fun workName(hour: Hour) = "ortho_hour_${hour.name}"
}
