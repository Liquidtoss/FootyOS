package app.footyos.ui

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.test.platform.app.InstrumentationRegistry
import app.footyos.MainActivity
import org.junit.Rule
import org.junit.Test
import java.io.File
import android.graphics.Bitmap

class NavigationSmokeTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun mainScreensAndFormRemainReachable() {
        awaitText("Your daily edge")
        compose.onNodeWithText("Your daily edge").assertIsDisplayed()
        capture("today")
        tap("Food")
        awaitText("Fuel your game")
        compose.onNodeWithText("Fuel your game").assertIsDisplayed()
        capture("nutrition")
        tap("Train")
        // Which session Train opens on depends on the day, so pick one.
        awaitText("Upper")
        tap("Upper")
        awaitText("Session list")
        capture("training")
        compose.onNodeWithContentDescription("View form").performScrollTo().performClick()
        compose.onNodeWithText("Form cues").assertIsDisplayed()
        capture("form")
        compose.onNodeWithText("Close").performClick()
        compose.onNodeWithText("Guided").performScrollTo().performClick()
        compose.onNodeWithText("Start guided exercise").performScrollTo().performClick()
        compose.onNodeWithText("Pause", substring = false).performScrollTo().performClick()
        compose.onNodeWithText("Paused").assertIsDisplayed()
        capture("guided-paused")
        compose.onNodeWithText("End exercise").performScrollTo().performClick()
        compose.onNodeWithText("Simple").performScrollTo().performClick()
        compose.onNodeWithText("Log sets").performScrollTo().performClick()
        compose.onNodeWithText("Cancel").performClick()
        tap("Ball")
        awaitText("Own your wing")
        compose.onNodeWithText("Own your wing").assertIsDisplayed()
        capture("soccer")
        tap("Progress")
        awaitText("Every session counts")
        compose.onNodeWithText("Every session counts").assertIsDisplayed()
        capture("progress")
        tap("Today")
        awaitText("Your daily edge")
        compose.onNodeWithContentDescription("Schedule").performClick()
        compose.onNodeWithText("Make room for better").assertIsDisplayed()
        capture("schedule")
        compose.onNodeWithContentDescription("Back").performClick()
        awaitText("Your daily edge")
    }

    /** Taps an entry of the bottom bar or of the Train switch by its word. */
    private fun tap(word: String) = compose.onNodeWithText(word, useUnmergedTree = true).performClick()

    /** Screens draw once their data has loaded, which Compose's idle check does not wait for. */
    private fun awaitText(text: String) =
        compose.waitUntil(5_000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }

    private fun capture(name: String) {
        compose.waitForIdle()
        // Compose idleness does not include Android's dialog-window enter animation.
        android.os.SystemClock.sleep(350)
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val image = instrumentation.uiAutomation.takeScreenshot()
        val file = File(instrumentation.targetContext.getExternalFilesDir(null), "$name.png")
        file.outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
        image.recycle()
        instrumentation.uiAutomation.executeShellCommand("cp ${file.absolutePath} /data/local/tmp/footyos-$name.png").use {
            android.os.ParcelFileDescriptor.AutoCloseInputStream(it).readBytes()
        }
    }
}
