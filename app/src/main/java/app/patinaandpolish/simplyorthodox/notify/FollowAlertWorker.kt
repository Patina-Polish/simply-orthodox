package app.patinaandpolish.simplyorthodox.notify

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import app.patinaandpolish.simplyorthodox.data.FollowPreferences
import app.patinaandpolish.simplyorthodox.data.OrthoRepository
import app.patinaandpolish.simplyorthodox.data.catalog.CatalogDatabase

/**
 * Matches today's commemorations against the user's follows ([FollowMatcher]) and posts
 * one alert for those commemorated. Skips today's if the day can't be loaded.
 */
class FollowAlertWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val context = applicationContext
        val followedIds = FollowPreferences.all(context)
        if (followedIds.isEmpty()) return Result.success()

        val day = OrthoRepository.create(context).load() ?: return Result.success()
        val followed = CatalogDatabase.create(context).catalogDao().namesByIds(followedIds)
        val matched = FollowMatcher.commemoratedToday(followed, day)
        OrthoNotifications.showFollowAlert(context, matched.map { it.name })
        return Result.success()
    }
}
