package com.lilott8apps.simpleorthodoxy

import com.lilott8apps.simpleorthodoxy.data.DayCache
import com.lilott8apps.simpleorthodoxy.data.DaySource
import com.lilott8apps.simpleorthodoxy.data.KeyValueStore
import com.lilott8apps.simpleorthodoxy.data.OrthoRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

/** In-memory [KeyValueStore] for tests. */
private class FakeStore : KeyValueStore {
    private val map = HashMap<String, String>()
    override fun getString(key: String): String? = map[key]
    override fun putString(key: String, value: String) {
        map[key] = value
    }
}

/** Records how many times each calendar day was fetched. */
private class CountingSource(private val json: String) : DaySource {
    var calls = 0
        private set
    val requested = mutableListOf<Triple<Int, Int, Int>>()

    override fun fetchJson(useJulian: Boolean, year: Int, month: Int, day: Int): String {
        calls++
        requested.add(Triple(year, month, day))
        return json
    }
}

class OrthoRepositoryTest {

    private val sampleJson = """
        {"year":2026,"month":6,"day":18,"weekday":4,"tone":1,
         "titles":[],"saints":[],"feasts":[],"fast_level_desc":"Apostles Fast",
         "readings":[]}
    """.trimIndent()

    private fun repo(source: DaySource) =
        OrthoRepository(source, DayCache(FakeStore()))

    @Test
    fun fetchesOnceThenServesFromCacheSameDay() {
        val source = CountingSource(sampleJson)
        val repository = repo(source)

        val first = repository.load(useJulian = false, year = 2026, month = 6, day = 18)
        val second = repository.load(useJulian = false, year = 2026, month = 6, day = 18)
        val third = repository.load(useJulian = false, year = 2026, month = 6, day = 18)

        assertEquals(1, source.calls)
        assertEquals("Apostles Fast", first.fastLevelDesc)
        assertEquals(first, second)
        assertEquals(first, third)
    }

    @Test
    fun differentDayTriggersANewFetch() {
        val source = CountingSource(sampleJson)
        val repository = repo(source)

        repository.load(useJulian = false, year = 2026, month = 6, day = 18)
        repository.load(useJulian = false, year = 2026, month = 6, day = 19)

        assertEquals(2, source.calls)
    }

    @Test
    fun julianAndGregorianAreCachedSeparately() {
        val source = CountingSource(sampleJson)
        val repository = repo(source)

        repository.load(useJulian = false, year = 2026, month = 6, day = 18)
        repository.load(useJulian = true, year = 2026, month = 6, day = 18)
        // Each calendar is fetched once, then cached.
        repository.load(useJulian = false, year = 2026, month = 6, day = 18)
        repository.load(useJulian = true, year = 2026, month = 6, day = 18)

        assertEquals(2, source.calls)
    }

    @Test
    fun failedFetchIsNotCachedAndRetries() {
        // Throws on the first call, succeeds on the second.
        val source = object : DaySource {
            var calls = 0
            override fun fetchJson(useJulian: Boolean, year: Int, month: Int, day: Int): String {
                calls++
                if (calls == 1) throw RuntimeException("network down")
                return sampleJson
            }
        }
        val repository = repo(source)

        assertThrows(RuntimeException::class.java) {
            repository.load(useJulian = false, year = 2026, month = 6, day = 18)
        }
        // Retry succeeds and is now served from cache.
        val day = repository.load(useJulian = false, year = 2026, month = 6, day = 18)
        repository.load(useJulian = false, year = 2026, month = 6, day = 18)

        assertEquals(2, source.calls)
        assertEquals(2026, day.year)
    }
}
