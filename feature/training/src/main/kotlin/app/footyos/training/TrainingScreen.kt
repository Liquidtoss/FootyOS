package app.footyos.training

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.footyos.data.TrainingRepository
import app.footyos.data.local.WorkoutEntryEntity
import app.footyos.domain.Exercise
import app.footyos.domain.ExerciseCatalog
import app.footyos.domain.SessionKind
import app.footyos.domain.TrainRules
import app.footyos.domain.TrainingRecords
import app.footyos.domain.WeekPlan
import app.footyos.ui.components.ExerciseReferenceDialog
import app.footyos.ui.components.ExerciseStill
import app.footyos.ui.components.FigureCredit
import app.footyos.ui.components.Load
import app.footyos.ui.components.loadState
import app.footyos.ui.theme.IconChip
import app.footyos.ui.theme.LeaveDialog
import app.footyos.ui.theme.Loaded
import app.footyos.ui.theme.LocalFootyColors
import app.footyos.ui.theme.MainButton
import app.footyos.ui.theme.QuietButton
import app.footyos.ui.theme.Space
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/**
 * One gym session, [kind] being Upper or Power: its exercises in order, each with a picture,
 * its sets and reps and the load it was last done with. A tap on an exercise shows how it is
 * done, and from there its personal bests. The main button goes through the session with the
 * guided timer, "Just log" without it.
 *
 * [onSessionActive] hears when the guided player takes the page over and when it gives it
 * back: the player wants the whole screen, with nothing above or below it. [below] is drawn
 * under the list, for whatever else belongs on the page.
 */
@Composable
fun TrainingScreen(
    kind: SessionKind,
    repository: TrainingRepository,
    onSessionActive: (Boolean) -> Unit,
    below: @Composable () -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    val workouts by remember(repository) { repository.workouts.loadState(scope) }.collectAsStateWithLifecycle()
    var today by remember { mutableStateOf(LocalDate.now().toString()) }
    // The day can change while the screen is out of sight, and with it what counts as done.
    LifecycleResumeEffect(Unit) {
        today = LocalDate.now().toString()
        onPauseOrDispose { }
    }
    val upper = kind == SessionKind.Upper
    val plan = remember(upper) { WeekPlan.days.first { it.kind == if (upper) SessionKind.Upper else SessionKind.Power } }
    val exercises = remember(upper) { (if (upper) ExerciseCatalog.monday else ExerciseCatalog.wednesday).mapNotNull(ExerciseCatalog::byId) }

    var way by rememberSaveable { mutableStateOf(Way.List) }
    // The exercise a session opens on, fixed when it starts so that logging doesn't move it.
    var startAt by rememberSaveable { mutableStateOf<String?>(null) }
    // True while a guided exercise runs, when leaving would stop its timer.
    var running by remember { mutableStateOf(false) }
    var asking by remember { mutableStateOf(false) }
    var openId by rememberSaveable { mutableStateOf<String?>(null) }
    var records by rememberSaveable { mutableStateOf(false) }

    // Both stay null until the logged sets are read.
    val all = (workouts as? Load.Ready)?.value
    val done = remember(all, today) { all?.filter { it.date == today && it.sets > 0 }?.map { it.exerciseId }?.toSet() }
    val rows = remember(exercises, all, done) { if (all == null || done == null) null else exercises.map { rowOf(it, all, done) } }

    fun start(next: Way) {
        // The first exercise still open today, or the first of all once every one is logged.
        startAt = exercises.firstOrNull { it.id !in done.orEmpty() }?.id ?: exercises.firstOrNull()?.id
        way = next
    }

    fun leave() {
        if (running) asking = true else way = Way.List
    }

    val guiding = way == Way.Guided && all != null && done != null
    val tell by rememberUpdatedState(onSessionActive)
    DisposableEffect(guiding) {
        tell(guiding)
        onDispose { if (guiding) tell(false) }
    }

    if (way == Way.List || all == null || done == null) {
        ExerciseList(
            title = plan.title,
            // English like the rest of the app's words, whatever language the phone is set to.
            day = plan.day.getDisplayName(TextStyle.FULL, Locale.ENGLISH),
            rows = rows,
            failed = workouts is Load.Failed,
            onOpen = { openId = it.id },
            onGuided = { start(Way.Guided) },
            onLog = { start(Way.Log) },
            below = below,
        )
    } else if (way == Way.Guided) {
        // The player has the page to itself, edge to edge. Its own Back and close button lead to leave().
        TrainingSession(
            exercises = exercises,
            completed = done,
            history = all,
            onSave = repository::saveWorkout,
            onSessionActive = { running = it },
            guidedOnly = true,
            startAt = startAt,
            onLeave = ::leave,
            covered = asking,
        )
    } else {
        // Back returns to the list first. Only from there does it leave the page.
        BackHandler { leave() }
        Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(horizontal = Space.x16)) {
            IconChip(Icons.AutoMirrored.Filled.ArrowBack, "Back to the exercises", ::leave, Modifier.padding(vertical = Space.x8))
            TrainingSession(
                exercises = exercises,
                completed = done,
                history = all,
                onSave = repository::saveWorkout,
                onSessionActive = {},
                guidedOnly = false,
                startAt = startAt,
            )
            Spacer(Modifier.height(Space.x16))
        }
    }

    val open = exercises.firstOrNull { it.id == openId }
    if (open != null && all != null) {
        if (records) {
            // Closing the bests leads back to the exercise they were opened from.
            TrainingHistoryDialog(open, all) { records = false }
        } else {
            ExerciseReferenceDialog(open, onRecords = { records = true }) { openId = null }
        }
    }
    if (asking) {
        LeaveDialog(
            onStay = { asking = false },
            onLeave = {
                asking = false
                way = Way.List
            },
            title = "Leave this exercise?",
            detail = "Its timer stops here. Sets you already logged stay saved.",
        )
    }
}

