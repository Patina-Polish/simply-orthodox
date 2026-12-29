package app.patinaandpolish.simplyorthodox.data

import android.content.Context

/** Minimal string storage abstraction so cache logic can be tested off-device. */
interface KeyValueStore {
    fun getString(key: String): String?
    fun putString(key: String, value: String)
    fun remove(key: String)
}

/**
 * [KeyValueStore] backed by a private SharedPreferences file. The default file holds the
 * cached days and news, and Android reads a whole file at once, so anything needed as
 * the app opens belongs in another one.
 */
class PrefsKeyValueStore(context: Context, name: String = CACHE) : KeyValueStore {
    private val prefs =
        context.applicationContext.getSharedPreferences(name, Context.MODE_PRIVATE)

    override fun getString(key: String): String? = prefs.getString(key, null)

    override fun putString(key: String, value: String) {
        prefs.edit().putString(key, value).apply()
    }

    override fun remove(key: String) {
        prefs.edit().remove(key).apply()
    }

    private companion object {
        const val CACHE = "app.patinaandpolish.simplyorthodox.DayCache"
    }
}
