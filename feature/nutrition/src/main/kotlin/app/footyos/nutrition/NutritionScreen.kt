package app.footyos.nutrition

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.footyos.data.UserSettings
import app.footyos.data.local.NutritionDayEntity
import app.footyos.domain.PerformancePlan
import app.footyos.ui.components.IntegerField
import app.footyos.ui.components.Messages
import app.footyos.ui.components.MetricCard
import app.footyos.ui.components.PageHeading
import app.footyos.ui.components.ScreenColumn
import app.footyos.ui.components.SectionCard
import java.time.LocalDate

@Composable
fun NutritionScreen(dependencies: NutritionDependencies, messages: Messages) {
    val viewModel = viewModel { NutritionViewModel(dependencies.repository, dependencies.settings) }
    val settings = viewModel.settings.collectAsStateWithLifecycle().value ?: return
    var settingsOpen by rememberSaveable { mutableStateOf(false) }
    if (settingsOpen) {
        androidx.compose.ui.window.Dialog(onDismissRequest = { settingsOpen = false }) {
            Surface(shape = MaterialTheme.shapes.large) {
                Column(Modifier.heightIn(max = 650.dp).verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Nutrition settings", style = MaterialTheme.typography.titleLarge)
                        TextButton(onClick = { settingsOpen = false }) { Text("Done") }
                    }
                    NutritionGoals(settings) { protein, carbs, fat ->
                        messages.confirm("Daily goals saved") { viewModel.saveMacroGoals(protein, carbs, fat); settingsOpen = false }
                    }
                    GeminiSetup(dependencies.geminiKeys)
                    LegacyNutritionBaseline(viewModel) { baseline ->
                        messages.confirm("Previous daily totals cleared", undo = { _: Unit -> viewModel.restoreDayTotals(baseline) }) {
                            viewModel.clearDayTotals(baseline); settingsOpen = false
                        }
                    }
                }
            }
        }
    }
    ScreenColumn {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { PageHeading("Fuel your game", "NUTRITION") }
            IconButton(onClick = { settingsOpen = true }) {
                Icon(androidx.compose.material.icons.Icons.Default.Settings, contentDescription = "Nutrition settings")
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            MetricCard("${PerformancePlan.calories(LocalDate.now().dayOfWeek, settings.calorieOffset)}", "kcal target", Modifier.weight(1f))
            MetricCard("${settings.proteinTargetGrams} g", "protein target", Modifier.weight(1f))
        }
        MealPhotoCard(dependencies.geminiKeys, dependencies.geminiAnalysis, onSave = { meal, offline ->
            viewModel.saveMeal(meal, offline)
            messages.show("Meal saved: ${meal.calories} kcal")
        })
        DailyNutrition(settings, viewModel, messages)
    }
}

@Composable
private fun LegacyNutritionBaseline(viewModel: NutritionViewModel, onClear: (NutritionDayEntity) -> Unit) {
    val nutrition = viewModel.nutrition.collectAsStateWithLifecycle().value ?: return
    val baseline = nutrition.baseline ?: return
    var expanded by rememberSaveable { mutableStateOf(false) }
    TextButton(onClick = { expanded = !expanded }) { Text("Previous daily entry") }
    if (expanded) {
        Text("${baseline.calories} kcal from your previous daily entry is included in today's progress. Remove it if those foods are now logged as meals.")
        TextButton(onClick = { onClear(baseline) }) { Text("Clear previous daily totals") }
    }
}

@Composable
private fun DailyNutrition(settings: UserSettings, viewModel: NutritionViewModel, messages: Messages) {
    val nutrition = viewModel.nutrition.collectAsStateWithLifecycle().value ?: return
    val (meals, baseline) = nutrition
    SectionCard("Today's progress") {
        val metrics = listOf(
            Triple("Calories", meals.sumOf { it.calories } + (baseline?.calories ?: 0), PerformancePlan.calories(LocalDate.now().dayOfWeek, settings.calorieOffset)),
            Triple("Protein g", meals.sumOf { it.proteinGrams } + (baseline?.proteinGrams ?: 0), settings.proteinTargetGrams),
            Triple("Carbs g", meals.sumOf { it.carbsGrams } + (baseline?.carbsGrams ?: 0), settings.carbsTargetGrams),
            Triple("Fat g", meals.sumOf { it.fatGrams } + (baseline?.fatGrams ?: 0), settings.fatTargetGrams),
        )
        metrics.forEach { (label, consumed, target) ->
            Text("$label: $consumed / $target")
            androidx.compose.material3.LinearProgressIndicator(
                progress = { (consumed.toFloat() / target.coerceAtLeast(1)).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth(),
            )
            Text(if (consumed <= target) "${target - consumed} remaining" else "${consumed - target} above goal", style = MaterialTheme.typography.bodySmall)
        }

    }
    SectionCard("Today's meals") {
        if (meals.isEmpty()) Text("No meals logged yet.")
        meals.forEach { meal ->
            Text(meal.name, style = MaterialTheme.typography.titleMedium)
            Text("${meal.calories} kcal · P ${meal.proteinGrams} g · C ${meal.carbsGrams} g · F ${meal.fatGrams} g")
            var expanded by rememberSaveable(meal.id) { mutableStateOf(false) }
            TextButton(onClick = { expanded = !expanded }) { Text(if (expanded) "Hide details" else "Meal details") }
            if (expanded) {
                meal.photoName?.let { SavedMealPhoto(it) }
                TextButton(onClick = {
                    messages.confirm("${meal.name} deleted", undo = { deleted -> deleted?.let { viewModel.restoreMeal(it) } }) { viewModel.deleteMeal(meal.id) }
                }) { Text("Delete meal") }
            }
        }
    }
}

@Composable
private fun NutritionGoals(settings: UserSettings, onSave: (protein: Int, carbs: Int, fat: Int) -> Unit) {
    var protein by rememberSaveable(settings.proteinTargetGrams) { mutableStateOf(settings.proteinTargetGrams.toString()) }
    var carbs by rememberSaveable(settings.carbsTargetGrams) { mutableStateOf(settings.carbsTargetGrams.toString()) }
    var fat by rememberSaveable(settings.fatTargetGrams) { mutableStateOf(settings.fatTargetGrams.toString()) }
    SectionCard("Daily macro goals") {
        Text("Adjust these starting goals to your own plan.")
        IntegerField("Protein g", protein) { protein = it }
        IntegerField("Carbs g", carbs) { carbs = it }
        IntegerField("Fat g", fat) { fat = it }
        Button(enabled = listOf(protein, carbs, fat).all { (it.toIntOrNull() ?: 0) in 1..1000 }, onClick = {
            onSave(protein.toInt(), carbs.toInt(), fat.toInt())
        }) { Text("Save goals") }
    }
}
