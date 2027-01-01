package app.footyos.training

import android.os.SystemClock
import android.speech.tts.TextToSpeech
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.LastBaseline
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import app.footyos.data.local.WorkoutEntryEntity
import app.footyos.domain.DrillPhase
import app.footyos.domain.DrillPlan
import app.footyos.domain.Exercise
import app.footyos.domain.GuidedDrill
import app.footyos.domain.TrainingRecords
import app.footyos.domain.drillPlan
import app.footyos.ui.components.ExerciseClip
import app.footyos.ui.components.ExerciseReferenceDialog
import app.footyos.ui.theme.IconChip
import app.footyos.ui.theme.LocalFootyColors
import app.footyos.ui.theme.LocalMotion
import app.footyos.ui.theme.MainButton
import app.footyos.ui.theme.MotionSetting
import app.footyos.ui.theme.QuietButton
import app.footyos.ui.theme.SetBar
import app.footyos.ui.theme.Space
import java.time.LocalDate
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * One session, an exercise at a time, each ending in its load and reps step. Whoever has
 * already asked how to go through it says so with [guidedOnly]: true for the guided timer,
 * false for plain logging. Left out, the way stored on the phone is taken. [startAt] is the
 * exercise to open on. With the guided timer asked for, its setup countdown starts at once.
 *
 * Both fill the room they are given. Plain logging scrolls its form above a main button that
 * stays at the bottom. The guided player has the clip in the top half. On a page that scrolls
 * by itself, which has no height to fill, each is a plain column instead.
 * The player's Back and its close button ask first when sets would be lost, and call [onLeave]
 * once the user really leaves. Its countdown waits while [covered], which is for a dialog of
 * the caller's lying over it. [onSessionActive] hears when a guided exercise starts and stops
 * running.
 *
 * A save moves on to the next exercise that isn't logged today. When none follows, the session
 * is over and [onFinished] is called. Nothing is saved twice: the save button is locked while
 * a save runs and once the session is over.
 */
