package app.footyos.ui

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry
import app.footyos.domain.ExerciseCatalog
import app.footyos.ui.components.Demo
import app.footyos.ui.components.DemoViewer
import app.footyos.ui.theme.FootyOsTheme
import java.io.File
import org.junit.Rule
import org.junit.Test

/** Loads the shared figure with each of its clips and photographs every view for review. */
class TeachingFigureTest {
    @get:Rule val compose = createComposeRule()

    @Test fun bothClipsShowEveryViewAndSide() {
        val demo = mutableStateOf(Demo.of(ExerciseCatalog.byId("swing")!!))
        compose.setContent { FootyOsTheme { DemoViewer(demo.value) } }
        views("swing")
        compose.onNodeWithText("Works: glutes, hamstrings, core").assertIsDisplayed()
        compose.runOnIdle { demo.value = Demo.cutInside }
        views("cut_left")
        compose.onNodeWithText("Right wing").performClick()
        compose.onNodeWithText("The white sock is the left foot.", substring = true).assertIsDisplayed()
        views("cut_right")
    }

    private fun views(name: String) {
        compose.waitUntil(15_000) { compose.onAllNodesWithText("Loading 3D…").fetchSemanticsNodes().isEmpty() }
        val opened = android.os.SystemClock.uptimeMillis()
        while (!pictureVisible() && android.os.SystemClock.uptimeMillis() - opened < 10_000) android.os.SystemClock.sleep(50)
        println("figure $name visible after ${android.os.SystemClock.uptimeMillis() - opened} ms")
        for (view in listOf("Reset view", "Side", "Front", "Back", "Top")) {
            compose.onNodeWithText(view).performClick()
            compose.waitForIdle()
            android.os.SystemClock.sleep(1300)
            capture("${name}_${view.substringBefore(' ').lowercase()}")
        }
        compose.onNodeWithText("Reset view").performClick()
    }

    /** Whether anything but the black background shows in the picture. */
    private fun pictureVisible(): Boolean {
        val shot = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()
        val bitmap = shot.copy(android.graphics.Bitmap.Config.ARGB_8888, false)
        val column = IntArray(bitmap.height / 5)
        bitmap.getPixels(column, 0, 1, bitmap.width / 2, bitmap.height / 12, 1, column.size)
        bitmap.recycle(); shot.recycle()
        return column.any { it and 0xffffff != 0 }
    }

    private fun capture(label: String) {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val folder = File(instrumentation.targetContext.getExternalFilesDir(null), "viewer-review").apply { mkdirs() }
        val shot = instrumentation.uiAutomation.takeScreenshot()
        File(folder, "figure_$label.png").outputStream().use { shot.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        shot.recycle()
    }
}
