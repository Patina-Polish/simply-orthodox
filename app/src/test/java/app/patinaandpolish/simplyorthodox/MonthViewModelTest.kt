package app.patinaandpolish.simplyorthodox

import app.patinaandpolish.simplyorthodox.data.OrthoDay
import app.patinaandpolish.simplyorthodox.data.OrthocalParser
import app.patinaandpolish.simplyorthodox.ui.month.MonthState
import app.patinaandpolish.simplyorthodox.ui.month.MonthViewModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.YearMonth

class MonthViewModelTest {

    private val december = YearMonth.of(2026, 12)
    private val january = YearMonth.of(2027, 1)

    /** Loads still waiting for an answer, oldest first. */
    private val pending = mutableListOf<Pair<YearMonth, CompletableDeferred<List<OrthoDay>?>>>()

    private val model = MonthViewModel(
        load = { month -> CompletableDeferred<List<OrthoDay>?>().also { pending += month to it }.await() },
        start = december,
        scope = CoroutineScope(Dispatchers.Unconfined),
    )

    private fun days(month: YearMonth) =
        listOf(OrthocalParser.parse("""{"year":${month.year},"month":${month.monthValue},"day":1}"""))

    private fun answer(month: YearMonth, days: List<OrthoDay>? = days(month)) {
        pending.first { it.first == month }.also { pending -= it }.second.complete(days)
    }

    @Test
    fun loadsTheFirstMonthThenStepsAcrossTheYearEnd() {
        assertEquals(MonthState(december), model.state.value)
        answer(december)
        assertEquals(MonthState(december, days(december)), model.state.value)

        model.step(1)
        assertEquals(MonthState(january), model.state.value)
        answer(january)
        assertEquals(MonthState(january, days(january)), model.state.value)
    }

    @Test
    fun aSlowEarlierMonthNeverReplacesTheLatest() {
        model.step(1) // December is still loading
        answer(january)
        answer(december)

        assertEquals(MonthState(january, days(january)), model.state.value)
    }

    @Test
    fun aFailedMonthCanBeRetried() {
        answer(december, days = null)
        assertEquals(MonthState(december, failed = true), model.state.value)

        model.retry()
        assertEquals(MonthState(december), model.state.value)
        answer(december)
        assertEquals(MonthState(december, days(december)), model.state.value)
    }
}