@Composable
fun TrainingSession(
    exercises: List<Exercise>,
    completed: Set<String>,
    history: List<WorkoutEntryEntity>,
    onSave: suspend (WorkoutEntryEntity) -> Unit,
    onSessionActive: (Boolean) -> Unit,
    guidedOnly: Boolean? = null,
    startAt: String? = null,
    onLeave: () -> Unit = {},
    covered: Boolean = false,
    onFinished: () -> Unit = {},
) {
    val context = LocalContext.current
    val guided = remember(guidedOnly) { guidedOnly ?: context.getSharedPreferences("training", 0).getBoolean("guided", true) }
    val firstId = exercises.firstOrNull { it.id == startAt }?.id ?: exercises.first().id
    var selectedId by rememberSaveable(exercises.map { it.id }) { mutableStateOf(firstId) }
    val exercise = exercises.firstOrNull { it.id == selectedId } ?: exercises.first()
    val index = exercises.indexOf(exercise)
    val plan = remember(exercise.id) { exercise.drillPlan() }
    // The exercise whose setup countdown starts by itself when it opens.
    var startNextId by rememberSaveable { mutableStateOf(if (guidedOnly == true && startAt != null) firstId else "") }
    // Where the guided timer stands. It starts over with each exercise.
    var drill by rememberSaveable(exercise.id, stateSaver = DrillSaver) {
        mutableStateOf(if (startNextId == exercise.id) GuidedDrill().start() else GuidedDrill())
    }
    // True once the exercise was ended early to log the sets finished so far.
    var cutShort by rememberSaveable(exercise.id) { mutableStateOf(false) }
    var lastSavedId by rememberSaveable { mutableStateOf("") }
    // True once the last exercise is saved. Opening another exercise from the list goes on.
    var over by rememberSaveable { mutableStateOf(false) }
    // What the last save said, shown where the next exercise has a quiet moment for it.
    var result by rememberSaveable { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }
    var saveError by remember(exercise.id) { mutableStateOf<String?>(null) }
    var menu by remember { mutableStateOf(false) }
    var reference by remember { mutableStateOf(false) }
    var records by remember { mutableStateOf(false) }
    // Where the user asked to go in the middle of an exercise: an exercise's id, or OUT.
    var leaveFor by remember { mutableStateOf<String?>(null) }

    // The stored sets arrive a moment after a save, so the exercise just saved is counted in already.
    val savedIds = if (lastSavedId.isBlank()) completed else completed + lastSavedId
    val next = exercises.drop(index + 1).firstOrNull { it.id !in savedIds }
    val previous = remember(exercise.id, history) { TrainingRecords.history(exercise.id, history) }
    val draft = rememberLogDraft(exercise, previous)
    val shownAt = remember(exercise.id) { SystemClock.uptimeMillis() }
    val scope = rememberCoroutineScope()

    fun leave(target: String) {
        if (target == OUT) {
            onLeave()
        } else {
            startNextId = ""
            over = false
            selectedId = target
        }
    }

    /** Goes to [target], after asking first when that would lose sets of a guided exercise. */
    fun ask(target: String) {
        if (saving) return
        if (guided && drill.phase != DrillPhase.Ready && !over) leaveFor = target else leave(target)
    }

    fun save(sets: Int) {
        // A second tap can arrive before the screen has changed, or land on the same button of
        // the next exercise. Neither one counts.
        if (saving || over || exercise.id != selectedId || SystemClock.uptimeMillis() - shownAt < MAIN_TAP_WAIT_MS) return
        val entry = draft.entry(exercise, LocalDate.now().toString(), sets)
        val said = LogRules.saved(exercise.name, entry, previous)
        saving = true
        saveError = null
        scope.launch {
            val stored = try {
                onSave(entry)
                true
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                false
            }
            if (!stored) {
                saveError = "Couldn't save. Your numbers are still here. Try again."
            } else {
                lastSavedId = exercise.id
                result = said
                if (next == null) {
                    over = true
                    onFinished()
                } else {
                    // After an exercise that was ended early the next one waits for its Start.
                    startNextId = if (guided && !cutShort) next.id else ""
                    selectedId = next.id
                }
            }
            saving = false
        }
    }

    val place = "Exercise ${index + 1} of ${exercises.size}"
    val saveText = LogRules.saveText(next?.name, saving, over)
    val canSave = !saving && !over
    val note = result.ifBlank { null }
    val log = @Composable { sets: Int? ->
        LogStep(
            draft = draft,
            plan = plan,
            withSets = sets == null,
            enabled = canSave,
            line = LogRules.beats(draft.entry(exercise, "", sets ?: draft.sets), previous),
            error = saveError,
        )
    }
    if (guided) {
        key(exercise.id) {
            GuidedPlayer(
                exercise = exercise,
                plan = plan,
                drill = drill,
                onDrill = { drill = it },
                place = place,
                covered = covered || menu || leaveFor != null,
                note = note,
                saveText = saveText,
                canSave = canSave,
                onSave = { save(drill.setsDone(plan)) },
                onActive = onSessionActive,
                onList = { if (!saving) menu = true },
                onClose = { ask(OUT) },
                log = { log(drill.setsDone(plan)) },
            )
        }
    } else {
        PlainLog(
            exercise = exercise,
            place = place,
            logged = exercise.id in savedIds,
            note = note,
            saveText = saveText,
            canSave = canSave,
            onSave = { save(draft.sets) },
            onHow = { reference = true },
            onList = { if (!saving) menu = true },
            log = { log(null) },
        )
    }

    if (menu) {
        ExerciseListDialog(
            exercises = exercises,
            currentId = exercise.id,
            savedIds = savedIds,
            onPick = { picked ->
                menu = false
                if (picked.id != exercise.id) ask(picked.id)
            },
            onDismiss = { menu = false },
        )
    }
    leaveFor?.let { target ->
        val sets = drill.setsDone(plan)
        val atLog = drill.phase == DrillPhase.Complete
        val kept = "The exercises you already logged stay saved."
        LeaveExerciseDialog(
            // At the load and reps step the sets are one tap from saved already.
            sets = sets.takeIf { it > 0 && !atLog },
            detail = when {
                atLog -> "The sets of this exercise aren't saved yet. $kept"
                sets > 0 -> "You finished $sets of ${plan.sets} sets. $kept"
                else -> "No set of it is finished yet, so there is nothing to log. $kept"
            },
            onLog = {
                drill = GuidedDrill(DrillPhase.Complete, round = sets * plan.sides)
                cutShort = true
                leaveFor = null
            },
            onLeave = {
                leaveFor = null
                leave(target)
            },
            onStay = { leaveFor = null },
        )
    }
    if (reference) {
        if (records) {
            // Closing the bests leads back to the exercise they were opened from.
            TrainingHistoryDialog(exercise, history) { records = false }
        } else {
            ExerciseReferenceDialog(exercise, onRecords = { records = true }) { reference = false }
        }
    }
}

