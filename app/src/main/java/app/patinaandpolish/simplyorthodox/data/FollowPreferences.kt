package app.patinaandpolish.simplyorthodox.data

import android.content.Context

/**
 * Tracks which catalog items (saints/icons) the user has favorited/followed. The
 * alert switch, which shares this file, belongs to `Reminders`.
 *
 * Deliberately stored **outside** the pre-seeded catalog DB: that `.db` is
 * replaceable (see `data/catalog`), so keeping follow state here means swapping
 * the catalog never wipes the user's favorites. Keyed by catalog item id.
 */
object FollowPreferences {

    private const val PREFS_NAME = "app.patinaandpolish.simplyorthodox.Follows"
    private const val KEY_IDS = "followed_ids"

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

    private fun ids(context: Context): Set<String> =
        prefs(context).getStringSet(KEY_IDS, emptySet()) ?: emptySet()

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}
