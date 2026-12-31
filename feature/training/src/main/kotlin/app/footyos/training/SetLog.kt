package app.footyos.training

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import app.footyos.data.local.WorkoutEntryEntity
import app.footyos.domain.DrillPlan
import app.footyos.domain.Exercise
import app.footyos.domain.TrainingRecords
import app.footyos.domain.WorkoutRecord
import app.footyos.domain.drillPlan
import app.footyos.ui.theme.ControlRules
import app.footyos.ui.theme.LocalFootyColors
import app.footyos.ui.theme.RatingSlider
import app.footyos.ui.theme.Space
import app.footyos.ui.theme.Stepper
import app.footyos.ui.theme.TypedEntry

/**
 * The numbers of one exercise while they are being set and before they are saved: the load in
 * pounds, where 0 stands for none, the sets, the reps of a set, which a timed exercise doesn't
 * have, and how hard it felt from 1 to 10, which stays null until it is rated.
 */
@Stable
internal class LogDraft(load: Double, sets: Int, reps: Int?, effort: Int? = null) {
    var load by mutableDoubleStateOf(load)
    var sets by mutableIntStateOf(sets)
    var reps by mutableStateOf(reps)
    var effort by mutableStateOf(effort)

    /** The row to store for [exercise]. The guided player counts the sets itself and gives them as [sets]. */
    fun entry(exercise: Exercise, date: String, sets: Int = this.sets) = WorkoutEntryEntity(
        date = date,
        exerciseId = exercise.id,
        loadLb = load.takeIf { it > 0.0 },
        sets = sets.coerceIn(LogRules.SETS),
        reps = reps?.coerceIn(LogRules.REPS),
        rpe = effort?.coerceIn(ControlRules.RATING_MIN, ControlRules.RATING_MAX),
    )

    companion object {
        val Saver = listSaver<LogDraft, Any?>(
            save = { listOf(it.load, it.sets, it.reps, it.effort) },
            restore = { LogDraft(it[0] as Double, it[1] as Int, it[2] as Int?, it[3] as Int?) },
        )
    }
}

/** The draft for [exercise], kept while its page is. It opens on the numbers [previous] ended with, and without an effort. */
@Composable
internal fun rememberLogDraft(exercise: Exercise, previous: List<WorkoutRecord>): LogDraft =
    rememberSaveable(exercise.id, saver = LogDraft.Saver) {
        val plan = exercise.drillPlan()
        LogDraft(LogRules.startLoad(previous), plan.sets, LogRules.startReps(exercise, plan, previous))
    }

/**
 * The steppers of the load and reps step, and under them a slider for the effort, which may
 * be left empty. A tap on a stepper's number opens it for typing, so a load is not counted up
 * to a pound at a time. [withSets] adds a stepper for the sets, for logging without the timer that
 * would have counted them. While not [enabled] the numbers hold still.
 */
@Composable
internal fun LogFields(draft: LogDraft, plan: DrillPlan, withSets: Boolean, enabled: Boolean, modifier: Modifier = Modifier) {
    // The steppers take the color of the text around them, which here is always ink.
    CompositionLocalProvider(LocalContentColor provides LocalFootyColors.current.ink) {
        Column(modifier, verticalArrangement = Arrangement.spacedBy(Space.x8)) {
            Stepper(
                label = "Load",
                text = "${TrainingRecords.number(draft.load)} lb",
                onStep = { direction -> if (enabled) draft.load = LogRules.stepLoad(draft.load, direction) },
                canLess = draft.load > LogRules.LOAD.start,
                canMore = draft.load < LogRules.LOAD.endInclusive,
                // A first load is typed in, not stepped up to from nothing. Half pounds can be typed too.
                typed = TypedEntry(draft.load, LogRules.LOAD.start, LogRules.LOAD.endInclusive, decimal = true, unit = "lb") {
                    if (enabled) draft.load = LogRules.typedLoad(it)
                },
            )
            if (withSets) {
                Stepper("Sets", draft.sets, LogRules.SETS.first, LogRules.SETS.last, { if (enabled) draft.sets = it })
            }
            draft.reps?.let { reps ->
                Stepper(if (plan.sides == 2) "Reps a side" else "Reps a set", reps, LogRules.REPS.first, LogRules.REPS.last, { if (enabled) draft.reps = it })
            }
            RatingSlider(draft.effort, { if (enabled) draft.effort = it }, Modifier.fillMaxWidth(), label = "Effort")
        }
    }
}

