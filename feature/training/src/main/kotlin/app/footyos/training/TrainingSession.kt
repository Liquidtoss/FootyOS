package app.footyos.training

import android.os.SystemClock
import android.speech.tts.TextToSpeech
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.LastBaseline
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import app.footyos.data.local.WorkoutEntryEntity
import app.footyos.domain.*
import app.footyos.ui.components.ExerciseClip
import app.footyos.ui.components.ExerciseReferenceDialog
import app.footyos.ui.components.FigureCredit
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
 * One session, an exercise at a time. Whoever has already asked how to go through it says so
 * with [guidedOnly]: true for the guided timer, false for plain logging. The choice between the
 * two is then left out here and the stored one stays as it is. [startAt] is the exercise to
 * open on. With the guided timer chosen, its setup countdown starts at once.
 *
 * The two take their room differently. Plain logging is a column for a page that scrolls. The
 * guided player fills the room it is given, the clip in the top half, and wants a height to
 * fill. It handles Back and its close button by calling [onLeave], and its countdown waits
 * while [covered], which is for a dialog of the caller's lying over it. [onSessionActive]
 * hears when a guided exercise starts and stops running.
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
) {
    val context = LocalContext.current
    val preferences = remember { context.getSharedPreferences("training", 0) }
    var guided by rememberSaveable { mutableStateOf(guidedOnly ?: preferences.getBoolean("guided", true)) }
    val firstId = exercises.firstOrNull { it.id == startAt }?.id ?: exercises.first().id
    var selectedId by rememberSaveable(exercises.map { it.id }) { mutableStateOf(firstId) }
    val exercise = exercises.firstOrNull { it.id == selectedId } ?: exercises.first()
    val exerciseAnchor = remember { BringIntoViewRequester() }
    val index = exercises.indexOf(exercise)
    val next = exercises.getOrNull(index + 1)
    var menu by remember { mutableStateOf(false) }
    var reference by remember { mutableStateOf(false) }
    var active by remember { mutableStateOf(false) }
    var pendingId by remember { mutableStateOf<String?>(null) }
    var logging by remember { mutableStateOf(false) }
    var result by rememberSaveable { mutableStateOf("") }
    var records by remember { mutableStateOf(false) }
    var startNextId by rememberSaveable { mutableStateOf(if (guidedOnly == true && startAt != null) firstId else "") }
    var lastSavedId by rememberSaveable { mutableStateOf("") }
    val savedIds = completed + listOf(lastSavedId).filter { it.isNotBlank() }
    val count = exercises.count { it.id in savedIds }
    fun select(id: String) {
        if (id != exercise.id) {
            if (active) pendingId = id else { startNextId = ""; selectedId = id }
        }
        menu = false
    }
    if (guided) {
        // What the last save said, shown where the player has a quiet moment for it.
        val note = listOfNotNull(
            result.takeIf { it.isNotBlank() },
            "Every exercise of this session is logged.".takeIf { count == exercises.size },
        ).joinToString("\n").ifBlank { null }
        key(exercise.id) {
            GuidedPlayer(
                exercise = exercise,
                place = "Exercise ${index + 1} of ${exercises.size}",
                autoStart = startNextId == exercise.id,
                covered = covered || menu || logging || pendingId != null,
                note = note,
                onActive = { active = it; onSessionActive(it) },
                onLog = { logging = true },
                onList = { menu = true },
                onLeave = onLeave,
            )
        }
    } else Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        LaunchedEffect(exercise.id) { exerciseAnchor.bringIntoView() }
        if (!active && guidedOnly == null) {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                listOf("Guided", "Simple").forEachIndexed { mode, label ->
                    SegmentedButton(
                        selected = guided == (mode == 0),
                        onClick = { startNextId = ""; guided = mode == 0; preferences.edit().putBoolean("guided", guided).apply() },
                        shape = SegmentedButtonDefaults.itemShape(mode, 2),
                    ) { Text(label) }
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("$count / ${exercises.size} logged today", color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 12.dp))
            TextButton(onClick = { menu = true }) { Text("Session list") }
        }
        LinearProgressIndicator(progress = { count.toFloat() / exercises.size }, modifier = Modifier.fillMaxWidth())
        if (result.isNotBlank()) Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = MaterialTheme.shapes.medium) {
            Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Default.EmojiEvents, null, tint = MaterialTheme.colorScheme.primary)
                Text(result, style = MaterialTheme.typography.bodyMedium)
            }
        }
        if (count == exercises.size) Text("Session complete • every exercise logged. Great work!", color = MaterialTheme.colorScheme.primary)
        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(Modifier.weight(1f).bringIntoViewRequester(exerciseAnchor)) {
                        Text("EXERCISE ${index + 1} OF ${exercises.size}${if (exercise.id in savedIds) "  •  LOGGED" else ""}",
                            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        Text(exercise.name, style = MaterialTheme.typography.titleLarge)
                        Text(exercise.prescription, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { reference = true }) { Icon(Icons.Default.PlayArrow, "View form") }
                }
                if (!active) {
                    val previous = TrainingRecords.history(exercise.id, history).firstOrNull()
                    Text(previous?.let { "Last time • ${TrainingRecords.summary(it)}" } ?: "First time? This session sets your baseline.",
                        style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = { records = true }, contentPadding = PaddingValues(0.dp)) {
                        Icon(Icons.Default.EmojiEvents, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Personal bests & history")
                    }
                }
                Button(onClick = { logging = true }, modifier = Modifier.fillMaxWidth()) { Text("Log sets") }
                HorizontalDivider()
                Text(next?.let { "UP NEXT • ${it.name}" } ?: "FINAL EXERCISE • finish strong", style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (index > 0) OutlinedButton(onClick = { select(exercises[index - 1].id) }) { Text("Previous") }
                    if (next != null) FilledTonalButton(onClick = { select(next.id) }, modifier = Modifier.weight(1f)) {
                        Text("Next exercise")
                        Spacer(Modifier.width(6.dp))
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, null, Modifier.size(18.dp))
                    } else TextButton(onClick = { menu = true }) { Text("Review session") }
                }
                if (next != null && exercise.id !in savedIds) Text("Next skips this exercise without logging it.", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
    if (menu) AlertDialog(
        onDismissRequest = { menu = false }, title = { Text("Your session") },
        text = { Column(Modifier.verticalScroll(rememberScrollState())) {
            exercises.forEachIndexed { i, item ->
                TextButton(onClick = { select(item.id) }, modifier = Modifier.fillMaxWidth()) {
                    Text("${i + 1}. ${item.name}  ${if (item.id in savedIds) "✓" else if (item.id == exercise.id) "• Current" else ""}", modifier = Modifier.fillMaxWidth())
                }
            }
            // The guided player shows the clips with nothing around them, so their credit is here.
            FigureCredit()
        } }, confirmButton = { TextButton(onClick = { menu = false }) { Text("Close") } },
    )
    pendingId?.let { id -> AlertDialog(
        onDismissRequest = { pendingId = null }, title = { Text("Move to another exercise?") },
        text = { Text("Your current timer will end. Unlogged sets won't be saved.") },
        confirmButton = { TextButton(onClick = { startNextId = ""; selectedId = id; pendingId = null }) { Text("Move on") } },
        dismissButton = { TextButton(onClick = { pendingId = null }) { Text("Keep training") } },
    ) }
    if (reference) ExerciseReferenceDialog(exercise) { reference = false }
    if (records) TrainingHistoryDialog(exercise, history) { records = false }
    if (logging) TrainingLogDialog(exercise, history, next != null, onSave, onDismiss = { logging = false }) { _, achievements ->
        lastSavedId = exercise.id
        result = "${exercise.name} saved" + if (achievements.isEmpty()) " • session logged ✓" else "\n${achievements.joinToString("\n")}"
        logging = false
        if (next != null) { startNextId = if (guided) next.id else ""; selectedId = next.id }
    }
}

@Composable
internal fun TrainingHistoryDialog(exercise: Exercise, entries: List<WorkoutEntryEntity>, onDismiss: () -> Unit) {
    val history = TrainingRecords.history(exercise.id, entries)
    AlertDialog(onDismissRequest = onDismiss, title = { Text("Personal bests") },
        text = { Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(exercise.name, style = MaterialTheme.typography.titleMedium)
            if (history.isEmpty()) Text("Log your first session to start building your records.")
            else {
                history.mapNotNull { it.loadLb }.maxOrNull()?.let { Text("Heaviest • ${TrainingRecords.number(it)} lb", color = MaterialTheme.colorScheme.primary) }
                history.mapNotNull { it.reps }.maxOrNull()?.let { Text("Most reps • $it / set") }
                Text("Most sets • ${history.maxOf { it.sets }}")
                Text("Rep PB celebrations compare the same load. These records describe logged sets, not estimated max strength.", style = MaterialTheme.typography.bodySmall)
                HorizontalDivider()
                Text("Recent sessions", style = MaterialTheme.typography.titleSmall)
                history.take(10).forEach { Text("${it.date}\n${TrainingRecords.summary(it)}", style = MaterialTheme.typography.bodySmall) }
            }
        } }, confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } })
}

