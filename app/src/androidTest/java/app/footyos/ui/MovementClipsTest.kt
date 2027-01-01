package app.footyos.ui

import android.graphics.Bitmap
import android.os.SystemClock
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry
import app.footyos.domain.ExerciseCatalog
import app.footyos.ui.components.Demo
import app.footyos.ui.components.DemoPlayer
import app.footyos.ui.theme.FootyOsTheme
import java.io.File
import kotlin.math.abs
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test

/** Plays every bundled clip, checks that the picture moves, and photographs it for review. */
class MovementClipsTest {
    @get:Rule val compose = createComposeRule()
    private val shown = mutableStateOf(Demo.of(ExerciseCatalog.exercises.first()))

    @Test fun everyClipPlaysOffline() {
        show()
        for (demo in ExerciseCatalog.exercises.map(Demo::of) + Demo.moves) {
            open(demo)
            compose.onNodeWithText("Retry demo").assertDoesNotExist()
            assertTrue("${demo.name} should move", moves(demo))
        }
    }

    @Test fun aClipKeepsGoingPastItsEnd() {
        show()
        val demo = Demo.of(ExerciseCatalog.byId("calf_raise")!!)
        open(demo)
        SystemClock.sleep(8_000) // The clip lasts 6.3 seconds.
        assertTrue(moves(demo))
    }

    @Test fun pausingStopsThePictureAndSlowMotionKeepsItGoing() {
        show()
        val demo = Demo.of(ExerciseCatalog.byId("swing")!!)
        open(demo)
        compose.onNodeWithText("Pause demo").performClick()
        compose.waitForIdle()
        SystemClock.sleep(500)
        assertTrue("a paused demo must stand still", standsStill(demo))
        compose.onNodeWithText("1×").performClick()
        compose.onNodeWithText("Play demo").performClick()
        compose.onNodeWithText("0.5×").assertIsDisplayed()
        assertTrue(moves(demo))
    }

    @Test fun everyAngleOfTheCutInsidePlaysAndKeepsTheWing() {
        val cutInside = cutInside()
        show()
        open(cutInside)
        compose.onNodeWithText("Right wing").performClick()
        for (angle in listOf("Front 2", "Front 3", "Behind", "Front")) {
            compose.onNodeWithText(angle).performClick()
            compose.onNodeWithText(angle).assertIsSelected()
            settle("cut_inside_$angle")
            compose.onNodeWithText("Retry demo").assertDoesNotExist()
            compose.onNodeWithText("Right wing").assertIsSelected()
            assertTrue("$angle should move", moves(cutInside))
        }
    }

    @Test fun wingsMirrorThePicture() {
        val cutInside = cutInside()
        show()
        open(cutInside)
        compose.onNodeWithText("Pause demo").performClick()
        compose.waitForIdle()
        SystemClock.sleep(500)
        val left = picture(cutInside)
        compose.onNodeWithText("Right wing").performClick()
        compose.waitForIdle()
        SystemClock.sleep(500)
        val right = picture(cutInside)
        val flipped = Bitmap.createBitmap(right, 0, 0, right.width, right.height, android.graphics.Matrix().apply { setScale(-1f, 1f) }, false)
        assertTrue("the wings must differ", difference(left, right) > 200)
        assertTrue("the right wing must be the left one mirrored", difference(left, flipped) < difference(left, right) / 4)
    }

    private fun cutInside(): Demo {
        assumeTrue("built without the private clips", Demo.cutInside != null)
        return checkNotNull(Demo.cutInside)
    }

    private fun show() = compose.setContent { FootyOsTheme { DemoPlayer(shown.value) } }

    private fun open(demo: Demo) {
        compose.runOnIdle { shown.value = demo }
        compose.onNodeWithContentDescription("Demonstration: ${demo.name}").assertIsDisplayed()
        settle(demo.name)
    }

    /** Waits for the first picture, then photographs the screen. */
    private fun settle(name: String) {
        compose.waitUntil(15_000) { compose.onAllNodesWithText("Loading demo…").fetchSemanticsNodes().isEmpty() }
        SystemClock.sleep(1_000)
        val folder = File(InstrumentationRegistry.getInstrumentation().targetContext.getExternalFilesDir(null), "viewer-review").apply { mkdirs() }
        File(folder, "${name.lowercase().replace(Regex("[^a-z0-9]+"), "_")}.png").outputStream().use { screen().compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    /** Looks several times, because every movement has moments of stillness. */
    private fun moves(demo: Demo): Boolean {
        val first = picture(demo)
        return (1..LOOKS).any { SystemClock.sleep(500); difference(first, picture(demo)) > 200 }
    }

    /**
     * True when the picture stays the same for as many looks as [moves] takes. A picture that was
     * on its way to the screen when the clip was paused may still arrive first, and a busy emulator
     * brings it later than any fixed wait allows for. So a change at one of the first [LATE_LOOKS]
     * looks only starts the count again, from the new picture. A change after those is a clip that
     * plays on.
     */
    private fun standsStill(demo: Demo): Boolean {
        var first = picture(demo)
        var same = 0
        var looks = 0
        while (same < LOOKS) {
            SystemClock.sleep(500)
            val now = picture(demo)
            when {
                difference(first, now) <= 200 -> same++
                looks < LATE_LOOKS -> { first = now; same = 0 }
                else -> return false
            }
            looks++
        }
        return true
    }

    private fun screen(): Bitmap {
        val shot = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()
        return shot.copy(Bitmap.Config.ARGB_8888, false).also { shot.recycle() }
    }

    /** The middle of the clip only, so that buttons and the clock never count as movement. */
    private fun picture(demo: Demo): Bitmap {
        val node = compose.onNodeWithContentDescription("Demonstration: ${demo.name}").fetchSemanticsNode()
        val at = node.positionOnScreen
        val inset = node.size.width / 20
        return Bitmap.createBitmap(screen(), at.x.toInt() + inset, at.y.toInt() + inset, node.size.width - 2 * inset, node.size.height - 2 * inset)
    }

    private fun difference(a: Bitmap, b: Bitmap): Int {
        fun pixels(bitmap: Bitmap) = IntArray(bitmap.width * bitmap.height).also { bitmap.getPixels(it, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height) }
        val before = pixels(a)
        val after = pixels(b)
        return before.indices.count { i -> listOf(16, 8, 0).sumOf { abs(((before[i] shr it) and 255) - ((after[i] shr it) and 255)) } > 45 }
    }

    private companion object {
        /** How often a picture is compared, half a second apart, before it counts as moving or as still. */
        const val LOOKS = 6

        /** The looks at which the last picture of a clip that was just paused may still turn up. */
        const val LATE_LOOKS = 2
    }
}
