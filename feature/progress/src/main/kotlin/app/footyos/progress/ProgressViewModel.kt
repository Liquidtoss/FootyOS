package app.footyos.progress

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.footyos.data.MatchRepository
import app.footyos.data.SettingsRepository
import app.footyos.data.TrainingRepository
import app.footyos.data.WeightRepository
import app.footyos.data.WeightSummary
import app.footyos.data.local.MatchEntity
import app.footyos.data.local.PerformanceTestEntity
import java.time.LocalDate
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

internal data class ProgressState(
    val weight: WeightSummary = WeightSummary(),
    val matches: List<MatchEntity> = emptyList(),
    val tests: List<PerformanceTestEntity> = emptyList(),
)

internal class ProgressViewModel(
    private val settings: SettingsRepository,
    weights: WeightRepository,
    matches: MatchRepository,
    training: TrainingRepository,
) : ViewModel() {
    val state = combine(
        WeightSummary.observe(settings, weights),
        matches.matches,
        training.performanceTests,
        ::ProgressState,
    ).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ProgressState())

    fun adjustCalories(change: Int) {
        viewModelScope.launch { settings.adjustCalories(change, LocalDate.now()) }
    }
}