/** Stands for leaving the session where an exercise's id would name the one to open. */
private const val OUT = ""

private val DrillSaver = listSaver<GuidedDrill, Any>(
    save = { listOf(it.phase.name, it.round, it.remaining) },
    restore = { GuidedDrill(DrillPhase.valueOf(it[0] as String), it[1] as Int, it[2] as Int) },
)

/**
 * The load and reps step: the steppers and the effort slider, the [line] that says whether
 * these numbers beat last time, and what went wrong if the save failed.
 */
@Composable
private fun LogStep(draft: LogDraft, plan: DrillPlan, withSets: Boolean, enabled: Boolean, line: String, error: String?) {
    val colors = LocalFootyColors.current
    Column(verticalArrangement = Arrangement.spacedBy(Space.x16)) {
        LogFields(draft, plan, withSets, enabled)
        Text(line, style = MaterialTheme.typography.titleMedium, color = colors.ink)
        if (error != null) {
            Text(error, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.error)
        }
    }
}

/**
 * One exercise logged without the timer: its name and the load and reps step, with a stepper
 * for the sets as well, scroll in the room above the main button that saves and moves on.
 * The button stays at the bottom, where the main button of every other page is. On a page
 * that scrolls by itself it is a plain column, the button last.
 */
@Composable
private fun PlainLog(
    exercise: Exercise,
    place: String,
    logged: Boolean,
    note: String?,
    saveText: String,
    canSave: Boolean,
    onSave: () -> Unit,
    onHow: () -> Unit,
    onList: () -> Unit,
    log: @Composable () -> Unit,
) {
    val colors = LocalFootyColors.current
    val top = remember { BringIntoViewRequester() }
    // The next exercise starts at its name, wherever the page was scrolled to for the last one.
    LaunchedEffect(exercise.id) { top.bringIntoView() }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // A page that scrolls by itself has no bottom to keep the button at. There the button follows the form.
        val tall = constraints.hasBoundedHeight
        Column(if (tall) Modifier.fillMaxSize() else Modifier.fillMaxWidth()) {
            Column(if (tall) Modifier.weight(1f).verticalScroll(rememberScrollState()) else Modifier, verticalArrangement = Arrangement.spacedBy(Space.x16)) {
                Column(Modifier.bringIntoViewRequester(top), verticalArrangement = Arrangement.spacedBy(Space.x4)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(Space.x16)) {
                        Text(
                            exercise.name,
                            Modifier.weight(1f).alignByBaseline().semantics { heading() },
                            style = MaterialTheme.typography.headlineMedium,
                            color = colors.ink,
                        )
                        Text(place, Modifier.alignByBaseline(), style = MaterialTheme.typography.bodyMedium, color = colors.mute, maxLines = 1)
                    }
                    Text(
                        // "3 × 8–12 a side" reads better in a line of text than the catalogue's "/ side".
                        listOfNotNull(exercise.prescription.replace(" / ", " a "), "logged today".takeIf { logged }).joinToString(", "),
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.mute,
                    )
                }
                if (note != null) Text(note, style = MaterialTheme.typography.bodyLarge, color = colors.mute)
                log()
                Row(horizontalArrangement = Arrangement.spacedBy(Space.x8)) {
                    QuietButton("How to do it", onHow)
                    QuietButton("All exercises", onList)
                }
            }
            // Below the form and outside its scrolling, where a thumb reaches it at any scroll position.
            MainButton(saveText, onSave, Modifier.padding(vertical = Space.x16), enabled = canSave)
        }
    }
}

