package app.footyos.ui

import android.graphics.Bitmap
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import app.footyos.data.local.WorkoutEntryEntity
import app.footyos.domain.ExerciseCatalog
import app.footyos.domain.SessionKind
import app.footyos.domain.drillPlan
import app.footyos.training.TrainingScreen
import app.footyos.ui.theme.FootyOsTheme
import app.footyos.ui.theme.LocalFootyColors
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** The page a finished session ends on, with the phone's animations switched off. */
class FinishScreenTest {
    @get:Rule(order = 0) val storage = OwnStorage()
    @get:Rule(order = 1) val compose = createComposeRule()

    private var scaleBefore = "null"

    @Before fun animationsOff() {
        scaleBefore = shell("settings get global animator_duration_scale").trim()
        shell("settings put global animator_duration_scale 0")
        waitFor("the phone's animations to be off") { scale() == 0f }
        appContext.getSharedPreferences("training", 0).edit().clear().putBoolean("audio", false).commit()
    }

    @After fun animationsAsBefore() {
        if (scaleBefore.toFloatOrNull() == null) shell("settings delete global animator_duration_scale")
        else shell("settings put global animator_duration_scale $scaleBefore")
    }

    private fun scale() = Settings.Global.getFloat(appContext.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)

    @Test fun finalStateOnFirstFrameWithAnimationsOff() {
        // One exercise is left open, with an older load to beat, so the page has a best to show.
        val today = LocalDate.now().toString()
        runBlocking {
            storage.training.saveWorkout(WorkoutEntryEntity(date = LocalDate.now().minusDays(7).toString(), exerciseId = "swing", loadLb = 35.0, sets = 4, reps = 8, rpe = null))
            ExerciseCatalog.wednesday.mapNotNull(ExerciseCatalog::byId).filter { it.id != "swing" }.forEach {
                storage.training.saveWorkout(WorkoutEntryEntity(date = today, exerciseId = it.id, loadLb = null, sets = it.drillPlan().sets, reps = null, rpe = null))
            }
        }
        val repository = storage.training
        // The theme reads the phone's setting when it is first drawn, which is here.
        compose.setContent {
            FootyOsTheme {
                Box(Modifier.fillMaxSize().background(LocalFootyColors.current.ground)) {
                    TrainingScreen(kind = SessionKind.Power, repository = repository, onSessionActive = {})
                }
            }
        }
        compose.awaitNode(button("Just log") and isEnabled())
        compose.tap("Just log")
        compose.awaitNode(button("Save and finish") and isEnabled())
        repeat(2) { compose.onNode(described("More load")).reach().performClick() }
        compose.onNodeWithText("New best. Weight PB, +2 lb.").assertExists()

        // From here the test moves the clock itself, one frame at a time, to catch the page on the frame it first shows.
        compose.mainClock.autoAdvance = false
        val save = button("Save and finish") and isEnabled()
        waitFor("the finish page") {
            // The button passes over a tap that comes too soon after its page opened, so it is tapped until one counts.
            if (compose.shows(save)) compose.onNode(save).performClick()
            compose.mainClock.advanceTimeByFrame()
            compose.shows(hasText("Back to Today"))
        }
        val first = picture()
        compose.onNodeWithText("8 of 8").assertIsDisplayed()
        compose.onNodeWithText("Session done, with one new best.").assertIsDisplayed()
        compose.onNode(hasText("Kettlebell swing") and hasText("Weight PB, +2 lb")).assertExists()
        compose.onNodeWithText("Back to Today").assertIsDisplayed()

        // Longer than any of the page's movements would take. Nothing may have been on its way.
        compose.mainClock.advanceTimeBy(1_000)
        val settled = picture()
        assertEquals("the page must stand finished on its first frame", 0, difference(first, settled))
    }

    private fun picture(): Bitmap = compose.onRoot().captureToImage().asAndroidBitmap().copy(Bitmap.Config.ARGB_8888, false)
}
