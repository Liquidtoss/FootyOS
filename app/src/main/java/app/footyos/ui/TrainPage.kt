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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.footyos.data.FoodToday
import app.footyos.data.NutritionRepository
import app.footyos.data.SettingsRepository
import app.footyos.data.TrainingRepository
import app.footyos.domain.SessionKind
import app.footyos.football.FootballScreen
import app.footyos.training.TrainingScreen
import app.footyos.ui.components.Load
import app.footyos.ui.components.SectionCard
import app.footyos.ui.components.loadState
import app.footyos.ui.theme.LocalFootyColors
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
            val scope = rememberCoroutineScope()
            val today by remember(nutrition, settings) { FoodToday.observe(settings, nutrition).loadState(scope) }.collectAsStateWithLifecycle()
            // Null until it is read, and after a failed read: the finish page then leaves the food lines out.
            val food = (today as? Load.Ready)?.value?.food
            key(picked) {
                TrainingScreen(
                    kind = picked,
                    repository = training,
                    onSessionActive = onFullScreen,
                    calories = food?.calories,
                    protein = food?.protein,
                    onFood = { onDone(Destination.Nutrition) },
                    onToday = { onDone(Destination.Today) },
                ) { UnderTheExercises() }
            }
        }
    }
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
 * Friday's recovery note. It stands here until it has its new home.
 */
@Composable
private fun UnderTheExercises() {
    if (LocalDate.now().dayOfWeek == DayOfWeek.FRIDAY) {
        SectionCard("Recovery") { Text("30–60 min easy walking pad + ~10 min mobility. No hard HIIT, sprinting, or heavy vest walking.") }
    }
}
