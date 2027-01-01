package app.footyos.nutrition

import app.footyos.domain.Macros
import app.footyos.domain.MealEstimate
import app.footyos.domain.MealFlow
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class MealTextTest {
    private val foods = listOf("Chicken thigh" to "170 g", "White rice, cooked" to "260 g", "Olive oil" to "5 g")
    private val bowl = MealEstimate("Chicken rice bowl", Macros(690, 58, 78, 15), 590, 800, foods)
    private val loading = MealFlow().pick("meal_a.jpg").estimate()

    @Test fun aResultReadsAsItsCaloriesAndTheirLikelyRange() {
        assertEquals("690 kcal", MealText.calories(bowl))
        assertEquals("Photo estimate, likely 590 to 800", MealText.range(bowl))
        assertEquals("Chicken rice bowl, 690 kcal. Photo estimate, likely 590 to 800 kcal.", MealText.spoken(bowl))
        val feast = bowl.copy(macros = Macros(1240, 80, 120, 40), low = 980, high = 1510)
        assertEquals("1,240 kcal", MealText.calories(feast))
        assertEquals("Photo estimate, likely 980 to 1,510", MealText.range(feast))
    }

    @Test fun numbersTypedOverAnEstimateAreSavedAsTheyWereEntered() {
        val edited = MealText.edited(bowl, " Chicken and rice ", "640", "52", "70", "0")
        assertEquals(bowl.copy(name = "Chicken and rice", macros = Macros(640, 52, 70, 0)), edited)
        // The foods and the range are the photo's, and stay.
        assertEquals(foods, edited!!.foods)
        // Opened and left as it was, the estimate is the meal.
        assertEquals(bowl, MealText.edited(bowl, "Chicken rice bowl", "690", "58", "78", "15"))
        assertEquals(bowl.copy(macros = Macros(10000, 58, 78, 15)), MealText.edited(bowl, "Chicken rice bowl", "10000", "58", "78", "15"))
    }

    @Test fun whatCannotBeSavedIsNoMeal() {
        assertEquals(null, MealText.edited(bowl, " ", "690", "58", "78", "15"))
        assertEquals(null, MealText.edited(bowl, "Bowl", "", "58", "78", "15"))
        assertEquals(null, MealText.edited(bowl, "Bowl", "690", "58", "78", ""))
        assertEquals(null, MealText.edited(bowl, "Bowl", "10001", "58", "78", "15"))
        assertEquals(null, MealText.edited(bowl, "Bowl", "690", "-1", "78", "15"))
        assertEquals(null, MealText.edited(bowl, "Bowl", "690", "58", "7.5", "15"))
    }

    @Test fun onlyDigitsAreKeptOfATypedNumber() {
        assertEquals("690", MealText.digits("690"))
        assertEquals("690", MealText.digits("6 9,0 kcal"))
        assertEquals("12345", MealText.digits("1234567"))
        assertEquals("", MealText.digits("-"))
    }

    @Test fun aMealIsMarkedByWhetherItsNumbersWereTypedOver() {
        assertEquals("gemini (user confirmed)", MealText.source(bowl, bowl))
        assertEquals("gemini (user edited)", MealText.source(bowl, bowl.copy(macros = Macros(640, 58, 78, 15))))
        assertEquals("gemini (user edited)", MealText.source(bowl, bowl.copy(name = "Chicken and rice")))
        // A name that only lost the spaces around it wasn't edited.
        assertEquals("gemini (user confirmed)", MealText.source(bowl.copy(name = " Chicken rice bowl "), bowl))
    }

    @Test fun theAnswerBecomesWholeNumbersWithItsFoods() {
        val answer = GeminiMealResult("Chicken rice bowl", Nutrients(689.6, 58.4, 77.5, 15.2), 589.5, 800.4, "Cooked in a teaspoon of oil.", "unused")
        assertEquals(bowl.copy(macros = Macros(690, 58, 78, 15)), answer.toEstimate(foods))
    }

    @Test fun everyFailureSaysWhatHappenedAndWhatToDo() {
        val codes = listOf(
            MealFlow.NO_KEY, "setup", "auth", "permission", "request", "model", "quota", "server", "timeout", "offline", "tls", "network",
            "blocked", "truncated", "no_food", "invalid_output", "empty_output", "image_size", "response_size", "expired", "pending", "failed", "http_418", null,
        )
        for (code in codes) {
            val words = MealText.failure(code)
            assertTrue("$code: $words", words.endsWith(".") && words.count { it == '.' } >= 2)
            // The buttons under it are "Try again", "Type it in" and "Photo setup", and the words use the same names.
            assertTrue("$code: $words", listOf("try again", "type this meal in", "photo setup").any { it in words.lowercase() })
            // Wording from before the redesign names buttons that are gone.
            for (old in listOf("Retry Gemini", "offline entry", "Gemini setup", "calculator below")) assertFalse("$code: $words", old in words)
        }
    }

    @Test fun onlyAMissingKeyIsHeadedAsEstimatesBeingOff() {
        assertEquals("Photo estimates are off", MealText.failureTitle(MealFlow.NO_KEY))
        assertEquals("No estimate this time", MealText.failureTitle("network"))
        assertEquals("No estimate this time", MealText.failureTitle(null))
    }

    @Test fun aKeptEstimateSaysWhyTheSecondTryFailed() {
        assertEquals("Gemini's request limit is reached for now. Your earlier estimate is kept.", MealText.kept("quota"))
        assertEquals("The estimate didn't arrive. Your earlier estimate is kept.", MealText.kept("something new"))
    }

    @Test fun aCorrectionCarriesTheUsersFoodsAndCookingDetails() {
        val sent = MealText.correction("Chicken thigh · 120 g", "No oil")
        assertTrue(sent.contains("Chicken thigh · 120 g"))
        assertTrue(sent.endsWith("No oil"))
    }

    @Test fun withoutAKeyANewPhotoShowsAsFailedAtOnce() {
        val ready = MealFlow().pick("meal_a.jpg")
        assertEquals(ready, ready.withKey(configured = true))
        val shown = ready.withKey(configured = false)
        assertEquals(MealFlow("meal_a.jpg", MealFlow.Stage.Failed, error = MealFlow.NO_KEY), shown)
        // There is nothing to send it with, so trying again does nothing.
        assertEquals(shown, shown.retry())
        // Once a key is there, the photo waits for its button again.
        assertEquals(ready, shown.withKey(configured = true))
    }

    @Test fun theKeyChangesNothingElse() {
        val result = loading.answer("meal_a.jpg", bowl)
        val failed = loading.fail("meal_a.jpg", "network")
        for (flow in listOf(MealFlow(), loading, result, failed)) {
            assertEquals(flow, flow.withKey(configured = true))
            assertEquals(flow, flow.withKey(configured = false))
        }
    }

    @Test fun everyStageComesBackAsItWasKept() {
        val stages = listOf(
            MealFlow(),
            MealFlow().pick("meal_a.jpg"),
            loading,
            loading.answer("meal_a.jpg", bowl),
            loading.answer("meal_a.jpg", bowl.copy(foods = emptyList())),
            loading.fail("meal_a.jpg", "network"),
            loading.fail("meal_a.jpg", MealFlow.NO_KEY),
        )
        for (flow in stages) assertEquals(flow, flowOf(flow.saved()))
    }

    @Test fun whatWasKeptHoldsNothingButThePhotosNameAndTheEstimate() {
        assertEquals(listOf("meal_a.jpg", "Loading", null), loading.saved())
        assertEquals(
            listOf("meal_a.jpg", "Result", null, "Chicken rice bowl", "690", "58", "78", "15", "590", "800",
                "Chicken thigh", "170 g", "White rice, cooked", "260 g", "Olive oil", "5 g"),
            loading.answer("meal_a.jpg", bowl).saved(),
        )
    }

    @Test fun somethingKeptThatDoesNotAddUpStartsEmpty() {
        assertEquals(MealFlow(), flowOf(emptyList()))
        assertEquals(MealFlow(), flowOf(listOf(null, "Ready", null)))
        assertEquals(MealFlow(), flowOf(listOf("meal_a.jpg", "A stage from another version", null)))
        // A result without its estimate, with a number that isn't one, or with a food that lost its amount.
        assertEquals(MealFlow(), flowOf(listOf("meal_a.jpg", "Result", null)))
        assertEquals(MealFlow(), flowOf(listOf("meal_a.jpg", "Result", null, "Bowl", "690", "many", "78", "15", "590", "800")))
        assertEquals(MealFlow(), flowOf(listOf("meal_a.jpg", "Result", null, "Bowl", "690", "58", "78", "15", "590")))
        assertEquals(MealFlow(), flowOf(listOf("meal_a.jpg", "Result", null, "Bowl", "690", "58", "78", "15", "590", "800", "Rice")))
        // A failure that lost its reason is still a failure that can be tried again.
        assertEquals(MealFlow("meal_a.jpg", MealFlow.Stage.Failed, error = "failed"), flowOf(listOf("meal_a.jpg", "Failed", null)))
    }

    @Test fun aPhotoOfUpTo25MbIsCopiedWhole() {
        assertEquals(25L * 1024 * 1024, PHOTO_MOST_BYTES)
        val bytes = ByteArray(20_000) { (it % 251).toByte() }
        val out = ByteArrayOutputStream()
        assertEquals(20_000L, copyPhoto(ByteArrayInputStream(bytes), out, most = 20_000))
        assertArrayEquals(bytes, out.toByteArray())
    }

    @Test fun aPhotoOverTheLimitIsRefusedBeforeItIsReadToTheEnd() {
        val out = ByteArrayOutputStream()
        assertThrows(IllegalArgumentException::class.java) { copyPhoto(ByteArrayInputStream(ByteArray(20_001)), out, most = 20_000) }
        // One byte over the real limit, from a source that is never held in memory.
        val endless = object : InputStream() {
            var given = 0L
            override fun read(): Int = throw UnsupportedOperationException()
            override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
                given += length
                return length
            }
        }
        val nowhere = object : java.io.OutputStream() {
            override fun write(byte: Int) = Unit
            override fun write(buffer: ByteArray, offset: Int, length: Int) = Unit
        }
        assertThrows(IllegalArgumentException::class.java) { copyPhoto(endless, nowhere) }
        assertTrue(endless.given in (PHOTO_MOST_BYTES + 1)..(PHOTO_MOST_BYTES + 8192))
    }
}
