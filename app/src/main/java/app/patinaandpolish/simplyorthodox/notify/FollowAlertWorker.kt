package app.patinaandpolish.simplyorthodox.notify

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import app.patinaandpolish.simplyorthodox.data.FollowPreferences
import app.patinaandpolish.simplyorthodox.data.OrthoRepository
import app.patinaandpolish.simplyorthodox.data.catalog.CatalogDatabase

/**
 * Daily: loads today's commemorations and the user's follows, matches them by
 * name ([FollowMatcher]), and posts a single alert for any followed item being
 * commemorated. Reschedules tomorrow's check regardless, so the chain continues
 * even when offline or when there's nothing to report today.
 */
class FollowAlertWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val context = applicationContext
        val reminders = Reminders.create(context)
        if (reminders.isOn(ReminderKind.FOLLOW)) {
            try {
                val followedIds = FollowPreferences.all(context)
                if (followedIds.isNotEmpty()) {
                    val followed = CatalogDatabase.create(context).catalogDao().namesByIds(followedIds)
                    val day = OrthoRepository.create(context).load()
                    val matched = day?.let { FollowMatcher.commemoratedToday(followed, it) }.orEmpty()
                    OrthoNotifications.showFollowAlert(context, matched.map { it.name })
                }
            } catch (e: Exception) {
                // Skip today's alert; tomorrow's is still scheduled below.
            }
            reminders.rearm(ReminderJob.FOLLOW)
        }
        return Result.success()
    }
}
