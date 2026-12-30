package app.patinaandpolish.simplyorthodox.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.util.concurrent.ConcurrentHashMap

/**
 * Loads an [OrthoDay] from memory, then [DayCache], then the network. A response
 * is only cached once it has downloaded and parsed, so failures simply retry on
 * the next call.
 */
class OrthoRepository(
    private val source: DaySource,
    private val cache: DayCache,
    private val settings: KeyValueStore,
    private val today: () -> LocalDate = LocalDate::now,
) {

    /** Parsed days, so repeated renders skip both the disk read and the JSON parse. */
    private val memory = ConcurrentHashMap<String, OrthoDay>()

    /**
     * The app's calendar, chosen in Settings: Julian, or Gregorian if false. A widget
     * with its own choice passes that to [load] instead.
     */
    var useJulian: Boolean
        get() = settings.getString(KEY_CALENDAR) == JULIAN
        set(value) = settings.putString(KEY_CALENDAR, if (value) JULIAN else GREGORIAN)

    /**
     * The day for [date], or null if it isn't cached and can't be fetched. Safe to
     * call from any thread.
     */
    suspend fun load(date: LocalDate = today(), useJulian: Boolean = this.useJulian): OrthoDay? =
        withContext(Dispatchers.IO) {
            // Nothing in here suspends, so this can't swallow a cancellation.
            try {
                loadBlocking(date, useJulian)
            } catch (_: Exception) {
                null
            }
        }

    private fun loadBlocking(date: LocalDate, useJulian: Boolean): OrthoDay {
        val calendar = if (useJulian) JULIAN else GREGORIAN
        val memKey = "$calendar|$date"
        memory[memKey]?.let { return it }

        val cached = cache.get(calendar, date)
        val json = cached ?: source.fetchJson(useJulian, date.year, date.monthValue, date.dayOfMonth)
        val day = OrthocalParser.parse(json) // throws before caching if malformed
        if (cached == null) cache.put(calendar, date, json, today())
        memory[memKey] = day
        return day
    }

    companion object {
        // Saved on phones, in the settings and as cache keys: never rename.
        private const val KEY_CALENDAR = "calendar"
        private const val GREGORIAN = "gregorian"
        private const val JULIAN = "julian"
        private const val SETTINGS_FILE = "app.patinaandpolish.simplyorthodox.Settings"

        @Volatile
        private var instance: OrthoRepository? = null

        /**
         * Returns a process-wide repository so its in-memory parsed-day cache is
         * shared across renders. Tests construct [OrthoRepository] directly, so
         * they keep isolated caches.
         */
        fun create(context: Context): OrthoRepository =
            instance ?: synchronized(this) {
                instance ?: OrthoRepository(
                    OrthocalApiClient(),
                    DayCache(PrefsKeyValueStore(context.applicationContext)),
                    PrefsKeyValueStore(context, SETTINGS_FILE),
                ).also { instance = it }
            }
    }
}
