package com.lilott8apps.simpleorthodoxy.data

import android.content.Context
import java.util.Calendar
import java.util.concurrent.ConcurrentHashMap

/**
 * Loads the day's [OrthoDay], serving it from [DayCache] when possible so the
 * network is hit at most once per calendar per day. A response is only cached
 * after it both downloads and parses successfully, so failures simply retry on
 * the next update.
 *
 * Also keeps an in-memory cache of the *parsed* day, so repeated renders (e.g.
 * cosmetic config changes) skip both the disk read and the JSON parse.
 */
class OrthoRepository(
    private val source: DaySource,
    private val cache: DayCache,
) {

    private val memory = ConcurrentHashMap<String, OrthoDay>()

    /** Loads today's data for the given calendar (date taken from [now]). */
    fun loadToday(useJulian: Boolean, now: Calendar = Calendar.getInstance()): OrthoDay =
        load(
            useJulian = useJulian,
            year = now.get(Calendar.YEAR),
            // Calendar.MONTH is zero-based; the API expects 1-12.
            month = now.get(Calendar.MONTH) + 1,
            day = now.get(Calendar.DAY_OF_MONTH),
        )

    fun load(useJulian: Boolean, year: Int, month: Int, day: Int): OrthoDay {
        val calendar = if (useJulian) "julian" else "gregorian"
        val dateKey = "$year-$month-$day"
        val memKey = "$calendar|$dateKey"

        // Fast path: parsed day already in memory (no disk read, no JSON parse).
        memory[memKey]?.let { return it }

        cache.get(calendar, dateKey)?.let {
            return OrthocalParser.parse(it).also { day -> memory[memKey] = day }
        }

        val json = source.fetchJson(useJulian, year, month, day)
        val parsed = OrthocalParser.parse(json) // throws before caching if malformed
        cache.put(calendar, dateKey, json)
        memory[memKey] = parsed
        return parsed
    }

    companion object {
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
                ).also { instance = it }
            }
    }
}
