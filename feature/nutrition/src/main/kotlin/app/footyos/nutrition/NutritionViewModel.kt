package app.footyos.nutrition

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.footyos.data.DeletedMeal
import app.footyos.data.NutritionRepository
import app.footyos.data.SettingsRepository
import app.footyos.data.local.MealEntryEntity
import app.footyos.data.local.MealEstimateEntity
import app.footyos.data.local.NutritionDayEntity
import app.footyos.ui.components.screenState
import java.time.LocalDate
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow

/** Today's meals plus the older one-entry-per-day total, which counts until the user clears it. */
internal data class DayNutrition(val meals: List<MealEntryEntity> = emptyList(), val baseline: NutritionDayEntity? = null)

internal class NutritionViewModel(
    private val repository: NutritionRepository,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {
    val settings = settingsRepository.settings.screenState(viewModelScope)

    private val today = flow {
        while (true) {
            emit(LocalDate.now().toString())
            delay(30_000)
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val nutrition = today.distinctUntilChanged().flatMapLatest { date ->
        combine(repository.meals(date), repository.dayTotals(date), ::DayNutrition)
    }.screenState(viewModelScope)

    suspend fun saveMeal(meal: MealEntryEntity, offline: MealEstimateEntity?) = repository.saveMeal(meal, offline)

    suspend fun deleteMeal(id: String) = repository.deleteMeal(id)
    suspend fun restoreMeal(meal: DeletedMeal) = repository.restoreMeal(meal)

    suspend fun saveMacroGoals(protein: Int, carbs: Int, fat: Int) = settingsRepository.updateMacros(protein, carbs, fat)

    /** Zeroes the old daily totals and keeps that day's waist and readiness. */
    suspend fun clearDayTotals(baseline: NutritionDayEntity) = repository.saveDayTotals(
        baseline.copy(calories = 0, proteinGrams = 0, carbsGrams = 0, fatGrams = 0),
    )
    suspend fun restoreDayTotals(baseline: NutritionDayEntity) = repository.saveDayTotals(baseline)
}
