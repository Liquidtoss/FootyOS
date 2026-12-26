package app.footyos.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.footyos.data.SettingsRepository
import app.footyos.data.WeightRepository
import app.footyos.domain.PerformancePlan
import app.footyos.ui.components.DecimalField
import app.footyos.ui.components.HeroCard
import app.footyos.ui.components.MetricCard
import app.footyos.ui.components.PageHeading
import app.footyos.ui.components.ScreenColumn
import app.footyos.ui.components.SectionCard
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
internal fun TodayScreen(settings: SettingsRepository, weights: WeightRepository, navigate: (Destination) -> Unit) {
    val viewModel = viewModel { TodayViewModel(settings, weights) }
    val state = viewModel.state.collectAsStateWithLifecycle().value ?: return
    val day = DayOfWeek.from(LocalDate.now())
    val calories = PerformancePlan.calories(day, state.settings.calorieOffset)
    ScreenColumn {
        PageHeading("Your daily edge", LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, d MMMM")))
        HeroCard("TODAY’S FOCUS", todayTraining(day), "Build strength. Move better. Show up ready.") {
            Button(onClick = { navigate(if (day in listOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY)) Destination.Training else Destination.Soccer) }, modifier = Modifier.fillMaxWidth()) { Text("View your session") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            MetricCard("$calories", "kcal target", Modifier.weight(1f))
            MetricCard("${state.settings.proteinTargetGrams} g", "protein target", Modifier.weight(1f))
        }
        SectionCard("Your trajectory") {
            Text("${"%.1f".format(state.currentKg)} kg", style = MaterialTheme.typography.headlineLarge)
            Text("Target ${state.settings.targetWeightKg.toInt()} kg · Planned ${state.goalDate}", color = MaterialTheme.colorScheme.onSurfaceVariant)
            TextButton(onClick = { navigate(Destination.Progress) }) { Text("See progress →") }
        }
        state.trend?.let { trend ->
            SectionCard("Coach check") {
                Text("Latest trend: ${"%.2f".format(trend.weeklyLossKg)} kg/week")
                when (trend.calorieAdjustment) {
                    0 -> Text("Stay the course.")
                    else -> {
                        Text("Suggested adjustment: ${trend.calorieAdjustment} kcal/day")
                        Button(onClick = { viewModel.adjustCalories(trend.calorieAdjustment) }) { Text("Apply") }
                    }
                }
            }
        }
        QuickWeight(viewModel)
    }
}

@Composable
private fun QuickWeight(viewModel: TodayViewModel) {
    var text by remember { mutableStateOf("") }
    SectionCard("Quick weigh-in") {
        DecimalField("kg", text) { text = it }
        Button(onClick = { text.toDoubleOrNull()?.let(viewModel::saveWeight); text = "" }) { Text("Save") }
    }
}

private fun todayTraining(day: DayOfWeek): String = when (day) {
    DayOfWeek.MONDAY -> "Recovery + upper body + prehab"
    DayOfWeek.TUESDAY -> "11v11 match • 8–10 pm"
    DayOfWeek.WEDNESDAY -> "Main strength + power"
    DayOfWeek.THURSDAY -> "Left-winger technical + speed • 8 pm"
    DayOfWeek.FRIDAY -> "Walking + mobility + recovery"
    DayOfWeek.SATURDAY, DayOfWeek.SUNDAY -> "11v11 match • 7–9 am"
}
