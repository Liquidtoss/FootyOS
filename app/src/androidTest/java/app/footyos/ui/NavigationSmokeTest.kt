package app.footyos.ui

import android.graphics.Bitmap
import android.os.ParcelFileDescriptor
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.footyos.MainActivity
import java.io.File
import java.util.concurrent.TimeoutException
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class NavigationSmokeTest {
    @get:Rule(order = 0) val fresh = FreshData()
    @get:Rule(order = 1) val compose = createAndroidComposeRule<MainActivity>()

    @Test fun fourTabsAndSixLinks() {
        compose.awaitText(ON_TODAY)
        val tabs = compose.onAllNodes(isTab()).fetchSemanticsNodes().sortedBy { it.positionInRoot.x }
        assertEquals(listOf("Today", "Train", "Food", "Progress"), tabs.map { tab -> tab.config[SemanticsProperties.Text].joinToString { it.text } })
        compose.onNode(tab("Today")).assertIsSelected()

        compose.follow("nutrition")
        compose.awaitText("Photograph a meal")
        compose.onNode(tab("Food")).assertIsSelected()

        compose.follow("training")
        compose.awaitText("Start guided")
        compose.onNode(tab("Train")).assertIsSelected()
        // The gym page, on whichever of its two sessions comes next this week.
        compose.onNode(tab("Ball")).assertIsNotSelected()

        compose.follow("soccer")
        compose.awaitText("Winger session")
        compose.onNode(tab("Train")).assertIsSelected()
        compose.onNode(tab("Ball")).assertIsSelected()

        compose.follow("progress")
        compose.awaitText("Add a weigh-in")
        compose.onNode(tab("Progress")).assertIsSelected()

        // The week lies over the page it was opened from, without the bar.
        compose.follow("schedule")
        compose.awaitText("Your week")
        compose.onNodeWithText("Add to calendar").assertIsDisplayed()
        compose.onNode(described("Remind me, Saturday")).assertExists()
        compose.onAllNodes(isTab()).assertCountEquals(0)

        compose.follow("today")
        compose.awaitText(ON_TODAY)
        compose.onNode(tab("Today")).assertIsSelected()
        compose.onAllNodes(isTab()).assertCountEquals(4)
    }

    @Test fun mainScreensAndFormRemainReachable() {
        compose.awaitText(ON_TODAY)
        compose.onNodeWithText(ON_TODAY).reach().assertIsDisplayed()
        capture("today")

        compose.openTab("Food")
        compose.awaitText("Photograph a meal")
        compose.onNodeWithText("No meals yet today").reach().assertIsDisplayed()
        capture("nutrition")

        compose.openTab("Train")
        // Which session Train opens on depends on the day, so pick one.
        compose.openTab("Upper")
        compose.awaitText("Upper body")
        compose.awaitNode(button("Start guided") and isEnabled())
        capture("training")

        // How an exercise is done, from its row in the list.
        compose.tap("Kettlebell floor press")
        compose.awaitText("Form cues")
        compose.onNodeWithText("Form cues").assertIsDisplayed()
        capture("form")
        compose.onNodeWithText("Close").performClick()

        // The guided player takes the whole screen, and gives it back when it is left.
        compose.tap("Start guided")
        compose.awaitNode(described("Close the exercise"))
        compose.onNodeWithText("Exercise 1 of 7").assertIsDisplayed()
        compose.onAllNodes(isTab()).assertCountEquals(0)
        capture("guided")
        compose.onNode(described("Close the exercise")).performClick()
        compose.awaitText("Leave this exercise?")
        capture("guided-leave")
        compose.onNodeWithText("Leave without saving").performClick()
        compose.awaitText("Start guided")

        // Logging without the timer, and back to the list.
        compose.awaitNode(button("Just log") and isEnabled())
        compose.tap("Just log")
        compose.awaitText("Save, next 1-arm kettlebell row")
        capture("log")
        compose.onNode(described("Back to the exercises")).performClick()
        compose.awaitText("Start guided")

        compose.openTab("Ball")
        compose.awaitText("Winger session")
        compose.onNodeWithText("Winger session").assertIsDisplayed()
        capture("soccer")

        compose.openTab("Progress")
        compose.awaitText("Add a weigh-in")
        compose.onNodeWithText("No weigh-ins yet").reach().assertIsDisplayed()
        capture("progress")

        compose.openTab("Today")
        compose.awaitText(ON_TODAY)
        compose.onNode(described("Your week")).performClick()
        compose.awaitText("Your week")
        compose.onNodeWithText("Your week").assertIsDisplayed()
        capture("schedule")
        compose.onNode(described("Back")).performClick()
        compose.awaitText(ON_TODAY)
    }

    /** Saves a picture of the screen for a person to look at afterwards. */
    private fun capture(name: String) {
        compose.waitForIdle()
        // Compose being idle doesn't cover a dialog's window still moving in, so wait until the screen has stopped reporting changes.
        try {
            instrumentation.uiAutomation.waitForIdle(300, 3_000)
        } catch (_: TimeoutException) {
            // A countdown or a clip keeps reporting. The picture is taken anyway.
        }
        val image = instrumentation.uiAutomation.takeScreenshot()
        val file = File(appContext.getExternalFilesDir(null), "$name.png")
        file.outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
        image.recycle()
        instrumentation.uiAutomation.executeShellCommand("cp ${file.absolutePath} /data/local/tmp/footyos-$name.png").use {
            ParcelFileDescriptor.AutoCloseInputStream(it).readBytes()
        }
    }
}