/**
 * One exercise with its timer: the clip in the top half with its buttons lying over it, and
 * below it the sets, the number that matters now, one cue and one main button. The setup and
 * every rest count down and then start the set by themselves. While seconds are counted, a
 * chip on the clip pauses them by hand and takes them up again, and a paused timer says so
 * where the cue stands. A pause lasts no longer than what it paused: the next set or rest
 * starts running. The countdown, the clip and the voice also wait while [covered], while a
 * dialog or anything else has taken the window, and while the app is out of sight, and go on
 * afterwards. The voice says each line once: it goes on with the next one, and only a timer
 * taken up again by hand hears its line a second time.
 *
 * Once the sets are done, [log] takes the place of the number and the cue, and the main
 * button saves. Where the timer stands is the caller's to keep, as [drill], and to change
 * through [onDrill].
 */
@Composable
private fun GuidedPlayer(
    exercise: Exercise,
    plan: DrillPlan,
    drill: GuidedDrill,
    onDrill: (GuidedDrill) -> Unit,
    place: String,
    covered: Boolean,
    note: String?,
    saveText: String,
    canSave: Boolean,
    onSave: () -> Unit,
    onActive: (Boolean) -> Unit,
    onList: () -> Unit,
    onClose: () -> Unit,
    log: @Composable () -> Unit,
) {
    val running = drill.phase in listOf(DrillPhase.Prepare, DrillPhase.Work, DrillPhase.Rest)
    val logging = drill.phase == DrillPhase.Complete
    val face = faceOf(exercise, plan, drill, saveText)

    // Seconds are being counted: a setup, a rest, or a set that is held for a time.
    val counting = drill.phase == DrillPhase.Prepare || drill.phase == DrillPhase.Rest || (drill.phase == DrillPhase.Work && plan.seconds != null)
    // Paused by hand. It is over with the countdown it paused.
    var stopped by rememberSaveable(drill.phase, drill.round) { mutableStateOf(false) }
    val held = stopped && counting
    val shown by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    // A dialog is a window of its own, so the one under it loses the focus, whoever opened it.
    val paused = held || covered || !shown.isAtLeast(Lifecycle.State.RESUMED) || !LocalWindowInfo.current.isWindowFocused

    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("training", 0) }
    var audio by rememberSaveable { mutableStateOf(prefs.getBoolean("audio", true)) }
    var voiceReady by remember { mutableStateOf(false) }
    var speech by remember { mutableStateOf<TextToSpeech?>(null) }
    DisposableEffect(context) {
        val engine = TextToSpeech(context) { status -> voiceReady = status == TextToSpeech.SUCCESS }
        speech = engine
        onDispose { engine.stop(); engine.shutdown(); speech = null }
    }
    LaunchedEffect(voiceReady) {
        if (voiceReady) voiceReady = (speech?.setLanguage(Locale.US) ?: -1) >= 0
    }
    // The line that was last said, as its place in the session: lines of different sets can have the same words.
    // Each is said once. The end of a pause that wasn't asked for, as when the dialog for typing a number
    // closes or the app comes back from behind another one, says nothing again.
    val line = "${exercise.id} ${drill.phase} ${drill.round}"
    var said by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(line, face.spoken, audio, voiceReady, paused) {
        if (!audio || !voiceReady || paused) {
            speech?.stop()
        } else if (said != line) {
            said = line
            speech?.speak(face.spoken, TextToSpeech.QUEUE_FLUSH, null, "coach")
        }
    }
    LaunchedEffect(drill.remaining) {
        if (audio && voiceReady && !paused && drill.remaining in 1..3) speech?.speak(drill.remaining.toString(), TextToSpeech.QUEUE_FLUSH, null, "countdown")
    }

    val view = LocalView.current
    DisposableEffect(running, paused) {
        val previous = view.keepScreenOn
        view.keepScreenOn = running && !paused
        onDispose { view.keepScreenOn = previous }
    }
    LaunchedEffect(running) { onActive(running) }
    DisposableEffect(Unit) { onDispose { onActive(false) } }
    // The loop outlives many seconds, so it reads the timer as it stands at each one.
    val now by rememberUpdatedState(drill)
    val update by rememberUpdatedState(onDrill)
    LaunchedEffect(drill.phase, drill.round, paused) {
        if (running && !paused) {
            while (true) { delay(1000); update(now.tick(plan)) }
        }
    }

    // The main button stays in its place from one phase to the next, so the second tap of a
    // double tap would land on the next phase's button. For a moment it doesn't count.
    val phaseBegan = remember(drill.phase) { SystemClock.uptimeMillis() }
    fun onMain() {
        if (SystemClock.uptimeMillis() - phaseBegan < MAIN_TAP_WAIT_MS) return
        when (drill.phase) {
            DrillPhase.Ready -> onDrill(drill.start())
            // The setup can be cut short like a rest. The set then starts as it would have by itself.
            DrillPhase.Prepare -> onDrill(drill.copy(phase = DrillPhase.Work, remaining = plan.seconds ?: 0))
            DrillPhase.Work -> onDrill(drill.finishRound(plan))
            DrillPhase.Rest -> onDrill(drill.skipRest(plan))
            DrillPhase.Complete -> onSave()
        }
    }

    BackHandler(onBack = onClose)
    var slow by rememberSaveable { mutableStateOf(false) }
    val colors = LocalFootyColors.current
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // A page that scrolls has no height to halve. There the clip is a square and the rest follows it.
        val tall = constraints.hasBoundedHeight
        val half = maxHeight / 2
        Column(if (tall) Modifier.fillMaxSize() else Modifier.fillMaxWidth()) {
            Box((if (tall) Modifier.weight(1f) else Modifier.aspectRatio(1f)).fillMaxWidth().clipToBounds()) {
                ExerciseClip(exercise, Modifier.matchParentSize(), playing = !paused, slow = slow)
                // The chips have the plain tint, not blurred glass: the picture a GlassHost keeps
                // of what is behind its glass isn't proven to follow a playing video.
                Row(Modifier.fillMaxWidth().padding(Space.x8), horizontalArrangement = Arrangement.spacedBy(Space.x8)) {
                    IconChip(Icons.Filled.Close, "Close the exercise", onClose, plain = true)
                    Spacer(Modifier.weight(1f))
                    IconChip(
                        if (audio) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                        when {
                            !audio -> "Coach voice off"
                            !voiceReady -> "Coach voice on, but this phone has no voice for it"
                            else -> "Coach voice on"
                        },
                        {
                            audio = !audio
                            // Switched on by hand, the voice starts with the line that stands now.
                            if (audio) said = ""
                            prefs.edit().putBoolean("audio", audio).apply()
                        },
                        plain = true,
                    )
                    IconChip(Icons.AutoMirrored.Filled.List, "All exercises", onList, plain = true)
                }
                if (counting) {
                    IconChip(
                        if (held) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                        if (held) "Resume the timer" else "Pause the timer",
                        {
                            // Taken up again by hand, the timer's line is said once more.
                            if (held) said = ""
                            stopped = !held
                        },
                        Modifier.align(Alignment.BottomStart).padding(Space.x8),
                        plain = true,
                    )
                }
                IconChip(
                    if (slow) "Demo at half speed" else "Demo at normal speed",
                    { slow = !slow },
                    Modifier.align(Alignment.BottomEnd).padding(Space.x8),
                    plain = true,
                ) { Text(if (slow) "0.5×" else "1×") }
            }
            Column(
                Modifier
                    .fillMaxWidth()
                    .then(if (tall) Modifier.heightIn(min = half) else Modifier)
                    .background(colors.surface)
                    .padding(start = Space.x16, top = Space.x16, end = Space.x16, bottom = Space.x24),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                // Only this part gives way when large text needs more room than there is. The buttons stay.
                Column(
                    Modifier.weight(1f, fill = false).then(if (tall) Modifier.verticalScroll(rememberScrollState()) else Modifier),
                    verticalArrangement = Arrangement.spacedBy(Space.x16),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(Space.x8)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(Space.x16)) {
                            Text(
                                exercise.name,
                                Modifier.weight(1f).alignByBaseline().semantics { heading() },
                                style = MaterialTheme.typography.headlineMedium,
                                color = colors.ink,
                            )
                            Text(place, Modifier.alignByBaseline(), style = MaterialTheme.typography.bodyMedium, color = colors.mute, maxLines = 1)
                        }
                        // A set fills in at once, like a tab changing: it is a fact, not a movement.
                        CompositionLocalProvider(LocalMotion provides NoMotion) {
                            SetBar(drill.setsDone(plan), plan.sets, working = drill.phase == DrillPhase.Work)
                        }
                    }
                    if (logging) {
                        log()
                    } else {
                        // Read out as one: "8 reps, set 1 of 4".
                        Row(Modifier.semantics(mergeDescendants = true) { }, horizontalArrangement = Arrangement.spacedBy(Space.x8)) {
                            // A number that stands still is gray, like anything that isn't going on.
                            Text(face.number, Modifier.alignBy(LastBaseline), style = MaterialTheme.typography.displayLarge, color = if (held) colors.mute else colors.ink, maxLines = 1)
                            Text(face.label, Modifier.alignBy(LastBaseline), style = MaterialTheme.typography.titleLarge, color = colors.ink)
                        }
                        Text(
                            if (held) PAUSED else face.cue,
                            Modifier.semantics { if (held) liveRegion = LiveRegionMode.Polite },
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Normal),
                            color = colors.ink,
                        )
                        // Never in the middle of a set, where only the cue should be read.
                        if (note != null && drill.phase != DrillPhase.Work && drill.phase != DrillPhase.Rest) {
                            Text(note, style = MaterialTheme.typography.bodyLarge, color = colors.mute)
                        }
                    }
                }
                Row(Modifier.padding(top = Space.x16).height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(Space.x8)) {
                    if (drill.phase == DrillPhase.Rest) QuietButton("Add 15 s", { onDrill(drill.addRest()) }, Modifier.fillMaxHeight())
                    MainButton(face.main, ::onMain, Modifier.weight(1f), enabled = !logging || canSave)
                }
            }
        }
    }
}

