package app.patinaandpolish.simplyorthodox.ui.home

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
import java.time.LocalDate

/** What Home shows for [date]: still loading when there is no [day] and it hasn't [failed]. */
data class HomeState(val date: LocalDate, val day: OrthoDay? = null, val failed: Boolean = false)

/** The date Home is showing and its content. Survives rotation, so the date does too. */
class HomeViewModel(
    private val load: suspend (LocalDate) -> OrthoDay?,
    today: () -> LocalDate = LocalDate::now,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
) : ViewModel() {

    private val _state = MutableStateFlow(HomeState(today()))
    val state: StateFlow<HomeState> = _state.asStateFlow()

    private var loading: Job? = null

    init {
        show(_state.value.date)
    }

    fun show(date: LocalDate) {
        loading?.cancel() // or a slow earlier date could land on top of this one
        _state.value = HomeState(date)
        loading = scope.launch {
            val day = load(date)
            _state.value = HomeState(date, day, failed = day == null)
        }
    }

    fun step(days: Long) = show(_state.value.date.plusDays(days))

    fun retry() = show(_state.value.date)

    override fun onCleared() = scope.cancel()
}
