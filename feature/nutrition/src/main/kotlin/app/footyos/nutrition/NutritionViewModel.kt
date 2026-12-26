package app.footyos.nutrition

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.footyos.data.NutritionRepository
import app.footyos.data.SettingsRepository
import app.footyos.data.UserSettings
import app.footyos.data.local.MealEntryEntity
import app.footyos.data.local.MealEstimateEntity
import app.footyos.data.local.NutritionDayEntity
import java.time.LocalDate
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Today's meals plus the older one-entry-per-day total, which counts until the user clears it. */
internal data class DayNutrition(val meals: List<MealEntryEntity> = emptyList(), val baseline: NutritionDayEntity? = null)

internal class NutritionViewModel(
    private val repository: NutritionRepository,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {
    val settings = settingsRepository.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UserSettings())

    private val today = flow {
        while (true) {
            emit(LocalDate.now().toString())
            delay(30_000)
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val nutrition = today.distinctUntilChanged().flatMapLatest { date ->
        combine(repository.meals(date), repository.dayTotals(date), ::DayNutrition)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DayNutrition())

    suspend fun saveMeal(meal: MealEntryEntity, offline: MealEstimateEntity?) = repository.saveMeal(meal, offline)

    fun deleteMeal(id: String) {
        viewModelScope.launch { repository.deleteMeal(id) }
    }

    fun saveMacroGoals(protein: Int, carbs: Int, fat: Int) {
        viewModelScope.launch { settingsRepository.updateMacros(protein, carbs, fat) }
    }

    /** Zeroes the old daily totals and keeps that day's waist and readiness. */
    fun clearDayTotals(baseline: NutritionDayEntity) {
        viewModelScope.launch {
            repository.saveDayTotals(
                baseline.copy(date = LocalDate.now().toString(), calories = 0, proteinGrams = 0, carbsGrams = 0, fatGrams = 0),
            )
        }
    }
}
