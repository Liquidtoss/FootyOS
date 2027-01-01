package app.footyos.training

import app.footyos.data.local.WorkoutEntryEntity
import app.footyos.domain.Amount
import app.footyos.domain.Exercise
import app.footyos.domain.ExerciseCatalog
import app.footyos.domain.FinishSummary
import app.footyos.domain.WeekPlan
import app.footyos.domain.drillPlan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek

class SessionTextTest {
    private fun exercise(id: String): Exercise = checkNotNull(ExerciseCatalog.byId(id))
    private val swing = exercise("swing")

    private fun logged(load: Double?, sets: Int, reps: Int?, date: String = "2026-12-23", id: Long = 1) =
        WorkoutEntryEntity(id = id, date = date, exerciseId = "swing", loadLb = load, sets = sets, reps = reps, rpe = null)

    @Test fun theStepStartsFromTheLastValuesUsed() {
        // The newest first, as the history hands them over.
        val previous = listOf(logged(null, 4, 10, date = "2026-12-23", id = 2), logged(44.5, 4, 8, date = "2026-12-16"))
        assertEquals(44.5, LogRules.startLoad(previous), 0.0)
        assertEquals(10, LogRules.startReps(swing, swing.drillPlan(), previous))
    }

    @Test fun aFirstTimeStartsWithoutALoadAtTheFewestPlannedReps() {
        assertEquals(0.0, LogRules.startLoad(emptyList()), 0.0)
        assertEquals(8, LogRules.startReps(swing, swing.drillPlan(), emptyList()))
        val press = exercise("floor_press")
        assertEquals(8, LogRules.startReps(press, press.drillPlan(), emptyList()))
    }

    @Test fun aTimedExerciseHasNoReps() {
        val carry = exercise("suitcase_carry")
        assertNull(LogRules.startReps(carry, carry.drillPlan(), emptyList()))
        assertNull(LogDraft(40.0, 3, null).entry(carry, "2026-12-30").reps)
    }

    @Test fun aTypedLoadKeepsItsHalfPoundAndStaysInRange() {
        assertEquals(53.0, LogRules.typedLoad(53.0), 0.0)
        assertEquals(44.5, LogRules.typedLoad(44.5), 0.0)
        assertEquals(44.3, LogRules.typedLoad(44.25), 0.0)
        assertEquals(2000.0, LogRules.typedLoad(2500.0), 0.0)
        assertEquals(0.0, LogRules.typedLoad(-3.0), 0.0)
        // Typed in once, the load is stored as it was typed, and stepped on from there.
        assertEquals(53.0, LogDraft(LogRules.typedLoad(53.0), 4, 8).entry(swing, "2026-12-30").loadLb!!, 0.0)
        assertEquals(45.5, LogRules.stepLoad(LogRules.typedLoad(44.5), +1), 0.0)
    }

    @Test fun theLoadStepsByAPoundAndStaysInRange() {
        assertEquals(54.0, LogRules.stepLoad(53.0, +1), 0.0)
        assertEquals(43.5, LogRules.stepLoad(44.5, -1), 0.0)
        assertEquals(0.0, LogRules.stepLoad(0.5, -1), 0.0)
        assertEquals(0.0, LogRules.stepLoad(0.0, -1), 0.0)
        assertEquals(2000.0, LogRules.stepLoad(2000.0, +1), 0.0)
    }

    @Test fun theDraftBecomesTheRowToStore() {
        val entry = LogDraft(55.0, 4, 8).entry(swing, "2026-12-30")
        assertEquals(WorkoutEntryEntity(date = "2026-12-30", exerciseId = "swing", loadLb = 55.0, sets = 4, reps = 8, rpe = null), entry)
        // No load is stored as none, and the sets the timer counted replace the draft's.
        val cut = LogDraft(0.0, 4, 8).entry(swing, "2026-12-30", sets = 2)
        assertNull(cut.loadLb)
        assertEquals(2, cut.sets)
    }

    @Test fun theEffortIsStoredOnlyOnceItIsRated() {
        val draft = LogDraft(55.0, 4, 8)
        assertNull(draft.effort)
        assertNull(draft.entry(swing, "2026-12-30").rpe)
        draft.effort = 7
        assertEquals(7, draft.entry(swing, "2026-12-30").rpe)
        // The timer's count of the sets leaves the effort as it was rated.
        assertEquals(7, draft.entry(swing, "2026-12-30", sets = 2).rpe)
        assertEquals(10, LogDraft(55.0, 4, 8, effort = 14).entry(swing, "2026-12-30").rpe)
    }

    @Test fun theLineSaysWhetherThisBeatsLastTime() {
        val previous = listOf(logged(53.0, 4, 8))
        assertEquals("First time. This sets your baseline.", LogRules.beats(logged(53.0, 4, 8), emptyList()))
        assertEquals("Last time: 53 lb, 4 sets of 8.", LogRules.beats(logged(53.0, 4, 8), previous))
        assertEquals("New best. Weight PB, +2 lb.", LogRules.beats(logged(55.0, 4, 8), previous))
        assertEquals("New best. Rep PB, +2 reps/set at the same load. Sets PB, 5 sets.", LogRules.beats(logged(53.0, 5, 10), previous))
    }

