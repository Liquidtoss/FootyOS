package app.footyos.nutrition

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import app.footyos.data.FoodToday
import app.footyos.data.local.NutritionDayEntity
import app.footyos.data.macros
import app.footyos.domain.Macros
import app.footyos.ui.components.Load
import app.footyos.ui.theme.IconChip
import app.footyos.ui.theme.LeaveDialog
import app.footyos.ui.theme.Loaded
import app.footyos.ui.theme.LocalFootyColors
import app.footyos.ui.theme.MainButton
import app.footyos.ui.theme.QuietButton
import app.footyos.ui.theme.Space
import app.footyos.ui.theme.Stepper

/**
 * The goals for protein, carbs and fat, the setup of photo estimates, and the way to clear a
 * daily total from before meals were logged one by one. [onSave] gets the three goals in
 * grams. Leaving with goals changed and not saved asks first.
 */
@Composable
internal fun FoodGoals(
    day: Load<FoodToday>,
    keys: GeminiKeyStore,
    onSave: (protein: Int, carbs: Int, fat: Int) -> Unit,
    onClear: (NutritionDayEntity) -> Unit,
    onBack: () -> Unit,
) {
    val today = (day as? Load.Ready)?.value
    if (today == null) {
        BackHandler(onBack = onBack)
        Column(Modifier.fillMaxSize().padding(horizontal = Space.x16)) {
            GoalsTop(onBack)
            // Draws that the goals are being read, or that reading them failed.
            Loaded(day) { }
        }
        return
    }

    val stored = today.target
    // Each starts from the stored goal, and again from the new one once a save has come back.
    var protein by rememberSaveable(stored.protein) { mutableStateOf(stored.protein) }
    var carbs by rememberSaveable(stored.carbs) { mutableStateOf(stored.carbs) }
    var fat by rememberSaveable(stored.fat) { mutableStateOf(stored.fat) }
    val changed = protein != stored.protein || carbs != stored.carbs || fat != stored.fat
    var asking by rememberSaveable { mutableStateOf(false) }

    fun leave() {
        if (changed) asking = true else onBack()
    }
    BackHandler(onBack = ::leave)

    // The keyboard of the key field pushes the button up with it.
    Column(Modifier.fillMaxSize().imePadding()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = Space.x16)) {
            GoalsTop(::leave)
            Spacer(Modifier.height(Space.x8))
            Text(
                "Calories follow the week's plan: ${FoodText.grouped(stored.calories)} kcal today. Protein, carbs and fat are set here.",
                style = MaterialTheme.typography.bodyLarge,
                color = LocalFootyColors.current.ink,
            )
            Spacer(Modifier.height(Space.x24))
            Column(verticalArrangement = Arrangement.spacedBy(Space.x16)) {
                GoalStepper("Protein", protein) { protein = it }
                GoalStepper("Carbs", carbs) { carbs = it }
                GoalStepper("Fat", fat) { fat = it }
            }
            Spacer(Modifier.height(Space.x48))
            GeminiSetup(keys)
            today.entered?.takeIf { it.macros() != NOTHING }?.let { old ->
                Spacer(Modifier.height(Space.x48))
                EarlierEntry(old) { onClear(old) }
            }
            Spacer(Modifier.height(Space.x16))
        }
        MainButton("Save goals", { onSave(protein, carbs, fat) }, Modifier.padding(Space.x16), enabled = changed)
    }

    if (asking) {
        LeaveDialog(
            onStay = { asking = false },
            onLeave = {
                asking = false
                onBack()
            },
            detail = "The goals you changed here will be lost.",
        )
    }
}

@Composable
private fun GoalsTop(onBack: () -> Unit) {
    IconChip(Icons.AutoMirrored.Filled.ArrowBack, "Back to Food", onBack, Modifier.padding(vertical = Space.x8))
    Text(
        "Food goals",
        Modifier.semantics { heading() },
        style = MaterialTheme.typography.headlineLarge,
        color = LocalFootyColors.current.ink,
    )
}

/** A goal in grams, moved five at a time within what the settings accept. A tap on the number takes any whole gram. */
@Composable
private fun GoalStepper(label: String, grams: Int, onGrams: (Int) -> Unit) {
    Stepper(label, grams, GOAL_STEP, GOAL_MOST, onGrams, step = GOAL_STEP, text = "$grams g", unit = "g")
}

/** A day's total from before meals were logged one by one. It counts as eaten until it is cleared here. */
@Composable
private fun EarlierEntry(old: NutritionDayEntity, onClear: () -> Unit) {
    val colors = LocalFootyColors.current
    Column(verticalArrangement = Arrangement.spacedBy(Space.x8)) {
        Text("Previous daily entry", Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge, color = colors.ink)
        Text(
            "${FoodText.grouped(old.calories)} kcal from your previous daily entry count as eaten today. Clear them if those foods are logged as meals now.",
            style = MaterialTheme.typography.bodyLarge,
            color = colors.ink,
        )
        QuietButton("Clear previous daily totals", onClear)
    }
}

private val NOTHING = Macros(0, 0, 0, 0)
private const val GOAL_STEP = 5
private const val GOAL_MOST = 1000
