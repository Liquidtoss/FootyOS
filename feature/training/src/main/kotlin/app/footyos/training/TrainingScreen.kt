package app.footyos.training

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.footyos.data.TrainingRepository
import app.footyos.domain.ExerciseCatalog
import app.footyos.domain.Limits
import app.footyos.ui.components.DecimalField
import app.footyos.ui.components.Messages
import app.footyos.ui.components.PageHeading
import app.footyos.ui.components.ScreenColumn
import app.footyos.ui.components.SectionCard
import java.time.DayOfWeek
import java.time.LocalDate

@Composable
fun TrainingScreen(repository: TrainingRepository, messages: Messages) {
    val viewModel = viewModel { TrainingViewModel(repository) }
    val workouts = viewModel.workouts.collectAsStateWithLifecycle().value ?: return
    val day = DayOfWeek.from(LocalDate.now())
    var upperBody by rememberSaveable { mutableStateOf(day == DayOfWeek.MONDAY) }
    var sessionActive by remember { mutableStateOf(false) }
    val ids = if (upperBody) ExerciseCatalog.monday else ExerciseCatalog.wednesday

    ScreenColumn {
        PageHeading("Built for the pitch", "TRAINING")
        if (!sessionActive) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(enabled = !sessionActive, selected = upperBody, onClick = { upperBody = true }, label = { Text("Monday · Upper") })
            FilterChip(enabled = !sessionActive, selected = !upperBody, onClick = { upperBody = false }, label = { Text("Wednesday · Power") })
        }
        TrainingSession(
            exercises = ids.mapNotNull(ExerciseCatalog::byId),
            completed = workouts.filter { it.date == LocalDate.now().toString() && it.sets > 0 }.map { it.exerciseId }.toSet(),
            history = workouts,
            onSave = viewModel::saveWorkout,
            onSessionActive = { sessionActive = it },
        )
        if (day == DayOfWeek.FRIDAY) {
            SectionCard("Recovery") { Text("30–60 min easy walking pad + ~10 min mobility. No hard HIIT, sprinting, or heavy vest walking.") }
        }
        PerformanceEntry(viewModel, messages)
    }
}

@Composable
private fun PerformanceEntry(viewModel: TrainingViewModel, messages: Messages) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    var s10 by remember { mutableStateOf("") }
    var s20 by remember { mutableStateOf("") }
    var s30 by remember { mutableStateOf("") }
    var jump by remember { mutableStateOf("") }
    SectionCard("Performance test • every 4–6 weeks") {
        TextButton(onClick = { expanded = !expanded }) { Text(if (expanded) "Close test" else "Record sprint & jump results") }
        AnimatedVisibility(expanded) {
          Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        DecimalField("10 m sprint (s)", s10) { s10 = it }
        DecimalField("20 m sprint (s)", s20) { s20 = it }
        DecimalField("30 m sprint (s)", s30) { s30 = it }
        DecimalField("Broad jump (cm)", jump) { jump = it }
        val sprints = listOf(s10, s20, s30)
        val valid = (sprints + jump).any { it.isNotBlank() } &&
            sprints.all { it.isBlank() || it.toDoubleOrNull()?.let { s -> s in Limits.sprintSeconds } == true } &&
            (jump.isBlank() || jump.toDoubleOrNull()?.let { cm -> cm in Limits.jumpCm } == true)
        if (!valid) Text("Fill in at least one result. Sprints take 0.5 to 30 seconds, jumps are 20 to 400 cm.", style = MaterialTheme.typography.bodySmall)
        Button(enabled = valid, onClick = {
            messages.confirm("Performance test saved") {
                viewModel.savePerformance(s10.toDoubleOrNull(), s20.toDoubleOrNull(), s30.toDoubleOrNull(), jump.toDoubleOrNull())
                s10 = ""; s20 = ""; s30 = ""; jump = ""; expanded = false
            }
        }) { Text("Save test") }
          }
        }
    }
}
