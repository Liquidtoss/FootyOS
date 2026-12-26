package app.footyos.ui

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.compose.viewModel
import app.footyos.ui.components.PageHeading
import app.footyos.ui.components.ScreenColumn
import app.footyos.ui.components.SectionCard
import app.footyos.ui.components.WeightChart

@Composable
internal fun ProgressScreen(state: AppUiState, viewModel: AppViewModel) {
    ScreenColumn {
        PageHeading("Every session counts", "PROGRESS")
        SectionCard("Weight trajectory") {
            Text("${"%.1f".format(state.currentWeightKg)} kg • ${"%.1f".format(state.currentWeightKg - state.settings.targetWeightKg)} kg remaining")
            WeightChart(state.weights, state.settings.targetWeightKg)
        }
        SectionCard("Performance") {
            val latest = state.tests.lastOrNull()
            Text("10 m: ${latest?.sprint10 ?: "—"} s")
            Text("20 m: ${latest?.sprint20 ?: "—"} s")
            Text("30 m: ${latest?.sprint30 ?: "—"} s")
            Text("Broad jump: ${latest?.broadJumpCm ?: "—"} cm")
        }
        state.trend?.let { trend ->
            SectionCard("Fat-loss trend") {
                Text("${"%.2f".format(trend.weeklyLossKg)} kg/week")
                Text(if (trend.calorieAdjustment == 0) "On target" else "Suggested calorie change: ${trend.calorieAdjustment} kcal/day")
                if (trend.calorieAdjustment != 0) Button(onClick = { viewModel.applyCalorieAdjustment(trend.calorieAdjustment) }) { Text("Apply") }
            }
        }
        SectionCard("Matches") {
            Text("${state.matches.size} matches logged")
            state.matches.take(5).forEach { Text("${it.date}: ${it.rating ?: "—"}/10 • ${it.goals}G ${it.assists}A") }
        }
    }
}
