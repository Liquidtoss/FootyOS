package app.footyos.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import app.footyos.data.FootyRepository
import app.footyos.data.MatchRepository
import app.footyos.data.SettingsRepository
import app.footyos.data.TrainingRepository
import app.footyos.data.UserSettings
import app.footyos.data.local.MatchEntity
import app.footyos.data.local.PerformanceTestEntity
import app.footyos.data.local.WeightEntity
import app.footyos.domain.PerformancePlan
import java.time.LocalDate
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class TrendSummary(
    val weeklyLossKg: Double,
    val calorieAdjustment: Int,
)

data class AppUiState(
    val settings: UserSettings = UserSettings(),
    val weights: List<WeightEntity> = emptyList(),
    val matches: List<MatchEntity> = emptyList(),
    val tests: List<PerformanceTestEntity> = emptyList(),
) {
    val currentWeightKg: Double
        get() = weights.lastOrNull()?.kilograms ?: settings.startingWeightKg

    val goalDate: LocalDate
        get() = PerformancePlan.plannedGoalDate(currentWeightKg)

    val trend: TrendSummary?
        get() {
            if (weights.size < 10) return null
            val recent = weights.takeLast(7).map { it.kilograms }.average()
            val previous = weights.dropLast(7).takeLast(7)
            if (previous.size < 4) return null
            val previousAverage = previous.map { it.kilograms }.average()
            val weeklyLoss = PerformancePlan.weeklyLoss(previousAverage, recent)
            return TrendSummary(
                weeklyLossKg = weeklyLoss,
                calorieAdjustment = PerformancePlan.calorieAdjustment(weeklyLoss, currentWeightKg),
            )
        }
}

class AppViewModel(
    private val repository: FootyRepository,
    private val matchRepository: MatchRepository,
    private val trainingRepository: TrainingRepository,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {
    val state: StateFlow<AppUiState> = combine(
        settingsRepository.settings,
        repository.observeWeights(),
        matchRepository.matches,
        trainingRepository.performanceTests,
    ) { settings, weights, matches, tests ->
        AppUiState(settings, weights, matches, tests)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AppUiState(),
    )

    fun saveWeight(weightKg: Double) {
        viewModelScope.launch {
            repository.saveWeight(WeightEntity(LocalDate.now().toString(), weightKg))
        }
    }

    fun applyCalorieAdjustment(delta: Int) {
        viewModelScope.launch {
            settingsRepository.updateCalories(state.value.settings.calorieOffset + delta)
        }
    }

    class Factory(
        private val repository: FootyRepository,
    private val matchRepository: MatchRepository,
    private val trainingRepository: TrainingRepository,
        private val settingsRepository: SettingsRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            AppViewModel(repository, matchRepository, trainingRepository, settingsRepository) as T
    }
}
