package app.patinaandpolish.simplyorthodox

import app.patinaandpolish.simplyorthodox.data.DayCache
import app.patinaandpolish.simplyorthodox.data.DaySource
import app.patinaandpolish.simplyorthodox.data.KeyValueStore
import app.patinaandpolish.simplyorthodox.data.OrthoRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class OrthoRepositoryTest {

    private class FakeStore : KeyValueStore {
        val map = HashMap<String, String>()
        override fun getString(key: String): String? = map[key]
        override fun putString(key: String, value: String) {
            map[key] = value
        }
        override fun remove(key: String) {
            map.remove(key)
        }
    }

    private val today = LocalDate.of(2026, 6, 18)
    private val store = FakeStore()
    private val settings = FakeStore()

    /** Every network request, as "calendar date". */
    private val requests = mutableListOf<String>()
    private var respond: (LocalDate) -> String = ::dayJson

    private val source = object : DaySource {
        override fun fetchJson(useJulian: Boolean, year: Int, month: Int, day: Int): String {
            val date = LocalDate.of(year, month, day)
            requests += (if (useJulian) "julian " else "gregorian ") + date
            return respond(date)
        }
    }

    private fun dayJson(date: LocalDate) =
        """{"year":${date.year},"month":${date.monthValue},"day":${date.dayOfMonth},"fast_level_desc":"Fast"}"""

    /** A repository with nothing in memory, as when the app's process starts. */
    private fun freshProcess() = OrthoRepository(source, DayCache(store), settings, today = { today })

    @Test
    fun loadsTodayOnTheGregorianCalendarByDefault() = runBlocking {
        val day = freshProcess().load()

        assertEquals(18, day?.day)
        assertEquals(listOf("gregorian 2026-06-18"), requests)
    }

    @Test
    fun theChosenCalendarIsUsedAndRemembered() = runBlocking {
        freshProcess().useJulian = true
        val repository = freshProcess()

        repository.load()
        repository.load(useJulian = false) // a widget with its own choice
        repository.useJulian = false
        repository.load(today.plusDays(1))

        assertEquals(
            listOf("julian 2026-06-18", "gregorian 2026-06-18", "gregorian 2026-06-19"),
            requests,
        )
    }

    @Test
    fun fetchesEachCalendarOnceThenServesFromMemory() = runBlocking {
        val repository = freshProcess()
        repeat(2) {
            repository.load(today, useJulian = false)
            repository.load(today, useJulian = true)
        }

        assertEquals(listOf("gregorian 2026-06-18", "julian 2026-06-18"), requests)
    }

    @Test
    fun browsingOtherDatesKeepsTodayOnDisk() = runBlocking {
        val browsing = freshProcess()
        for (offset in 0L..30L) browsing.load(today.plusDays(offset))
        requests.clear()

        freshProcess().load(today)

        assertEquals(emptyList<String>(), requests)
    }

    @Test
    fun browsedDatesNearTodayAreAlsoKeptOnDisk() = runBlocking {
        freshProcess().apply { load(today); load(today.plusDays(1)) }
        requests.clear()

        assertEquals(19, freshProcess().load(today.plusDays(1))?.day)
        assertEquals(emptyList<String>(), requests)
    }

    @Test
    fun diskCacheStaysBounded() = runBlocking {
        val repository = freshProcess()
        for (offset in -30L..30L) repository.load(today.plusDays(offset))

        assertEquals(7, store.map.values.count { it.startsWith("{") })
    }

    @Test
    fun failedFetchReturnsNullAndIsRetried() = runBlocking {
        val repository = freshProcess()
        respond = { throw RuntimeException("network down") }
        assertNull(repository.load(today))

        respond = ::dayJson
        assertEquals(18, repository.load(today)?.day)
    }

    @Test
    fun malformedResponseReturnsNullAndIsNotCached() = runBlocking {
        respond = { "not json" }
        assertNull(freshProcess().load(today))

        respond = ::dayJson
        assertEquals(18, freshProcess().load(today)?.day)
    }
}
