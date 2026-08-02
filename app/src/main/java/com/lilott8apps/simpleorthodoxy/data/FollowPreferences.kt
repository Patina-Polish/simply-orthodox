package com.lilott8apps.simpleorthodoxy.data

import android.content.Context

/**
 * Tracks which catalog items (saints/icons) the user has favorited/followed, plus
 * a single global toggle for whether follows should raise commemoration alerts.
 *
 * Deliberately stored **outside** the pre-seeded catalog DB: that `.db` is
 * replaceable (see `data/catalog`), so keeping follow state here means swapping
 * the catalog never wipes the user's favorites. Keyed by catalog item id.
 */
object FollowPreferences {

    private const val PREFS_NAME = "com.lilott8apps.simpleorthodoxy.Follows"
    private const val KEY_IDS = "followed_ids"
    private const val KEY_ALERTS = "alerts_enabled"

    fun isFollowed(context: Context, id: String): Boolean =
        ids(context).contains(id)

    /** All followed item ids. */
    fun all(context: Context): Set<String> = ids(context)

    fun setFollowed(context: Context, id: String, followed: Boolean) {
        // getStringSet returns a shared instance; copy before mutating.
        val updated = HashSet(ids(context))
        if (followed) updated.add(id) else updated.remove(id)
        prefs(context).edit().putStringSet(KEY_IDS, updated).apply()
    }

    /** Global "alert me when something I follow is commemorated" switch. */
    fun alertsEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_ALERTS, false)

    fun setAlertsEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_ALERTS, enabled).apply()
    }

    private fun ids(context: Context): Set<String> =
        prefs(context).getStringSet(KEY_IDS, emptySet()) ?: emptySet()

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}
