package app.footyos.ui

import android.graphics.Bitmap
import android.graphics.Rect
import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import app.footyos.data.local.WorkoutEntryEntity
import app.footyos.domain.ExerciseCatalog
import app.footyos.domain.SessionKind
import app.footyos.domain.drillPlan
import app.footyos.training.TrainingScreen
import app.footyos.training.TrainingSession
import app.footyos.ui.components.Demo
import app.footyos.ui.theme.FootyOsTheme
import app.footyos.ui.theme.LocalFootyColors
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/**
 * A gym session from its first set to its last save. The first two tests run the whole page
 * on a database of their own. The others show the session alone and keep its sets in a list,
 * so that a save can be counted and made to fail.
 */
class TrainingFlowTest {
    @get:Rule(order = 0) val storage = OwnStorage()
    @get:Rule(order = 1) val compose = createComposeRule()

    private val today = LocalDate.now().toString()
    private val power = ExerciseCatalog.wednesday.mapNotNull(ExerciseCatalog::byId)
    private val firstTwo = ExerciseCatalog.monday.take(2).mapNotNull(ExerciseCatalog::byId)
    private val nextSave = "Save, next 1-arm kettlebell row"

    private val history = mutableStateListOf<WorkoutEntryEntity>()
    private val covered = mutableStateOf(false)
    @Volatile private var failSave = false
    @Volatile private var saveCalls = 0
    @Volatile private var finished = 0

    @Before fun quietCoach() {
        appContext.getSharedPreferences("training", 0).edit().clear().putBoolean("audio", false).commit()
    }

    // ---- The whole page ----

    @Test fun fourSetsThenLogThenFinish() {
        // Everything but the swing is logged today, and the swing has an older load to beat.
        runBlocking {
            storage.training.saveWorkout(WorkoutEntryEntity(date = LocalDate.now().minusDays(7).toString(), exerciseId = "swing", loadLb = 35.0, sets = 4, reps = 8, rpe = null))
            power.filter { it.id != "swing" }.forEach {
                storage.training.saveWorkout(WorkoutEntryEntity(date = today, exerciseId = it.id, loadLb = null, sets = it.drillPlan().sets, reps = null, rpe = null))
            }
        }
        showPowerSession()
        compose.onNodeWithText("Wednesday, 7 of 8 done").assertExists()
        compose.tap("Start guided")
        // The setup countdown of the first open exercise starts by itself.
        compose.awaitText("Start set 1")
        compose.onNodeWithText("Kettlebell swing").assertExists()
        for (set in 1..4) {
            compose.onNode(described("${set - 1} of 4 sets done")).assertExists()
            compose.tapUntil("Start set $set") { compose.shows(hasText("Set done")) }
            compose.onNodeWithText("reps, set $set of 4").assertExists()
            compose.tapUntil("Set done") { !compose.shows(hasText("Set done")) }
            if (set < 4) {
                compose.onNodeWithText("seconds of rest").assertExists()
                compose.onNode(described("More load")).assertDoesNotExist()
            }
        }

        // The fourth "Set done" leads to the load and reps step. The player counted the sets itself.
        compose.onNode(described("4 of 4 sets done")).assertExists()
        compose.onNode(described("More sets")).assertDoesNotExist()
        compose.onNodeWithText("35 lb").assertExists()
        compose.onNodeWithText("Last time: 35 lb, 4 sets of 8.").assertExists()
        repeat(2) { compose.onNode(described("More load")).reach().performClick() }
        compose.onNodeWithText("37 lb").assertExists()
        compose.onNodeWithText("New best. Weight PB, +2 lb.").assertExists()

        // Saving the last open exercise ends the session on its summary.
        compose.tapUntil("Save and finish") { compose.shows(hasText("Back to Today")) }
        compose.onNodeWithText("8 of 8").assertIsDisplayed()
        compose.onNodeWithText("Session done, with one new best.").assertIsDisplayed()
        compose.onNode(hasText("Kettlebell swing") and hasText("Weight PB, +2 lb")).assertExists()
        val swing = stored().single { it.date == today && it.exerciseId == "swing" }
        assertEquals(4, swing.sets)
        assertEquals(37.0, swing.loadLb)
        assertEquals(8, swing.reps)
        assertNull("an effort that was never rated is stored empty", swing.rpe)
    }

