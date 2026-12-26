package app.footyos.progress

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.footyos.data.MatchRepository
import app.footyos.data.SettingsRepository
import app.footyos.data.TrainingRepository
import app.footyos.data.WeightRepository
import app.footyos.domain.adviceText
import app.footyos.ui.components.Messages
import app.footyos.ui.components.PageHeading
import app.footyos.ui.components.ScreenColumn
import app.footyos.ui.components.SectionCard
import java.time.LocalDate

@Composable
fun ProgressScreen(
    settings: SettingsRepository,
    weights: WeightRepository,
    matches: MatchRepository,
    training: TrainingRepository, messages: Messages) {
    val viewModel = viewModel { ProgressViewModel(settings, weights, matches, training) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val weight = state.weight
    ScreenColumn {
        PageHeading("Every session counts", "PROGRESS")
        SectionCard("Weight trajectory") {
            Text("${"%.1f".format(weight.currentKg)} kg • ${"%.1f".format(weight.currentKg - weight.settings.targetWeightKg)} kg remaining")
            WeightChart(weight.weights, weight.settings.targetWeightKg)
        }
        SectionCard("Performance") {
            val latest = state.tests.lastOrNull()
            Text("10 m: ${latest?.sprint10 ?: "—"} s")
            Text("20 m: ${latest?.sprint20 ?: "—"} s")
            Text("30 m: ${latest?.sprint30 ?: "—"} s")
            Text("Broad jump: ${latest?.broadJumpCm ?: "—"} cm")
        }
        weight.advice(LocalDate.now())?.let { advice ->
            SectionCard("Fat-loss trend") {
                Text("${"%.2f".format(advice.weeklyLossKg)} kg/week")
                Text(adviceText(advice))
                if (advice.change != 0) Button(onClick = { messages.confirm("Calorie target updated") { viewModel.adjustCalories(advice.change) } }) { Text("Apply") }
            }
        }
        SectionCard("Matches") {
            Text("${state.matches.size} matches logged")
            state.matches.take(5).forEach { Text("${it.date}: ${it.rating ?: "—"}/10 • ${it.goals}G ${it.assists}A") }
        }
    }
}
