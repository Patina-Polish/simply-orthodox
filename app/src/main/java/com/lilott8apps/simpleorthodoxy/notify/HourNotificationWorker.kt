package com.lilott8apps.simpleorthodoxy.notify

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.lilott8apps.simpleorthodoxy.data.Hour
import com.lilott8apps.simpleorthodoxy.data.HoursPreferences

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
        if (!HoursPreferences.isNotifyEnabled(context)) return Result.success()

        val hour = inputData.getString(HoursNotificationScheduler.KEY_HOUR)
            ?.let { runCatching { Hour.valueOf(it) }.getOrNull() }
            ?: return Result.success()

        OrthoNotifications.showHour(context, hour)
        // Re-chain just this hour for tomorrow.
        HoursNotificationScheduler.scheduleOne(context, hour)
        return Result.success()
    }
}
