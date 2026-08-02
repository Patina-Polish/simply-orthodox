package com.lilott8apps.simpleorthodoxy.notify

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.lilott8apps.simpleorthodoxy.data.NotificationPreferences
import com.lilott8apps.simpleorthodoxy.data.OrthoRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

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
        if (NotificationPreferences.isEnabled(context)) {
            try {
                val day = withContext(Dispatchers.IO) {
                    OrthoRepository.create(context).loadToday(useJulian = false)
                }
                OrthoNotifications.showDaily(context, day)
            } catch (e: Exception) {
                // Skip today's notification; tomorrow's is still scheduled below.
            }
            NotificationScheduler.reschedule(context)
        }
        return Result.success()
    }
}
