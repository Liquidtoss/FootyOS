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
import app.footyos.ui.components.screenState
import java.time.LocalDate
import kotlinx.coroutines.flow.combine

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
    ).screenState(viewModelScope)

    suspend fun adjustCalories(change: Int) = settings.adjustCalories(change, LocalDate.now())
}
