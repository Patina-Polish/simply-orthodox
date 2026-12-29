package app.patinaandpolish.simplyorthodox

import app.patinaandpolish.simplyorthodox.data.OrthoDay
import app.patinaandpolish.simplyorthodox.data.OrthocalParser
import app.patinaandpolish.simplyorthodox.ui.home.HomeState
import app.patinaandpolish.simplyorthodox.ui.home.HomeViewModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class HomeViewModelTest {

    private val today = LocalDate.of(2026, 12, 31)
    private val tomorrow = today.plusDays(1)

    /** Loads still waiting for an answer, oldest first. */
    private val pending = mutableListOf<Pair<LocalDate, CompletableDeferred<OrthoDay?>>>()

    private val model = HomeViewModel(
        load = { date -> CompletableDeferred<OrthoDay?>().also { pending += date to it }.await() },
        today = { today },
        scope = CoroutineScope(Dispatchers.Unconfined),
    )

    private fun day(date: LocalDate) = OrthocalParser.parse(
        """{"year":${date.year},"month":${date.monthValue},"day":${date.dayOfMonth}}"""
    )

    private fun answer(date: LocalDate, day: OrthoDay? = day(date)) {
        pending.first { it.first == date }.also { pending -= it }.second.complete(day)
    }

    @Test
    fun startsByLoadingToday() {
        assertEquals(HomeState(today), model.state.value)
        answer(today)
        assertEquals(HomeState(today, day(today)), model.state.value)
    }

    @Test
    fun stepsAcrossTheYearEnd() {
        answer(today)
        model.step(1)
        assertEquals(HomeState(tomorrow), model.state.value)
        answer(tomorrow)
        assertEquals(HomeState(tomorrow, day(tomorrow)), model.state.value)
    }

    @Test
    fun aSlowEarlierLoadNeverReplacesTheLatestDate() {
        model.show(tomorrow) // today is still loading
        answer(tomorrow)
        answer(today)

        assertEquals(HomeState(tomorrow, day(tomorrow)), model.state.value)
    }

    @Test
    fun aFailedLoadCanBeRetried() {
        answer(today, day = null)
        assertEquals(HomeState(today, failed = true), model.state.value)

        model.retry()
        assertEquals(HomeState(today), model.state.value)
        answer(today)
        assertEquals(HomeState(today, day(today)), model.state.value)
    }
}
