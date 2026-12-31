package app.footyos.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.ViewModelProvider
import app.footyos.MainActivity
import app.footyos.data.local.MealEntryEntity
import app.footyos.data.local.MealEstimateEntity
import app.footyos.ui.components.Messages
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class BackAndConfirmTest {
    @get:Rule(order = 0) val fresh = FreshData()
    @get:Rule(order = 1) val compose = createAndroidComposeRule<MainActivity>()

    private fun back() = compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }

    @Test fun backReturnsToTodayThenLeavesTheApp() {
        compose.awaitText(ON_TODAY)
        // Back closes the week that lies over Today.
        compose.onNode(described("Your week")).performClick()
        compose.awaitText("Add to calendar")
        back()
        compose.awaitText(ON_TODAY)
        // From another tab it leads to Today, and from there out of the app.
        compose.openTab("Train")
        compose.openTab("Ball")
        compose.awaitText("Winger session")
        back()
        compose.awaitText(ON_TODAY)
        assertTrue(!compose.activity.isFinishing)
        compose.runOnUiThread { assertTrue(!compose.activity.onBackPressedDispatcher.hasEnabledCallbacks()) }
    }

    @Test fun savingAWeightSaysSo() {
        compose.awaitText(ON_TODAY)
        compose.openTab("Progress")
        compose.tap("Add a weigh-in")
        compose.awaitText("Save weigh-in")
        compose.onNode(described("Weight, kg")).reach().performTextInput("81.2")
        compose.tap("Save weigh-in")
        compose.awaitText("Weigh-in saved: 81.2 kg")
        // The form has made way for the page it was opened from.
        compose.awaitNode(button("Add a weigh-in"))
    }

    @Test fun deletedMealComesBackWholeWithUndo() {
        val today = LocalDate.now().toString()
        val meal = MealEntryEntity("undo-test", today, "Undo stew", null, 510, 40, 50, 15, source = "manual")
        val estimate = MealEstimateEntity("undo-test", "offline", "no-photo", 505.0, 40.0, 50.0, 15.0, "test", 1L, "{}")
        runBlocking { container.nutrition.repository.saveMeal(meal, estimate) }
        fun meals() = runBlocking { container.nutrition.repository.meals(today).first() }

        compose.awaitText(ON_TODAY)
        compose.openTab("Food")
        // A tap on the meal opens it, and its delete button is in there.
        compose.tap("Undo stew")
        compose.tap("Delete meal")
        compose.awaitText("Undo stew deleted")
        assertTrue(meals().none { it.id == meal.id })
        // Undo still works from another screen.
        compose.openTab("Today")
        compose.awaitText(ON_TODAY)
        compose.onNodeWithText("Undo").assertIsDisplayed().performClick()
        compose.waitUntil(WAIT_MS) { meals().any { it.id == meal.id } }
        assertEquals(meal, meals().single { it.id == meal.id })

        val deletedAgain = runBlocking { container.nutrition.repository.deleteMeal(meal.id) }
        assertEquals(listOf(estimate), deletedAgain?.estimates)
    }

    @Test fun aLinkIsFollowedOnceAndWorksAgain() {
        compose.awaitText(ON_TODAY)
        compose.follow("soccer")
        compose.awaitText("Winger session")
        back()
        compose.awaitText(ON_TODAY)
        compose.follow("soccer")
        compose.awaitText("Winger session")
    }

    @Test fun aSecondTapOnDeleteKeepsTheUndo() {
        compose.awaitText(ON_TODAY)
        lateinit var messages: Messages
        compose.runOnUiThread { messages = ViewModelProvider(compose.activity)[Messages::class.java] }
        var restored: String? = null
        compose.runOnUiThread { messages.confirm("First deleted", undo = { it: String? -> restored = it }) { "meal" } }
        compose.awaitText("First deleted")
        compose.runOnUiThread { messages.confirm("Second deleted", undo = { it: String? -> restored = it }) { null } }
        compose.waitForIdle()
        compose.onNodeWithText("Second deleted").assertDoesNotExist()
        compose.onNodeWithText("Undo").performClick()
        compose.waitUntil(WAIT_MS) { restored == "meal" }
    }
}
