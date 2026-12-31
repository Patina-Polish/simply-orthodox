package app.patinaandpolish.simplyorthodox.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.time.LocalDate
import java.time.YearMonth
import java.util.concurrent.ConcurrentHashMap

/**
 * Loads an [OrthoDay] from memory, then [DayCache], then the network. A response
 * is only cached once it has downloaded and parsed, so failures simply retry on
 * the next call.
 */
class OrthoRepository(
    private val source: DaySource,
    private val cache: DayCache,
    private val savedMonths: KeyValueStore,
    private val settings: KeyValueStore,
    private val today: () -> LocalDate = LocalDate::now,
) {

    /** Parsed days, so repeated renders skip both the disk read and the JSON parse. */
    private val memory = ConcurrentHashMap<String, OrthoDay>()

    /** Kept apart from [memory]: a month's days come without verses or saints' lives. */
    private val months = ConcurrentHashMap<String, List<OrthoDay>>()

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

    /**
     * Every day of a Gregorian [month] in one request, or null if it isn't saved and can't
     * be fetched.
     * These days have no verses, so [load] the one to show.
     */
    suspend fun loadMonth(month: YearMonth, useJulian: Boolean = this.useJulian): List<OrthoDay>? =
        withContext(Dispatchers.IO) {
            try {
                loadMonthBlocking(month, useJulian)
            } catch (_: Exception) {
                null
            }
        }

    /**
     * This month and next are also saved, for offline. A copy a week old is fetched again,
     * in case orthocal corrected something, and still serves if that fails.
     */
    private fun loadMonthBlocking(month: YearMonth, useJulian: Boolean): List<OrthoDay> {
        val calendar = if (useJulian) JULIAN else GREGORIAN
        val monthKey = "$calendar|$month"
        months[monthKey]?.let { return it }

        // Neighboring months never share a slot, so a new month replaces the one gone by.
        val slot = "${calendar}_month_${month.monthValue % 2}"
        val (savedMonth, savedOn, savedJson) = savedMonths.getString(slot)?.split("|", limit = 3) ?: listOf("", "", "")
        val saved = if (savedMonth == "$month") runCatching { parseMonth(month, savedJson) }.getOrNull() else null
        if (saved != null && today() < LocalDate.parse(savedOn).plusDays(MONTH_KEPT_DAYS)) {
            months[monthKey] = saved
            return saved
        }

        val (json, days) = try {
            val json = source.fetchMonthJson(useJulian, month.year, month.monthValue)
            json to parseMonth(month, json) // throws before saving if malformed
        } catch (e: Exception) {
            return saved ?: throw e
        }
        val thisMonth = YearMonth.from(today())
        if (month == thisMonth || month == thisMonth.plusMonths(1)) {
            savedMonths.putString(slot, "$month|${today()}|$json")
        }
        months[monthKey] = days
        return days
    }

    private fun parseMonth(month: YearMonth, json: String): List<OrthoDay> {
        val dates = (1..month.lengthOfMonth()).map(month::atDay)
        val array = JSONArray(json)
        val days = dates.indices.map { OrthocalParser.parse(array.getJSONObject(it)) }
        // A list out of step would put a fast on the wrong day. Sunday is 0.
        check(array.length() == dates.size && dates.zip(days).all { (date, day) -> day.weekday == date.dayOfWeek.value % 7 })
        return days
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
        private const val MONTH_KEPT_DAYS = 7L
        private const val MONTHS_FILE = "app.patinaandpolish.simplyorthodox.Months"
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
                    PrefsKeyValueStore(context, MONTHS_FILE),
                    PrefsKeyValueStore(context, SETTINGS_FILE),
                ).also { instance = it }
            }
    }
}
