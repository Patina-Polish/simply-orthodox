package app.patinaandpolish.simplyorthodox.ui.month

import androidx.lifecycle.ViewModel
import app.patinaandpolish.simplyorthodox.data.OrthoDay
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.YearMonth

/** What the month view shows: still loading when there are no [days] and it hasn't [failed]. */
data class MonthState(
    val month: YearMonth,
    val days: List<OrthoDay>? = null,
    val failed: Boolean = false,
)

/** The month on screen and its days. Survives rotation. */
class MonthViewModel(
    private val load: suspend (YearMonth) -> List<OrthoDay>?,
    start: YearMonth,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
) : ViewModel() {

    private val _state = MutableStateFlow(MonthState(start))
    val state: StateFlow<MonthState> = _state.asStateFlow()

    private var loading: Job? = null

    init {
        show(start)
    }

    private fun show(month: YearMonth) {
        loading?.cancel() // or a slow earlier month could land on top of this one
        _state.value = MonthState(month)
        loading = scope.launch {
            val days = load(month)
            _state.value = MonthState(month, days, failed = days == null)
        }
    }

    fun step(months: Long) = show(_state.value.month.plusMonths(months))

    fun retry() = show(_state.value.month)

    override fun onCleared() = scope.cancel()
}