/** What the load and reps step decides and says, apart from drawing it. */
internal object LogRules {
    /** What the storage takes. */
    val LOAD = 0.0..2000.0
    val SETS = 1..100
    val REPS = 1..1000

    /** The load the exercise was last done with. A session without one in between doesn't hide it. */
    fun startLoad(previous: List<WorkoutRecord>): Double =
        previous.firstNotNullOfOrNull { record -> record.loadLb?.takeIf { it.isFinite() && it > 0.0 } }?.coerceIn(LOAD) ?: 0.0

    /** The reps last done, or the fewest the plan asks for: the 8 of "3 × 8–12". A timed exercise has none. */
    fun startReps(exercise: Exercise, plan: DrillPlan, previous: List<WorkoutRecord>): Int? {
        if (plan.seconds != null) return null
        val planned = exercise.prescription.substringAfter("× ").takeWhile(Char::isDigit).toIntOrNull()
        return (previous.firstNotNullOfOrNull { it.reps } ?: planned ?: REPS.first).coerceIn(REPS)
    }

    /** One pound up or down. A half pound that was stored stays a half pound. */
    fun stepLoad(load: Double, direction: Int): Double = (load + direction).coerceIn(LOAD)

    /** A load that was typed in, kept to the tenth of a pound it is shown with. */
    fun typedLoad(typed: Double): Double = (Math.round(typed.coerceIn(LOAD) * 10) / 10.0)

    /**
     * The line under the steppers: what [entry] would beat, or else what was done last time.
     * [previous] is the exercise's earlier records, the newest first.
     */
    fun beats(entry: WorkoutRecord, previous: List<WorkoutRecord>): String {
        val last = previous.firstOrNull() ?: return "First time. This sets your baseline."
        val bests = TrainingRecords.achievements(entry, previous)
        return if (bests.isEmpty()) "Last time: ${lastTime(last)}." else bests.joinToString(". ", prefix = "New best. ", postfix = ".", transform = ::plain)
    }

    /** "53 lb, 4 sets of 8", leaving out what the record doesn't have. */
    fun lastTime(record: WorkoutRecord): String {
        val sets = if (record.sets == 1) "1 set" else "${record.sets} sets"
        return listOfNotNull(
            record.loadLb?.takeIf { it > 0.0 }?.let { "${TrainingRecords.number(it)} lb" },
            record.reps?.let { "$sets of $it" } ?: sets,
        ).joinToString(", ")
    }

    /** What is said once [name] is saved, with whatever [entry] beat. */
    fun saved(name: String, entry: WorkoutRecord, previous: List<WorkoutRecord>): String =
        (listOf("$name saved") + TrainingRecords.achievements(entry, previous).map(::plain)).joinToString(". ", postfix = ".")

    /** A record line in this screen's punctuation: "Weight PB, +2 lb". */
    fun plain(line: String): String = line.replace(" • ", ", ")

    /** "Save, next goblet squat" while another exercise is still open, [next] being its name. */
    fun saveText(next: String?, saving: Boolean, over: Boolean): String = when {
        saving -> "Saving"
        over -> "Saved"
        next == null -> "Save and finish"
        else -> "Save, next ${inSentence(next)}"
    }

    /** A name as it reads in the middle of a sentence: "goblet squat", but "Copenhagen plank" keeps its capital. */
    fun inSentence(name: String): String = if (name.startsWith("Copenhagen")) name else name.replaceFirstChar(Char::lowercase)

    /** "Log 1 set" or "Log 3 sets". */
    fun logSets(sets: Int): String = if (sets == 1) "Log 1 set" else "Log $sets sets"
}