/** What stands in the cue's place while the timer is paused by hand. */
internal const val PAUSED = "Paused. Resume when you're ready."

/** How long a tap on the main button is ignored after what it stands for changed. */
private const val MAIN_TAP_WAIT_MS = 300L

private val NoMotion = MotionSetting(reduced = true)

/** What the player shows and says in one phase of an exercise. */
private class Face(val number: String, val label: String, val cue: String, val spoken: String, val main: String)

private fun faceOf(exercise: Exercise, plan: DrillPlan, drill: GuidedDrill, saveText: String): Face {
    // The set being done, or the one a countdown leads to.
    val set = (drill.setsDone(plan) + 1).coerceAtMost(plan.sets)
    val side = if (plan.sides == 2) if (drill.round % 2 == 0) "first side" else "other side" else null
    val setText = listOfNotNull("set $set of ${plan.sets}", side).joinToString(", ")
    val left = drill.remaining
    val leftUnit = if (left == 1) "second" else "seconds"
    // "8–12" out of "3 × 8–12 / side". A timed exercise shows its seconds instead.
    val amount = plan.seconds?.toString() ?: exercise.prescription.substringAfter("× ").substringBefore(" /")
    val amountUnit = if (plan.seconds == null) "reps" else "seconds"
    return when (drill.phase) {
        DrillPhase.Ready -> "Get set up, then start when you're ready.".let { Face(amount, "$amountUnit, $setText", it, it, "Start") }
        DrillPhase.Prepare -> Face(
            left.toString(), "$leftUnit to get set", exercise.cues.first(),
            "Get ready for ${exercise.name}. ${exercise.cues.first()}", "Start set $set",
        )
        DrillPhase.Work -> {
            // One cue a set, the next one in the next set.
            val cue = exercise.cues.getOrElse(drill.setsDone(plan) % exercise.cues.size) { exercise.cues.first() }
            val spoken = listOfNotNull(side?.replaceFirstChar(Char::uppercase), cue).joinToString(". ")
            if (plan.seconds == null) Face(amount, "$amountUnit, $setText", cue, spoken, "Set done")
            else Face(left.toString(), "$leftUnit, $setText", cue, spoken, "Set done")
        }
        DrillPhase.Rest -> Face(
            left.toString(), "$leftUnit of rest", "Next: $setText.",
            if (side == "other side") "Switch sides. Take a breath." else "Rest. Next set coming up.", "Start set $set",
        )
        // The load and reps step stands where the number and the cue would, so only the voice and the button are left.
        DrillPhase.Complete -> Face(
            "", "", "",
            if (drill.setsDone(plan) >= plan.sets) "Exercise complete. Nice work. Set your load and reps, then save."
            else "Set your load and reps for the sets you finished, then save.",
            saveText,
        )
    }
}