@Composable
private fun TrainingLogDialog(
    exercise: Exercise, history: List<WorkoutEntryEntity>, hasNext: Boolean,
    onSave: suspend (WorkoutEntryEntity) -> Unit, onDismiss: () -> Unit,
    onSaved: (WorkoutEntryEntity, List<String>) -> Unit,
) {
    val previous = remember { TrainingRecords.history(exercise.id, history) }
    var load by rememberSaveable { mutableStateOf(previous.firstOrNull()?.loadLb?.let(TrainingRecords::number) ?: "") }
    var sets by rememberSaveable { mutableStateOf(exercise.drillPlan().sets.toString()) }
    var reps by rememberSaveable { mutableStateOf("") }
    var rpe by rememberSaveable { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val timed = exercise.drillPlan().seconds != null
    val valid = sets.toIntOrNull() in 1..100 && (timed || reps.toIntOrNull() in 1..1000) &&
        (load.isBlank() || load.toDoubleOrNull()?.let { it.isFinite() && it in 0.0..2000.0 } == true) &&
        (rpe.isBlank() || rpe.toIntOrNull() in 1..10)
    AlertDialog(onDismissRequest = { if (!saving) onDismiss() }, title = { Text("Log ${exercise.name}") },
        text = { Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            previous.firstOrNull()?.let { Text("Last time • ${TrainingRecords.summary(it)}", color = MaterialTheme.colorScheme.primary) }
            Text("Enter what you actually completed. Reps are per set${if (exercise.drillPlan().sides == 2) " on each side" else ""}.", style = MaterialTheme.typography.bodySmall)
            OutlinedTextField(load, { load = decimalText(it) }, label = { Text("Load lb (optional)") }, enabled = !saving, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
            OutlinedTextField(sets, { sets = it }, label = { Text("Sets (1–100)") }, enabled = !saving, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
            if (!timed) OutlinedTextField(reps, { reps = it }, label = { Text("Reps per set (1–1000)") }, enabled = !saving, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
            OutlinedTextField(rpe, { rpe = it }, label = { Text("Effort / RPE 1–10 (optional)") }, enabled = !saving, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
            if (timed) Text("Timed exercise: saves completed sets, not duration records.", style = MaterialTheme.typography.bodySmall)
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        } },
        confirmButton = { TextButton(enabled = valid && !saving, onClick = {
            saving = true
            val entry = WorkoutEntryEntity(date = LocalDate.now().toString(), exerciseId = exercise.id,
                loadLb = load.toDoubleOrNull(), sets = sets.toInt(), reps = if (timed) null else reps.toInt(), rpe = rpe.toIntOrNull())
            scope.launch {
                try { onSave(entry); onSaved(entry, TrainingRecords.achievements(entry, previous)) }
                catch (cancel: CancellationException) { throw cancel }
                catch (_: Exception) { error = "Couldn't save. Your entry is still here. Try again." }
                finally { saving = false }
            }
        }) { Text(if (saving) "Saving…" else if (hasNext) "Save & next" else "Save & finish") } },
        dismissButton = { TextButton(enabled = !saving, onClick = onDismiss) { Text("Cancel") } },
    )
}

/**
 * One exercise with its timer: the clip in the top half with its buttons lying over it, and
 * below it the sets, the number that matters now, one cue and one main button. The setup and
 * every rest count down and then start the set by themselves. Nothing here pauses by hand:
 * the countdown, the clip and the voice wait while [covered], while a dialog or anything else
 * has taken the window, and while the app is out of sight, and go on afterwards.
 */
@Composable
private fun GuidedPlayer(
    exercise: Exercise,
    place: String,
    autoStart: Boolean,
    covered: Boolean,
    note: String?,
    onActive: (Boolean) -> Unit,
    onLog: () -> Unit,
    onList: () -> Unit,
    onLeave: () -> Unit,
) {
    val plan = exercise.drillPlan()
    val opening = if (autoStart) GuidedDrill().start() else GuidedDrill()
    var phase by rememberSaveable { mutableStateOf(opening.phase.name) }
    var round by rememberSaveable { mutableIntStateOf(opening.round) }
    var remaining by rememberSaveable { mutableIntStateOf(opening.remaining) }
    val drill = GuidedDrill(DrillPhase.valueOf(phase), round, remaining)
    fun update(next: GuidedDrill) { phase = next.phase.name; round = next.round; remaining = next.remaining }
    val running = drill.phase in listOf(DrillPhase.Prepare, DrillPhase.Work, DrillPhase.Rest)
    val face = faceOf(exercise, plan, drill)

    val shown by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    // A dialog is a window of its own, so the one under it loses the focus, whoever opened it.
    val paused = covered || !shown.isAtLeast(Lifecycle.State.RESUMED) || !LocalWindowInfo.current.isWindowFocused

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
    LaunchedEffect(face.spoken, audio, voiceReady, paused) {
        if (audio && voiceReady && !paused) speech?.speak(face.spoken, TextToSpeech.QUEUE_FLUSH, null, "coach") else speech?.stop()
    }
    LaunchedEffect(remaining) {
        if (audio && voiceReady && !paused && remaining in 1..3) speech?.speak(remaining.toString(), TextToSpeech.QUEUE_FLUSH, null, "countdown")
    }

    val view = LocalView.current
    DisposableEffect(running, paused) {
        val previous = view.keepScreenOn
        view.keepScreenOn = running && !paused
        onDispose { view.keepScreenOn = previous }
    }
    LaunchedEffect(running) { onActive(running) }
    DisposableEffect(Unit) { onDispose { onActive(false) } }
    LaunchedEffect(phase, round, paused) {
        if (running && !paused) {
            while (true) { delay(1000); update(GuidedDrill(DrillPhase.valueOf(phase), round, remaining).tick(plan)) }
        }
    }

    // The main button stays in its place from one phase to the next, so the second tap of a
    // double tap would land on the next phase's button. For a moment it doesn't count.
    val phaseBegan = remember(phase) { SystemClock.uptimeMillis() }
    fun onMain() {
        if (SystemClock.uptimeMillis() - phaseBegan < MAIN_TAP_WAIT_MS) return
        when (drill.phase) {
            DrillPhase.Ready -> update(drill.start())
            // The setup can be cut short like a rest. The set then starts as it would have by itself.
            DrillPhase.Prepare -> update(drill.copy(phase = DrillPhase.Work, remaining = plan.seconds ?: 0))
            DrillPhase.Work -> update(drill.finishRound(plan))
            DrillPhase.Rest -> update(drill.skipRest(plan))
            DrillPhase.Complete -> onLog()
        }
    }

    BackHandler(onBack = onLeave)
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
                    IconChip(Icons.Filled.Close, "Close the exercise", onLeave, plain = true)
                    Spacer(Modifier.weight(1f))
                    IconChip(
                        if (audio) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                        when {
                            !audio -> "Coach voice off"
                            !voiceReady -> "Coach voice on, but this phone has no voice for it"
                            else -> "Coach voice on"
                        },
                        { audio = !audio; prefs.edit().putBoolean("audio", audio).apply() },
                        plain = true,
                    )
                    IconChip(Icons.AutoMirrored.Filled.List, "All exercises", onList, plain = true)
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
                    // Read out as one: "8 reps, set 1 of 4".
                    Row(Modifier.semantics(mergeDescendants = true) { }, horizontalArrangement = Arrangement.spacedBy(Space.x8)) {
                        Text(face.number, Modifier.alignBy(LastBaseline), style = MaterialTheme.typography.displayLarge, color = colors.ink, maxLines = 1)
                        Text(face.label, Modifier.alignBy(LastBaseline), style = MaterialTheme.typography.titleLarge, color = colors.ink)
                    }
                    Text(face.cue, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Normal), color = colors.ink)
                    // Never in the middle of a set, where only the cue should be read.
                    if (note != null && drill.phase != DrillPhase.Work && drill.phase != DrillPhase.Rest) {
                        Text(note, style = MaterialTheme.typography.bodyMedium, color = colors.mute)
                    }
                }
                Row(Modifier.padding(top = Space.x16).height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(Space.x8)) {
                    when (drill.phase) {
                        DrillPhase.Rest -> QuietButton("Add 15 s", { update(drill.addRest()) }, Modifier.fillMaxHeight())
                        DrillPhase.Complete -> QuietButton("Go again", { update(GuidedDrill()) }, Modifier.fillMaxHeight())
                        else -> Unit
                    }
                    MainButton(face.main, ::onMain, Modifier.weight(1f))
                }
            }
        }
    }
}

/** How long a tap on the main button is ignored after the phase changed. */
private const val MAIN_TAP_WAIT_MS = 300L

private val NoMotion = MotionSetting(reduced = true)

/** What the player shows and says in one phase of an exercise. */
private class Face(val number: String, val label: String, val cue: String, val spoken: String, val main: String)

private fun faceOf(exercise: Exercise, plan: DrillPlan, drill: GuidedDrill): Face {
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
        DrillPhase.Complete -> Face(
            plan.sets.toString(), "sets done", "Exercise complete. Log what you did.",
            "Exercise complete. Nice work. Review and log your sets.", "Log sets",
        )
    }
}