    @Test fun leavingHalfwayOffersToLogFinishedSets() {
        showPowerSession()
        compose.onNodeWithText("Wednesday, 0 of 8 done").assertExists()
        compose.tap("Start guided")
        compose.awaitText("Start set 1")

        // Before a set is finished there is nothing to log, and staying is one tap.
        compose.onNode(described("Close the exercise")).performClick()
        compose.awaitText("Leave this exercise?")
        compose.onNodeWithText("No set of it is finished yet, so there is nothing to log. The exercises you already logged stay saved.").assertExists()
        compose.onAllNodes(hasText("Log ", substring = true)).assertCountEquals(0)
        compose.onNodeWithText("Keep going").performClick()
        compose.onNodeWithText("Leave this exercise?").assertDoesNotExist()

        // Two of the four sets, then leave.
        for (set in 1..2) {
            compose.tapUntil("Start set $set") { compose.shows(hasText("Set done")) }
            compose.tapUntil("Set done") { !compose.shows(hasText("Set done")) }
        }
        compose.onNode(described("2 of 4 sets done")).assertExists()
        compose.onNode(described("Close the exercise")).performClick()
        compose.awaitText("You finished 2 of 4 sets. The exercises you already logged stay saved.")
        compose.onNodeWithText("Leave without saving").assertExists()
        compose.onNodeWithText("Log 2 sets").performClick()

        // The load and reps step of those two sets. Saving it leads on, and the next exercise waits to be started.
        compose.awaitNode(described("More load"))
        assertTrue("nothing is stored before the save", stored().isEmpty())
        compose.tapUntil("Save, next goblet squat") { compose.shows(hasText("Exercise 2 of 8")) }
        compose.onNodeWithText("Goblet squat").assertExists()
        compose.onNode(button("Start")).assertExists()
        compose.onNodeWithText("Kettlebell swing saved. First session, baseline set.").assertExists()
        val swing = stored().single()
        assertEquals("swing", swing.exerciseId)
        assertEquals(today, swing.date)
        assertEquals(2, swing.sets)

        // An exercise that hasn't started is left without a question, and what was logged stays.
        compose.onNode(described("Close the exercise")).performClick()
        compose.awaitText("Wednesday, 1 of 8 done")
        compose.onNodeWithText("Leave this exercise?").assertDoesNotExist()
        assertEquals(listOf(swing), stored())
    }

    // ---- The session alone ----

    @Test fun theCountdownWaitsBehindTheListOfExercises() {
        showSession(guided = true)
        compose.tapUntil("Start") { compose.shows(hasText("Start set 1")) }
        // The countdown runs on the test's clock, so three of its ten seconds pass here at once.
        compose.mainClock.advanceTimeBy(3_000)
        val running = secondsToGetSet()
        assertTrue("the setup countdown should have moved on from 10, and stands at $running", running != null && running in 1..9)

        compose.onNode(described("All exercises")).performClick()
        compose.awaitText("2. 1-arm kettlebell row")
        val held = secondsToGetSet()
        compose.mainClock.advanceTimeBy(5_000)
        assertEquals("nothing counts down behind the list", held, secondsToGetSet())

        compose.onNodeWithText("Close").performClick()
        compose.waitUntil("the countdown to go on", WAIT_MS) {
            val now = secondsToGetSet()
            now == null || now < held!!
        }
    }

