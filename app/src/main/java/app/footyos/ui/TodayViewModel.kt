package app.footyos.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.footyos.data.FoodToday
import app.footyos.data.NutritionRepository
import app.footyos.data.SettingsRepository
import app.footyos.data.WeightRepository
import app.footyos.data.WeightSummary
import app.footyos.ui.components.loadState
import kotlinx.coroutines.flow.combine

/** The stored numbers Today draws: what is eaten against the day's targets, and the weigh-ins. [food] also carries the date. */
internal data class TodayState(val food: FoodToday, val weight: WeightSummary)

internal class TodayViewModel(
    settings: SettingsRepository,
    weights: WeightRepository,
    nutrition: NutritionRepository,
) : ViewModel() {
    val state = combine(FoodToday.observe(settings, nutrition), WeightSummary.observe(settings, weights), ::TodayState)
        .loadState(viewModelScope)
}
