package app.footyos.data

import app.footyos.data.local.WeightEntity
import app.footyos.domain.PerformancePlan
import app.footyos.domain.WeightTrend
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/** Settings and weigh-ins together, as Today and Progress both show them. */
data class WeightSummary(
    val settings: UserSettings = UserSettings(),
    val weights: List<WeightEntity> = emptyList(),
) {
    val currentKg: Double get() = weights.lastOrNull()?.kilograms ?: settings.startingWeightKg
    val goalDate: LocalDate get() = PerformancePlan.plannedGoalDate(currentKg)
    val trend: WeightTrend? get() = WeightTrend.from(weights.map { it.kilograms })

    companion object {
        fun observe(settings: SettingsRepository, weights: WeightRepository): Flow<WeightSummary> =
            combine(settings.settings, weights.weights, ::WeightSummary)
    }
}
