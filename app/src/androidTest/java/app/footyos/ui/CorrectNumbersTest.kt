package app.footyos.ui

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.platform.app.InstrumentationRegistry
import app.footyos.FootyOsApplication
import app.footyos.MainActivity
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class CorrectNumbersTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private val container
        get() = (InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as FootyOsApplication).container

    private fun awaitText(text: String) = compose.waitUntil(5_000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }

    @Test fun commaWeightSavesAsADecimalAndASlippedDigitIsRefused() {
        awaitText("kg")
        compose.onNodeWithText("kg").performScrollTo().performTextInput("885")
        compose.onNodeWithText("Enter a weight from 30 to 300 kg.").assertExists()
        compose.onNodeWithText("Save").assertIsNotEnabled()
        compose.onNodeWithText("kg").performTextClearance()
        compose.onNodeWithText("kg").performTextInput("88,5")
        compose.onNodeWithText("Save").performScrollTo().assertIsEnabled().performClick()
        compose.waitUntil(5_000) { runBlocking { container.weightRepository.weights.first() }.lastOrNull()?.kilograms == 88.5 }
        awaitText("88.5 kg")
    }

    @Test fun emptySprintTestCannotBeSaved() {
        compose.onNodeWithText("Training", useUnmergedTree = true).performClick()
        awaitText("Record sprint & jump results")
        compose.onNodeWithText("Record sprint & jump results").performScrollTo().performClick()
        compose.onNodeWithText("Save test").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithText("10 m sprint (s)").performScrollTo().performTextInput("1,8")
        compose.onNodeWithText("Save test").performScrollTo().assertIsEnabled()
    }

    @Test fun aSecondCalorieChangeInTheSameWeekIsIgnored() = runBlocking {
        val settings = container.settingsRepository
        val saved = settings.settings.first()
        // Past the change a previous run of this test may have left.
        val today = maxOf(LocalDate.now(), saved.lastCalorieChange?.plusDays(7) ?: LocalDate.MIN)
        val before = saved.calorieOffset
        settings.adjustCalories(-100, today)
        settings.adjustCalories(-100, today.plusDays(6))
        assertEquals(before - 100, settings.settings.first().calorieOffset)
        settings.adjustCalories(100, today.plusDays(7))
        assertEquals(before, settings.settings.first().calorieOffset)
    }
}
