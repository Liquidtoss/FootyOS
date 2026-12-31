package app.footyos.nutrition

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.footyos.data.DeletedMeal
import app.footyos.data.FoodToday
import app.footyos.data.NutritionRepository
import app.footyos.data.SettingsRepository
import app.footyos.data.local.MealEntryEntity
import app.footyos.data.local.MealEstimateEntity
import app.footyos.data.local.NutritionDayEntity
import app.footyos.ui.components.Load
import app.footyos.ui.components.loadState
import kotlinx.coroutines.flow.StateFlow

internal class NutritionViewModel(
    private val repository: NutritionRepository,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {
    /** Today's eating against today's targets. It moves on to the new day by itself at midnight. */
    val day: StateFlow<Load<FoodToday>> = FoodToday.observe(settingsRepository, repository).loadState(viewModelScope)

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
