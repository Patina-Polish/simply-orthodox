package app.patinaandpolish.simplyorthodox.notify

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import app.patinaandpolish.simplyorthodox.data.OrthoRepository

/** Fetches the day and posts the daily notification; skips today's if it can't. */
class DailyNotificationWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val day = OrthoRepository.create(applicationContext).load()
        if (day != null) OrthoNotifications.showDaily(applicationContext, day)
        return Result.success()
    }
}
