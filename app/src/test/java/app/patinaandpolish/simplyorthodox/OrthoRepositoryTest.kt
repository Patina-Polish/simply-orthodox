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
import java.time.YearMonth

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

    private var today = LocalDate.of(2026, 6, 18)
    private val store = FakeStore()
    private val monthStore = FakeStore()
    private val settings = FakeStore()

    /** Every network request, as "calendar date". */
    private val requests = mutableListOf<String>()
    private var respond: (LocalDate) -> String = ::dayJson
    private var respondMonth: (YearMonth) -> String = ::monthJson

    private val source = object : DaySource {
        override fun fetchJson(useJulian: Boolean, year: Int, month: Int, day: Int): String {
            val date = LocalDate.of(year, month, day)
            requests += (if (useJulian) "julian " else "gregorian ") + date
            return respond(date)
        }

        override fun fetchMonthJson(useJulian: Boolean, year: Int, month: Int): String {
            requests += (if (useJulian) "julian " else "gregorian ") + YearMonth.of(year, month)
            return respondMonth(YearMonth.of(year, month))
        }
    }

    private fun dayJson(date: LocalDate) =
        """{"year":${date.year},"month":${date.monthValue},"day":${date.dayOfMonth},"fast_level_desc":"Fast"}"""

    private fun monthJson(month: YearMonth) = (1..month.lengthOfMonth()).joinToString(",", "[", "]") {
        val date = month.atDay(it)
        """{"year":${date.year},"month":${date.monthValue},"day":$it,"weekday":${date.dayOfWeek.value % 7}}"""
    }

    /** A repository with nothing in memory, as when the app's process starts. */
    private fun freshProcess() = OrthoRepository(source, DayCache(store), monthStore, settings, today = { today })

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

    private val june = YearMonth.of(2026, 6)

    @Test
    fun aMonthIsOneRequest() = runBlocking {
        val repository = freshProcess()

        assertEquals((1..30).toList(), repository.loadMonth(june)?.map { it.day })
        repository.loadMonth(june)

        assertEquals(listOf("gregorian 2026-06"), requests)
    }

    /** A month's days have no verses or saints' lives, so they mustn't stand in for whole ones. */
    @Test
    fun aMonthNeverReplacesOrStandsInForAWholeDay() = runBlocking {
        val repository = freshProcess()
        repository.load(today)
        val saved = store.map.toMap()

        repository.loadMonth(june)
        assertEquals(saved, store.map)

        requests.clear()
        assertEquals("Fast", repository.load(today)?.fastLevelDesc)
        assertEquals("Fast", repository.load(today.plusDays(1))?.fastLevelDesc)
        assertEquals(listOf("gregorian ${today.plusDays(1)}"), requests)
    }

    @Test
    fun aMonthUsesTheAppsCalendar() = runBlocking {
        val repository = freshProcess()
        repository.loadMonth(june)
        repository.useJulian = true
        repository.loadMonth(june)

        assertEquals(listOf("gregorian 2026-06", "julian 2026-06"), requests)
    }

    @Test
    fun aBadMonthReturnsNullAndIsNotCached() = runBlocking {
        val oneDayOff = monthJson(june.plusMonths(1)) // other weekdays, and 31 days
        val sameLength = monthJson(YearMonth.of(2026, 9))
        val cutShort = monthJson(june).substringBeforeLast(",{") + "]"
        for (bad in listOf("not json", "[]", oneDayOff, sameLength, cutShort)) {
            respondMonth = { bad }
            assertNull(freshProcess().loadMonth(june))
        }
        respondMonth = { throw RuntimeException("network down") }
        val repository = freshProcess()
        assertNull(repository.loadMonth(june))
        assertEquals(emptyMap<String, String>(), store.map + monthStore.map)

        respondMonth = ::monthJson
        assertEquals(30, repository.loadMonth(june)?.size)
    }

    private fun goOffline() {
        respondMonth = { throw RuntimeException("network down") }
    }

    @Test
    fun thisMonthAndNextAreSavedForOfflineUse() = runBlocking {
        val browsing = freshProcess()
        for (offset in -2L..3L) browsing.loadMonth(june.plusMonths(offset))
        browsing.loadMonth(june, useJulian = true)
        requests.clear()
        goOffline()

        assertEquals(30, freshProcess().loadMonth(june)?.size)
        assertEquals(31, freshProcess().loadMonth(june.plusMonths(1))?.size)
        assertEquals(30, freshProcess().loadMonth(june, useJulian = true)?.size)
        assertEquals(emptyList<String>(), requests)
        assertNull(freshProcess().loadMonth(june.minusMonths(1)))
        assertNull(freshProcess().loadMonth(june.plusMonths(2)))
        assertNull(freshProcess().loadMonth(june.plusYears(1)))
    }

    @Test
    fun savedMonthsDoNotPileUp() = runBlocking {
        repeat(14) {
            val month = YearMonth.from(today)
            freshProcess().apply { loadMonth(month); loadMonth(month.plusMonths(1)) }
            today = today.plusMonths(1)
        }

        assertEquals(2, monthStore.map.size)
    }

    @Test
    fun aSavedMonthIsFetchedAgainAfterAWeekButStillServesOffline() = runBlocking {
        freshProcess().loadMonth(june)
        today = today.plusDays(7)
        requests.clear()
        goOffline()

        val repository = freshProcess()
        assertEquals(30, repository.loadMonth(june)?.size)
        assertEquals(1, requests.size)

        respondMonth = ::monthJson
        repository.loadMonth(june) // online again: replaces the old copy
        freshProcess().loadMonth(june) // so this needs no request
        assertEquals(2, requests.size)
    }

    @Test
    fun anUnreadableSavedMonthIsFetchedAgain() = runBlocking {
        freshProcess().loadMonth(june)
        monthStore.map.keys.toList().forEach { monthStore.map[it] = "$june|$today|not json" }

        assertEquals(30, freshProcess().loadMonth(june)?.size)
    }
}