    @Test fun theClipPlaysBeforeTheStartAndHoldsStillWhileCovered() {
        showSession(guided = true)
        val clip = described("Demonstration: ${Demo.of(firstTwo.first()).name}")
        compose.awaitNode(clip)
        compose.onNode(button("Start")).assertExists()
        fun picture(): Bitmap {
            val node = compose.onNode(clip).fetchSemanticsNode()
            val at = node.positionOnScreen
            // The middle of the clip only, so the buttons lying on its edges never count as movement.
            return Screen.picture(inner(Rect(at.x.toInt(), at.y.toInt(), at.x.toInt() + node.size.width, at.y.toInt() + node.size.height)))
        }
        // Video runs on the real clock, not on Compose's test clock, so these look at the screen until it shows.
        fun awaitMoving(why: String) {
            val first = picture()
            compose.waitUntil(why, WAIT_MS) { difference(first, picture()) > CLIP_MOVED }
        }
        awaitMoving("the clip to play before the exercise is started")

        compose.runOnIdle { covered.value = true }
        // Two looks right after each other can match while the clip still plays, so the looks are half a second apart.
        compose.waitUntil("the clip to stop", WAIT_MS) {
            val before = picture()
            SystemClock.sleep(500)
            difference(before, picture()) < CLIP_MOVED
        }
        val held = picture()
        val until = SystemClock.uptimeMillis() + 1_500
        while (SystemClock.uptimeMillis() < until) {
            assertTrue("a covered clip must hold its pose", difference(held, picture()) < CLIP_MOVED)
        }

        compose.runOnIdle { covered.value = false }
        awaitMoving("the clip to play again once nothing covers it")
    }

    @Test fun savingAwardsRecordAndAdvancesOnlyOnce() {
        showSession(guided = false)
        compose.onNodeWithText("Last time: 20 lb, 3 sets of 8.").assertExists()
        compose.onNode(described("More reps a side")).reach().performClick()
        compose.onNodeWithText("New best. Rep PB, +1 reps/set at the same load.").assertExists()

        // Two taps with nothing in between, the way a double tap arrives before the screen has changed. Only the first may count.
        compose.waitUntil("the save to count", WAIT_MS) {
            if (saveCalls == 0) {
                val tap = checkNotNull(compose.onNode(button(nextSave)).fetchSemanticsNode().config[SemanticsActions.OnClick].action)
                compose.runOnUiThread { tap(); tap() }
            }
            saveCalls > 0
        }
        compose.awaitText("Exercise 2 of 2")
        compose.runOnIdle {
            assertEquals(1, saveCalls)
            assertEquals(2, history.size)
            assertEquals(9, history.last().reps)
        }
        compose.onNodeWithText("Kettlebell floor press saved. Rep PB, +1 reps/set at the same load.").assertExists()
        compose.onNode(button("Save and finish")).assertExists()

        // Back at the first exercise, the new numbers are the ones to beat.
        compose.tap("All exercises")
        compose.tap("1. Kettlebell floor press")
        compose.awaitText("Exercise 1 of 2")
        compose.onNodeWithText("Last time: 20 lb, 3 sets of 9.").assertExists()
        compose.tap("How to do it")
        compose.tap("Personal bests and history")
        compose.onNode(hasText("Heaviest") and hasText("20 lb")).assertIsDisplayed()
        compose.onNode(hasText("Most reps") and hasText("9 a set")).assertIsDisplayed()
    }

    @Test fun failedSaveKeepsEntryAndNeverAdvances() {
        failSave = true
        showSession(guided = false)
        repeat(2) { compose.onNode(described("More reps a side")).reach().performClick() }
        val failure = "Couldn't save. Your numbers are still here. Try again."
        compose.tapUntil(nextSave) { compose.shows(hasText(failure)) }
        compose.runOnIdle {
            assertTrue(saveCalls >= 1)
            assertEquals(1, history.size)
        }
        compose.onNodeWithText("Exercise 1 of 2").assertExists()
        compose.onNodeWithText("10").assertExists()

        // The same numbers go through once the storage works again.
        failSave = false
        compose.tapUntil(nextSave) { compose.shows(hasText("Exercise 2 of 2")) }
        compose.runOnIdle { assertEquals(10, history.last().reps) }
    }

