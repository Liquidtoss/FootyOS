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
import app.footyos.data.local.WeightEntity
import app.footyos.ui.components.loadState
import java.time.LocalDate
import kotlinx.coroutines.flow.combine

/** Everything Progress draws: the weigh-ins with the settings they are judged by, the matches newest first, and the tests. */
internal data class ProgressState(
    val weight: WeightSummary = WeightSummary(),
    val matches: List<MatchEntity> = emptyList(),
    val tests: List<PerformanceTestEntity> = emptyList(),
)

internal class ProgressViewModel(
    private val settings: SettingsRepository,
    private val weights: WeightRepository,
    matches: MatchRepository,
    private val training: TrainingRepository,
) : ViewModel() {
    val state = combine(
        WeightSummary.observe(settings, weights),
        matches.matches,
        training.performanceTests,
        ::ProgressState,
    ).loadState(viewModelScope)

    suspend fun adjustCalories(change: Int) = settings.adjustCalories(change, LocalDate.now())

    /** Stores today's weigh-in. A second one on the same day takes the place of the first. */
    suspend fun saveWeight(kilograms: Double) = weights.saveWeight(WeightEntity(LocalDate.now().toString(), kilograms))

    /** Stores a sprint and jump test under today's date. A result that wasn't measured is null. */
    suspend fun saveTest(sprint10: Double?, sprint20: Double?, sprint30: Double?, jumpCm: Double?) =
        training.savePerformanceTest(
            PerformanceTestEntity(date = LocalDate.now().toString(), sprint10 = sprint10, sprint20 = sprint20, sprint30 = sprint30, broadJumpCm = jumpCm),
        )
}