/** How the page is being used: reading the list, or going through the session with the timer or without it. */
private enum class Way { List, Guided, Log }

/** What one row of the list says about its exercise. */
private class ExerciseRow(val exercise: Exercise, val setsAndReps: String, val lastLoad: String, val doneToday: Boolean)

private fun rowOf(exercise: Exercise, entries: List<WorkoutEntryEntity>, done: Set<String>): ExerciseRow {
    // The newest entry that had a load. A set done without one in between doesn't hide it.
    val load = TrainingRecords.history(exercise.id, entries).firstNotNullOfOrNull { entry -> entry.loadLb?.takeIf { it > 0.0 } }
    return ExerciseRow(
        exercise = exercise,
        // "3 × 8–12 a side" reads better in a line of text than the catalogue's "/ side".
        setsAndReps = exercise.prescription.replace(" / ", " a "),
        lastLoad = TrainRules.lastLoad(load),
        doneToday = exercise.id in done,
    )
}

/** The list itself. [rows] is null until the logged sets are read, and stays so when [failed]. */
@Composable
private fun ExerciseList(
    title: String,
    day: String,
    rows: List<ExerciseRow>?,
    failed: Boolean,
    onOpen: (Exercise) -> Unit,
    onGuided: () -> Unit,
    onLog: () -> Unit,
    below: @Composable () -> Unit,
) {
    val colors = LocalFootyColors.current
    val state: Load<List<ExerciseRow>> = rows?.let { Load.Ready(it) } ?: if (failed) Load.Failed else Load.Waiting
    // The keyboard of anything typed in under the list pushes the buttons up with it.
    Column(Modifier.fillMaxSize().imePadding()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = Space.x16)) {
            Text(
                title,
                Modifier.padding(top = Space.x8).semantics { heading() },
                style = MaterialTheme.typography.headlineLarge,
                color = colors.ink,
            )
            Text(
                // The count joins the day once it is known, so the line keeps its place meanwhile.
                if (rows == null) day else "$day, ${rows.count { it.doneToday }} of ${rows.size} done",
                style = MaterialTheme.typography.bodyLarge,
                color = colors.ink,
            )
            Spacer(Modifier.height(Space.x16))
            Loaded(state) { loaded ->
                Column {
                    loaded.forEach { row -> ExerciseLine(row) { onOpen(row.exercise) } }
                    // The pictures are of the same figure as the clips, so they carry its credit.
                    Box(Modifier.padding(top = Space.x16)) { FigureCredit() }
                }
            }
            Spacer(Modifier.height(Space.x24))
            below()
            Spacer(Modifier.height(Space.x16))
        }
        // Below the list and outside its scrolling, where a thumb reaches them at any scroll position.
        Row(Modifier.padding(Space.x16).height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(Space.x8)) {
            QuietButton("Just log", onLog, Modifier.fillMaxHeight(), enabled = rows != null)
            MainButton("Start guided", onGuided, Modifier.weight(1f), enabled = rows != null)
        }
    }
}

/** One exercise: its picture, its name over its sets and reps, and the load it was last done with. */
@Composable
private fun ExerciseLine(row: ExerciseRow, onOpen: () -> Unit) {
    val colors = LocalFootyColors.current
    val shape = MaterialTheme.shapes.small
    val touches = remember { MutableInteractionSource() }
    val pressed by touches.collectIsPressedAsState()
    val focused by touches.collectIsFocusedAsState()
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            // A row is too wide to sink like a button. It takes the quiet fill while a finger is on it, with no ripple.
            .then(if (pressed) Modifier.background(colors.quiet) else Modifier)
            .then(if (focused) Modifier.border(Space.x4, colors.ink, shape) else Modifier)
            .clickable(interactionSource = touches, indication = null, onClickLabel = "see how it is done", role = Role.Button, onClick = onOpen)
            .padding(vertical = Space.x4),
        horizontalArrangement = Arrangement.spacedBy(Space.x16),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ExerciseStill(row.exercise)
        Column(Modifier.weight(1f)) {
            Text(row.exercise.name, style = MaterialTheme.typography.titleMedium, color = colors.ink)
            Text(row.setsAndReps, style = MaterialTheme.typography.bodyMedium, color = colors.mute)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Space.x4), verticalAlignment = Alignment.CenterVertically) {
            if (row.doneToday) Icon(Icons.Filled.Check, contentDescription = "done today", modifier = Modifier.size(Space.x16), tint = colors.ink)
            Text(row.lastLoad, style = MaterialTheme.typography.bodyMedium, color = colors.mute, maxLines = 1)
        }
    }
}
