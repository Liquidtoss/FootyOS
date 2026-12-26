package app.footyos.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.ViewModelProvider
import androidx.test.platform.app.InstrumentationRegistry
import app.footyos.FootyOsApplication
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
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private val container
        get() = (InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as FootyOsApplication).container

    private fun open(tab: String) = compose.onNodeWithText(tab, useUnmergedTree = true).performClick()
    private fun back() = compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
    private fun awaitText(text: String) = compose.waitUntil(5_000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }

    @Test fun backReturnsToTodayThenLeavesTheApp() {
        open("Soccer")
        awaitText("Own your wing")
        compose.onNodeWithText("Own your wing").assertExists()
        back()
        awaitText("Your daily edge")
        assertTrue(!compose.activity.isFinishing)
        compose.runOnUiThread { assertTrue(!compose.activity.onBackPressedDispatcher.hasEnabledCallbacks()) }
    }

    @Test fun savingAWeightSaysSo() {
        awaitText("kg")
        compose.onNodeWithText("kg").performScrollTo().performTextInput("81.2")
        compose.onNodeWithText("Save").performScrollTo().performClick()
        awaitText("Weight saved: 81.2 kg")
    }

    @Test fun deletedMealComesBackWholeWithUndo() {
        val today = LocalDate.now().toString()
        val meal = MealEntryEntity("undo-test", today, "Undo stew", null, 510, 40, 50, 15, source = "manual")
        val estimate = MealEstimateEntity("undo-test", "offline", "no-photo", 505.0, 40.0, 50.0, 15.0, "test", 1L, "{}")
        runBlocking { container.nutrition.repository.saveMeal(meal, estimate) }
        fun meals() = runBlocking { container.nutrition.repository.meals(today).first() }

        open("Nutrition")
        awaitText("Undo stew")
        compose.onNodeWithText("Meal details").performScrollTo().performClick()
        compose.onNodeWithText("Delete meal").performScrollTo().performClick()
        awaitText("Undo stew deleted")
        assertTrue(meals().none { it.id == meal.id })
        // Undo still works from another screen.
        open("Today")
        compose.onNodeWithText("Undo").assertIsDisplayed().performClick()
        compose.waitUntil(5_000) { meals().any { it.id == meal.id } }
        assertEquals(meal, meals().single { it.id == meal.id })

        val deletedAgain = runBlocking { container.nutrition.repository.deleteMeal(meal.id) }
        assertEquals(listOf(estimate), deletedAgain?.estimates)
    }

    @Test fun aLinkIsFollowedOnceAndWorksAgain() {
        val link = Intent(Intent.ACTION_VIEW, Uri.parse("footyos://open/soccer"))
        fun follow() = compose.runOnUiThread {
            val original = compose.activity.intent
            InstrumentationRegistry.getInstrumentation().callActivityOnNewIntent(compose.activity, link)
            // The test library finds its activity by the intent that started it.
            compose.activity.intent = original
        }
        follow()
        awaitText("Own your wing")
        back()
        awaitText("Your daily edge")
        follow()
        awaitText("Own your wing")
    }

    @Test fun aSecondTapOnDeleteKeepsTheUndo() {
        lateinit var messages: Messages
        compose.runOnUiThread { messages = ViewModelProvider(compose.activity)[Messages::class.java] }
        var restored: String? = null
        compose.runOnUiThread { messages.confirm("First deleted", undo = { it: String? -> restored = it }) { "meal" } }
        awaitText("First deleted")
        compose.runOnUiThread { messages.confirm("Second deleted", undo = { it: String? -> restored = it }) { null } }
        compose.waitForIdle()
        compose.onNodeWithText("Second deleted").assertDoesNotExist()
        compose.onNodeWithText("Undo").performClick()
        compose.waitUntil(5_000) { restored == "meal" }
    }
}
