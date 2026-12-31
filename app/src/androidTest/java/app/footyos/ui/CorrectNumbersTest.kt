package app.footyos.ui

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import app.footyos.MainActivity
import app.footyos.data.local.MealEntryEntity
import app.footyos.domain.PerformancePlan
import java.time.LocalDate
import java.util.Locale
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class CorrectNumbersTest {
    @get:Rule(order = 0) val fresh = FreshData()
    @get:Rule(order = 1) val compose = createAndroidComposeRule<MainActivity>()

    @Test fun commaWeightSavesAsADecimalAndASlippedDigitIsRefused() {
        compose.awaitText(ON_TODAY)
        compose.openTab("Progress")
        compose.tap("Add a weigh-in")
        compose.awaitText("Save weigh-in")
        val field = described("Weight, kg")
        compose.onNode(field).reach().performTextInput("885")
        // The field itself says what is wrong, which is how a screen reader hears it.
        compose.onNode(field and SemanticsMatcher.expectValue(SemanticsProperties.Error, "Enter a weight from 30 to 300 kg.")).assertExists()
        compose.onNode(button("Save weigh-in")).assertIsNotEnabled()
        compose.onNode(field).performTextClearance()
        compose.onNode(field).performTextInput("88,5")
        compose.onNode(field and hasText("88.5")).assertExists()
        compose.onNode(button("Save weigh-in")).assertIsEnabled()
        compose.tap("Save weigh-in")
        compose.waitUntil(WAIT_MS) { runBlocking { container.weightRepository.weights.first() }.lastOrNull()?.kilograms == 88.5 }
        compose.awaitText("Weigh-in saved: 88.5 kg")
    }

    @Test fun emptySprintTestCannotBeSaved() {
        compose.awaitText(ON_TODAY)
        compose.openTab("Progress")
        compose.tap("Add a test")
        compose.awaitText("Save test")
        compose.onNode(button("Save test")).assertIsNotEnabled()
        compose.onNode(described("10 m sprint, s")).reach().performTextInput("1.8")
        compose.onNode(button("Save test")).assertIsEnabled()
    }

    @Test fun leftAndOverAgreeOnTodayAndFood() {
        val today = LocalDate.now()
        val meals = container.nutrition.repository
        fun eat(id: String, kcal: Int) = runBlocking { meals.saveMeal(MealEntryEntity(id, today.toString(), "Test meal $id", null, kcal, 0, 0, 0), null) }
        // The target is 2,450 on a Tuesday and a Thursday, as long as no weekly change has moved it. On
        // any other day the meals keep the same two distances from the target: 1,410 and then 2,570 of 2,450.
        val offset = runBlocking { container.settingsRepository.settings.first() }.calorieOffset
        val target = PerformancePlan.calories(today.dayOfWeek, offset)
        val first = target - 1_040

        compose.awaitText(ON_TODAY)
        eat("first", first)
        compose.awaitNode(saysLeft("1,040 kcal left", onToday = true))
        compose.openTab("Food")
        compose.awaitNode(saysLeft("1,040 kcal left", onToday = false))
        compose.awaitText(String.format(Locale.US, "%,d eaten", first))
        compose.awaitText(String.format(Locale.US, "%,d today", target))

        eat("second", 1_160)
        compose.awaitNode(saysLeft("120 kcal over", onToday = false))
        compose.awaitText(String.format(Locale.US, "%,d eaten", target + 120))
        compose.openTab("Today")
        compose.awaitText(ON_TODAY)
        compose.awaitNode(saysLeft("120 kcal over", onToday = true))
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

    /**
     * The large number of what is left to eat, as a screen reader gets it. Food says just
     * that. Today goes on with the protein, as in "1,040 kcal left, 170 g protein left".
     */
    private fun saysLeft(words: String, onToday: Boolean) = SemanticsMatcher("says \"$words\"") { node ->
        node.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty().any { if (onToday) it.startsWith("$words, ") else it == words }
    }
}