    @Test fun lastTimeLeavesOutWhatWasNotLogged() {
        assertEquals("53 lb, 4 sets of 8", LogRules.lastTime(logged(53.0, 4, 8)))
        assertEquals("44.5 lb, 3 sets", LogRules.lastTime(logged(44.5, 3, null)))
        assertEquals("1 set of 12", LogRules.lastTime(logged(null, 1, 12)))
        assertEquals("2 sets", LogRules.lastTime(logged(0.0, 2, null)))
    }

    @Test fun aSaveSaysWhatItBeat() {
        val previous = listOf(logged(53.0, 4, 8))
        assertEquals("Kettlebell swing saved.", LogRules.saved("Kettlebell swing", logged(53.0, 4, 8), previous))
        assertEquals("Kettlebell swing saved. Weight PB, +2 lb.", LogRules.saved("Kettlebell swing", logged(55.0, 4, 8), previous))
        assertEquals("Kettlebell swing saved. First session, baseline set.", LogRules.saved("Kettlebell swing", logged(53.0, 4, 8), emptyList()))
    }

    @Test fun theMainButtonNamesTheNextExercise() {
        assertEquals("Save, next goblet squat", LogRules.saveText("Goblet squat", saving = false, over = false))
        assertEquals("Save, next single-leg kettlebell RDL", LogRules.saveText("Single-leg kettlebell RDL", saving = false, over = false))
        assertEquals("Save, next Copenhagen plank", LogRules.saveText("Copenhagen plank", saving = false, over = false))
        assertEquals("Save and finish", LogRules.saveText(null, saving = false, over = false))
        assertEquals("Saving", LogRules.saveText("Goblet squat", saving = true, over = false))
        assertEquals("Saved", LogRules.saveText(null, saving = false, over = true))
    }

    @Test fun leavingOffersTheFinishedSets() {
        assertEquals("Log 1 set", LogRules.logSets(1))
        assertEquals("Log 3 sets", LogRules.logSets(3))
    }

    @Test fun theFinishPageNamesTheSessionAndTheNextOne() {
        assertEquals("Wednesday, strength and power", FinishText.session(WeekPlan.on(DayOfWeek.WEDNESDAY)))
        assertEquals("Next: winger session, Thursday 8 pm.", FinishText.next(WeekPlan.nextSession(DayOfWeek.WEDNESDAY)))
        assertEquals("Next: 11v11 match, Tuesday 8–10 pm.", FinishText.next(WeekPlan.nextSession(DayOfWeek.MONDAY)))
        // A session for any time of its day is named without a time.
        assertEquals("Next: upper body, Monday.", FinishText.next(WeekPlan.on(DayOfWeek.MONDAY)))
        // A session later on the day of finishing is called today's, and any other keeps its day's name.
        assertEquals("Next: winger session, today 8 pm.", FinishText.next(WeekPlan.on(DayOfWeek.THURSDAY), today = DayOfWeek.THURSDAY))
        assertEquals("Next: 11v11 match, Saturday 7–9 am.", FinishText.next(WeekPlan.on(DayOfWeek.SATURDAY), today = DayOfWeek.THURSDAY))
    }

    @Test fun theFinishPageShowsEveryBestThenTheSetsAndTheTime() {
        fun summary(vararg bests: String) = FinishSummary(done = 8, total = 8, sets = 25, minutes = 48, bests = bests.toList())
        assertEquals(listOf("Sets finished" to "25 of 25", "Time" to "48 min"), FinishText.results(summary(), 25))
        assertEquals(
            listOf("Kettlebell swing" to "Weight PB, +2 lb", "Sets finished" to "25 of 25", "Time" to "48 min"),
            FinishText.results(summary("Kettlebell swing: Weight PB • +2 lb"), 25),
        )
        // Three bests are three rows, and the sets and the time still follow them.
        assertEquals(
            listOf(
                "Kettlebell swing" to "Weight PB, +2 lb", "Goblet squat" to "Sets PB, 4 sets", "Split squat" to "Weight PB, +5 lb",
                "Sets finished" to "25 of 25", "Time" to "48 min",
            ),
            FinishText.results(summary("Kettlebell swing: Weight PB • +2 lb", "Goblet squat: Sets PB • 4 sets", "Split squat: Weight PB • +5 lb"), 25),
        )
        // An exercise logged twice can bring more sets than the plan has.
        assertEquals("28", FinishText.results(summary().copy(sets = 28), 25).first().second)
        assertEquals("6 of 8 exercises done", FinishText.exercises(summary().copy(done = 6)))
    }

    @Test fun theFoodPanelSaysWhatIsLeftToday() {
        assertEquals("55 g protein and 1,040 kcal left today", FinishText.food(Amount(1160, 2200), Amount(115, 170)))
        assertEquals("10 g protein over, 200 kcal left today", FinishText.food(Amount(2000, 2200), Amount(180, 170)))
        assertEquals("5 g protein left, 120 kcal over today", FinishText.food(Amount(2320, 2200), Amount(165, 170)))
        assertEquals("See what is left to eat today", FinishText.food(null, null))
    }

    @Test fun theNumberLandsWithASmallOvershoot() {
        assertEquals(0.6f, FinishText.landScale(0f), 0.0001f)
        assertEquals(1f, FinishText.landScale(1f), 0.0001f)
        val peak = (0..100).maxOf { FinishText.landScale(it / 100f) }
        assertTrue("peak $peak", peak > 1f && peak <= 1.1f)
        // Past either end it stays where it is.
        assertEquals(0.6f, FinishText.landScale(-1f), 0.0001f)
        assertEquals(1f, FinishText.landScale(2f), 0.0001f)
    }
}