    @Test fun guidedSaveStartsNextSetupAndFinalSaveFinishesSession() {
        showSession(guided = true)
        compose.tapUntil("Start") { compose.shows(hasText("Start set 1")) }
        // Three sets of two sides each.
        repeat(6) { round -> oneSide(set = round / 2 + 1) }
        compose.onNodeWithText("Last time: 20 lb, 3 sets of 8.").assertExists()
        compose.tapUntil(nextSave) { compose.shows(hasText("Exercise 2 of 2")) }
        compose.runOnIdle {
            assertEquals(1, saveCalls)
            assertEquals(3, history.last().sets)
        }
        // The next exercise is counting down to its first set already.
        compose.onNode(hasText(" to get set", substring = true)).assertExists()
        compose.onNode(button("Start")).assertDoesNotExist()

        // One whole set of it, logged early, is the last save of the session.
        repeat(2) { oneSide(set = 1) }
        compose.onNode(described("Close the exercise")).performClick()
        compose.tap("Log 1 set")
        compose.tapUntil("Save and finish") { finished > 0 }
        compose.onNode(button("Saved")).assertIsNotEnabled()
        compose.runOnIdle {
            assertEquals(1, finished)
            assertEquals(2, saveCalls)
            assertEquals("row", history.last().exerciseId)
            assertEquals(1, history.last().sets)
        }
    }

    @Test fun jumpingToAnotherExerciseMidwayAsksFirstAndDoesNotLog() {
        showSession(guided = true)
        compose.tapUntil("Start") { compose.shows(hasText("Start set 1")) }
        compose.onNode(described("All exercises")).performClick()
        compose.tap("2. 1-arm kettlebell row")
        compose.awaitText("Leave this exercise?")
        compose.onNodeWithText("Keep going").performClick()
        compose.onNodeWithText("Exercise 1 of 2").assertExists()

        compose.onNode(described("All exercises")).performClick()
        compose.tap("2. 1-arm kettlebell row")
        compose.tap("Leave without saving")
        compose.awaitText("Exercise 2 of 2")
        // It waits to be started, like any exercise opened by hand.
        compose.onNode(button("Start")).assertExists()
        compose.runOnIdle { assertEquals(0, saveCalls) }
    }

    /** One side of a set in the guided player: starts it, whether from the setup or from a rest, and finishes it. */
    private fun oneSide(set: Int) {
        compose.tapUntil("Start set $set") { compose.shows(hasText("Set done")) }
        compose.tapUntil("Set done") { !compose.shows(hasText("Set done")) }
    }

    /** The number the setup countdown shows, or null once the set has started. It is read out with its words, as "7 seconds to get set". */
    private fun secondsToGetSet(): Int? =
        compose.onAllNodes(hasText(" to get set", substring = true)).fetchSemanticsNodes().firstOrNull()?.config?.get(SemanticsProperties.Text)?.first()?.text?.toIntOrNull()

    private fun stored(): List<WorkoutEntryEntity> = runBlocking { storage.training.workouts.first() }

    private fun showPowerSession() {
        val repository = storage.training
        compose.setContent {
            FootyOsTheme {
                Box(Modifier.fillMaxSize().background(LocalFootyColors.current.ground)) {
                    TrainingScreen(kind = SessionKind.Power, repository = repository, onSessionActive = {})
                }
            }
        }
        compose.awaitNode(button("Start guided") and isEnabled())
    }

    /** The first two exercises of Monday, the first of them logged once long ago. */
    private fun showSession(guided: Boolean) {
        history.add(WorkoutEntryEntity(1, "2026-01-01", "floor_press", 20.0, 3, 8, 8))
        compose.setContent {
            FootyOsTheme {
                val session = @Composable {
                    TrainingSession(
                        exercises = firstTwo,
                        completed = history.filter { it.date == today }.map { it.exerciseId }.toSet(),
                        // A list of its own each time the sets change, as the storage hands them out.
                        history = history.toList(),
                        onSave = {
                            saveCalls++
                            if (failSave) error("Test storage failure")
                            history.add(it.copy(id = history.size + 1L))
                        },
                        onSessionActive = {},
                        guidedOnly = guided,
                        covered = covered.value,
                        onFinished = { finished++ },
                    )
                }
                Box(Modifier.fillMaxSize().background(LocalFootyColors.current.ground)) {
                    // The player fills the room it gets. Plain logging is a column for a page that scrolls.
                    if (guided) session() else Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) { session() }
                }
            }
        }
        compose.awaitNode(button(if (guided) "Start" else nextSave))
    }
}
