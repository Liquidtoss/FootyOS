package app.footyos.training

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import app.footyos.data.local.WorkoutEntryEntity
import app.footyos.domain.Exercise
import app.footyos.domain.TrainingRecords
import app.footyos.ui.components.FigureCredit
import app.footyos.ui.theme.LocalFootyColors
import app.footyos.ui.theme.MainButton
import app.footyos.ui.theme.QuietButton
import app.footyos.ui.theme.Space
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale

/**
 * A dialog in the app's look: on the surface color, so the quiet fill of its buttons shows,
 * with its [buttons] one under the other, each as wide as the dialog. Back and a tap beside
 * it call [onDismiss].
 */
@Composable
private fun SessionDialog(title: String, onDismiss: () -> Unit, buttons: @Composable () -> Unit, content: @Composable () -> Unit) {
    val colors = LocalFootyColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.x8)) { buttons() } },
        title = { Text(title) },
        text = content,
        containerColor = colors.surface,
        titleContentColor = colors.ink,
        textContentColor = colors.mute,
    )
}

/**
 * Asks before a guided exercise is left with sets that aren't saved. With [sets] it offers to
 * log that many finished sets first. Back and a tap beside the dialog mean keep going.
 */
@Composable
internal fun LeaveExerciseDialog(sets: Int?, detail: String, onLog: () -> Unit, onLeave: () -> Unit, onStay: () -> Unit) {
    SessionDialog(
        title = "Leave this exercise?",
        onDismiss = onStay,
        buttons = {
            // Keeping the finished sets is what most leave for, so it is the one main button here.
            if (sets != null) MainButton(LogRules.logSets(sets), onLog)
            QuietButton("Keep going", onStay, Modifier.fillMaxWidth())
            QuietButton("Leave without saving", onLeave, Modifier.fillMaxWidth())
        },
    ) {
        Text(detail, style = MaterialTheme.typography.bodyLarge)
    }
}

/** Every exercise of the session in order, to jump to one. It says which are logged today and which one is open. */
@Composable
internal fun ExerciseListDialog(
    exercises: List<Exercise>,
    currentId: String,
    savedIds: Set<String>,
    onPick: (Exercise) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalFootyColors.current
    SessionDialog("All exercises", onDismiss, buttons = { QuietButton("Close", onDismiss, Modifier.fillMaxWidth()) }) {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            exercises.forEachIndexed { index, exercise ->
                val current = exercise.id == currentId
                Row(
                    Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = Space.x48)
                        .rowButton("open this exercise") { onPick(exercise) }
                        .padding(horizontal = Space.x8, vertical = Space.x4),
                    horizontalArrangement = Arrangement.spacedBy(Space.x8),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "${index + 1}. ${exercise.name}",
                        Modifier.weight(1f),
                        style = if (current) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge,
                        color = colors.ink,
                    )
                    if (exercise.id in savedIds) {
                        Icon(Icons.Filled.Check, contentDescription = "logged today", modifier = Modifier.size(Space.x16), tint = colors.ink)
                    } else if (current) {
                        Text("now", style = MaterialTheme.typography.bodyMedium, color = colors.mute)
                    }
                }
            }
            // The guided player shows the clips with nothing around them, so their credit is here.
            Box(Modifier.padding(top = Space.x16)) { FigureCredit() }
        }
    }
}

/** The heaviest, longest and most sets [exercise] was ever logged with, and its last ten sessions. */
@Composable
internal fun TrainingHistoryDialog(exercise: Exercise, entries: List<WorkoutEntryEntity>, onDismiss: () -> Unit) {
    val colors = LocalFootyColors.current
    val history = remember(exercise.id, entries) { TrainingRecords.history(exercise.id, entries) }
    SessionDialog("Personal bests", onDismiss, buttons = { QuietButton("Close", onDismiss, Modifier.fillMaxWidth()) }) {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Space.x16)) {
            Text(exercise.name, style = MaterialTheme.typography.titleMedium, color = colors.ink)
            if (history.isEmpty()) {
                Text("Nothing logged yet. Your first session sets the numbers to beat.", style = MaterialTheme.typography.bodyLarge)
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(Space.x8)) {
                    history.mapNotNull { it.loadLb }.maxOrNull()?.let { Fact("Heaviest", "${TrainingRecords.number(it)} lb") }
                    history.mapNotNull { it.reps }.maxOrNull()?.let { Fact("Most reps", "$it a set") }
                    Fact("Most sets", "${history.maxOf { it.sets }}")
                }
                Text(
                    "A reps best only counts against the same load. These are the sets you logged, not an estimate of your maximum.",
                    style = MaterialTheme.typography.bodyLarge,
                )
                HorizontalDivider(color = colors.line)
                Column(verticalArrangement = Arrangement.spacedBy(Space.x8)) {
                    Text("Recent sessions", Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium, color = colors.ink)
                    history.take(RECENT_SESSIONS).forEach { Fact(dayText(it.date), LogRules.lastTime(it)) }
                }
            }
        }
    }
}

private const val RECENT_SESSIONS = 10

/** A name and its value on one line, read out as one. */
@Composable
private fun Fact(name: String, value: String) {
    val colors = LocalFootyColors.current
    Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { }, horizontalArrangement = Arrangement.spacedBy(Space.x16)) {
        Text(name, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, color = colors.ink)
        Text(value, style = MaterialTheme.typography.bodyLarge, color = colors.mute)
    }
}

private val DayFormat = DateTimeFormatter.ofPattern("EEE d MMM yyyy", Locale.ENGLISH)

/** "Wed 23 Dec 2026" for a stored date. One that can't be read is shown as it is stored. */
private fun dayText(date: String): String =
    try { LocalDate.parse(date).format(DayFormat) } catch (_: DateTimeParseException) { date }

/**
 * Makes a button of a row or a panel, which is too wide to sink like a button: it takes the
 * quiet fill while a finger is on it, with no ripple, and a ring while a keyboard has it.
 * A screen reader says "double tap to [does]".
 */
@Composable
internal fun Modifier.rowButton(does: String, shape: Shape = MaterialTheme.shapes.small, onClick: () -> Unit): Modifier {
    val colors = LocalFootyColors.current
    val touches = remember { MutableInteractionSource() }
    val pressed by touches.collectIsPressedAsState()
    val focused by touches.collectIsFocusedAsState()
    return this
        .clip(shape)
        .then(if (pressed) Modifier.background(colors.quiet) else Modifier)
        .then(if (focused) Modifier.border(Space.x4, colors.ink, shape) else Modifier)
        .clickable(interactionSource = touches, indication = null, onClickLabel = does, role = Role.Button, onClick = onClick)
}
