package app.footyos.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.footyos.data.NutritionRepository
import app.footyos.data.SettingsRepository
import app.footyos.data.TrainingRepository
import app.footyos.data.local.PerformanceTestEntity
import app.footyos.domain.Amount
import app.footyos.domain.Limits
import app.footyos.domain.PerformancePlan
import app.footyos.domain.SessionKind
import app.footyos.football.FootballScreen
import app.footyos.training.TrainingScreen
import app.footyos.ui.components.DecimalField
import app.footyos.ui.components.Messages
import app.footyos.ui.components.SectionCard
import app.footyos.ui.theme.LocalFootyColors
import app.footyos.ui.theme.QuietButton
import app.footyos.ui.theme.Space
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/**
 * The Train tab: a switch between the week's three sessions over the session itself. [page]
 * is Soccer for the ball session and Training for the gym, where [gym] says which of the two.
 * The switch goes away while [fullScreen], so a session in progress can't be swapped by a slip
 * of the thumb. A finished gym session leaves through [onDone], for Today or for Food.
 */
@Composable
internal fun TrainPage(
    page: Destination,
    gym: SessionKind,
    onPick: (SessionKind) -> Unit,
    fullScreen: Boolean,
    onFullScreen: (Boolean) -> Unit,
    training: TrainingRepository,
    nutrition: NutritionRepository,
    settings: SettingsRepository,
    messages: Messages,
    onMatch: () -> Unit,
    onDone: (Destination) -> Unit,
) {
    val picked = if (page == Destination.Soccer) SessionKind.Ball else gym
    Column(Modifier.fillMaxSize()) {
        if (!fullScreen) TrainSwitch(picked, onPick, Modifier.padding(horizontal = Space.x16, vertical = Space.x8))
        if (picked == SessionKind.Ball) {
            FootballScreen(onMatch)
        } else {
            // Each gym session keeps its own place: what is open in one doesn't carry over to the other.
            val food = foodToday(nutrition, settings)
            key(picked) {
                TrainingScreen(
                    kind = picked,
                    repository = training,
                    onSessionActive = onFullScreen,
                    calories = food?.first,
                    protein = food?.second,
                    onFood = { onDone(Destination.Nutrition) },
                    onToday = { onDone(Destination.Today) },
                ) { UnderTheExercises(training, messages) }
            }
        }
    }
}

/**
 * Today's calories and protein, eaten against target, or null until both are read. It adds up
 * what the Food page adds up, and stands in until the app has one place that does.
 */
@Composable
private fun foodToday(nutrition: NutritionRepository, settings: SettingsRepository): Pair<Amount, Amount>? {
    val today = remember { LocalDate.now() }
    val date = today.toString()
    val targets by settings.settings.collectAsStateWithLifecycle(null)
    val meals by remember(nutrition, date) { nutrition.meals(date) }.collectAsStateWithLifecycle(null)
    val entered by remember(nutrition, date) { nutrition.dayTotals(date) }.collectAsStateWithLifecycle(null)
    val target = targets ?: return null
    val eaten = meals ?: return null
    return Pair(
        Amount(eaten.sumOf { it.calories } + (entered?.calories ?: 0), PerformancePlan.calories(today.dayOfWeek, target.calorieOffset)),
        Amount(eaten.sumOf { it.proteinGrams } + (entered?.proteinGrams ?: 0), target.proteinTargetGrams),
    )
}

/** Ball, Power and Upper side by side, each with its day of the week. The picked one is in ink. */
@Composable
private fun TrainSwitch(picked: SessionKind, onPick: (SessionKind) -> Unit, modifier: Modifier = Modifier) {
    val colors = LocalFootyColors.current
    val gap = Space.x4
    // A segment follows the curve of the track around it: the track's radius less the gap between them.
    val segment = RoundedCornerShape(Space.x16 - gap)
    Row(
        modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(colors.track).padding(gap).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(gap),
    ) {
        TrainKinds.forEach { kind ->
            val on = kind == picked
            val touches = remember { MutableInteractionSource() }
            val focused by touches.collectIsFocusedAsState()
            val text = if (on) colors.ground else colors.ink
            Row(
                Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = Space.x48)
                    .clip(segment)
                    .then(if (on) Modifier.background(colors.ink) else Modifier)
                    .then(if (focused) Modifier.border(gap, if (on) colors.mute else colors.ink, segment) else Modifier)
                    // The fill moving over is the answer to the tap, so there is no ripple.
                    .selectable(on, interactionSource = touches, indication = null, role = Role.Tab, onClick = { onPick(kind) }),
                horizontalArrangement = Arrangement.spacedBy(gap, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(kind.name, style = MaterialTheme.typography.labelLarge, color = text, maxLines = 1)
                Text(shortDay(kind), style = MaterialTheme.typography.bodyMedium, color = text, maxLines = 1)
            }
        }
    }
}

/** "Thu" for the ball session, from the week's plan. */
private fun shortDay(kind: SessionKind): String =
    firstSession(DayOfWeek.MONDAY, listOf(kind)).day.getDisplayName(TextStyle.SHORT, Locale.getDefault())

/**
 * What the old Training screen showed under its session and the new list has no place for yet:
 * Friday's recovery note and the sprint test form. They stand here until each has its new home.
 */
@Composable
private fun UnderTheExercises(repository: TrainingRepository, messages: Messages) {
    Column(verticalArrangement = Arrangement.spacedBy(Space.x16)) {
        if (LocalDate.now().dayOfWeek == DayOfWeek.FRIDAY) {
            SectionCard("Recovery") { Text("30–60 min easy walking pad + ~10 min mobility. No hard HIIT, sprinting, or heavy vest walking.") }
        }
        SprintTest(repository, messages)
    }
}

@Composable
private fun SprintTest(repository: TrainingRepository, messages: Messages) {
    var open by rememberSaveable { mutableStateOf(false) }
    var s10 by remember { mutableStateOf("") }
    var s20 by remember { mutableStateOf("") }
    var s30 by remember { mutableStateOf("") }
    var jump by remember { mutableStateOf("") }
    SectionCard("Performance test • every 4–6 weeks") {
        QuietButton(if (open) "Close test" else "Record sprint & jump results", { open = !open })
        if (open) {
            DecimalField("10 m sprint (s)", s10) { s10 = it }
            DecimalField("20 m sprint (s)", s20) { s20 = it }
            DecimalField("30 m sprint (s)", s30) { s30 = it }
            DecimalField("Broad jump (cm)", jump) { jump = it }
            val sprints = listOf(s10, s20, s30)
            val valid = (sprints + jump).any { it.isNotBlank() } &&
                sprints.all { it.isBlank() || it.toDoubleOrNull()?.let { seconds -> seconds in Limits.sprintSeconds } == true } &&
                (jump.isBlank() || jump.toDoubleOrNull()?.let { cm -> cm in Limits.jumpCm } == true)
            if (!valid) Text("Fill in at least one result. Sprints take 0.5 to 30 seconds, jumps are 20 to 400 cm.", style = MaterialTheme.typography.bodyMedium)
            QuietButton("Save test", enabled = valid, onClick = {
                messages.confirm("Performance test saved") {
                    repository.savePerformanceTest(
                        PerformanceTestEntity(date = LocalDate.now().toString(), sprint10 = s10.toDoubleOrNull(), sprint20 = s20.toDoubleOrNull(), sprint30 = s30.toDoubleOrNull(), broadJumpCm = jump.toDoubleOrNull()),
                    )
                    s10 = ""; s20 = ""; s30 = ""; jump = ""; open = false
                }
            })
        }
    }
}
