package com.lilott8apps.simpleorthodoxy.data

/**
 * Caches the most recent successful API response per calendar, tagged with the
 * date it represents. A lookup only hits if the stored entry is for the
 * requested day, so at most one network call is made per calendar per day.
 */
class DayCache(private val store: KeyValueStore) {

    /** Returns the cached JSON for [calendar] on [dateKey], or null on a miss. */
    fun get(calendar: String, dateKey: String): String? {
        if (store.getString(dateField(calendar)) != dateKey) return null
        return store.getString(jsonField(calendar))
    }

    /** Stores [json] as the response for [calendar] on [dateKey]. */
    fun put(calendar: String, dateKey: String, json: String) {
        store.putString(dateField(calendar), dateKey)
        store.putString(jsonField(calendar), json)
    }

    private fun dateField(calendar: String) = "${calendar}_date"
    private fun jsonField(calendar: String) = "${calendar}_json"
}
