package app.footyos.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.footyos.data.SettingsRepository
import app.footyos.data.WeightRepository
import app.footyos.data.WeightSummary
import app.footyos.data.local.WeightEntity
import java.time.LocalDate
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

internal class TodayViewModel(
    private val settings: SettingsRepository,
    private val weights: WeightRepository,
) : ViewModel() {
    val state = WeightSummary.observe(settings, weights)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), WeightSummary())

    fun saveWeight(kilograms: Double) {
        viewModelScope.launch { weights.saveWeight(WeightEntity(LocalDate.now().toString(), kilograms)) }
    }

    fun adjustCalories(change: Int) {
        viewModelScope.launch { settings.adjustCalories(change, LocalDate.now()) }
    }
}
