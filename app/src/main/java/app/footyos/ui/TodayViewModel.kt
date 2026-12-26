package app.footyos.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.footyos.data.SettingsRepository
import app.footyos.data.WeightRepository
import app.footyos.data.WeightSummary
import app.footyos.data.local.WeightEntity
import app.footyos.ui.components.screenState
import java.time.LocalDate

internal class TodayViewModel(
    private val settings: SettingsRepository,
    private val weights: WeightRepository,
) : ViewModel() {
    val state = WeightSummary.observe(settings, weights)
        .screenState(viewModelScope)

    suspend fun saveWeight(kilograms: Double) = weights.saveWeight(WeightEntity(LocalDate.now().toString(), kilograms))

    suspend fun adjustCalories(change: Int) = settings.adjustCalories(change, LocalDate.now())
}
