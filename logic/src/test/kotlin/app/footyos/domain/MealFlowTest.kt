package app.footyos.domain

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MealFlowTest {
    private val bowl = MealEstimate(
        name = "Chicken rice bowl",
        macros = Macros(690, 58, 78, 15),
        low = 590,
        high = 800,
        foods = listOf("Chicken thigh" to "170 g", "White rice, cooked" to "260 g"),
    )
    private val loadingA = MealFlow().pick("a").estimate()

    @Test fun aNewFlowHasNothing() {
        assertEquals(MealFlow(null, MealFlow.Stage.Empty, null, null), MealFlow())
    }

    @Test fun aPickedPhotoWaitsUntilItIsSent() {
        val picked = MealFlow().pick("a")
        assertEquals("a", picked.photo)
        assertEquals(MealFlow.Stage.Ready, picked.stage)
        assertEquals(MealFlow.Stage.Loading, picked.estimate().stage)
        assertEquals("a", picked.estimate().photo)
    }

    @Test fun onlyAReadyPhotoCanBeSent() {
        assertEquals(MealFlow(), MealFlow().estimate())
        // A second tap while the first request runs starts nothing new.
        assertEquals(loadingA, loadingA.estimate())
        val result = loadingA.answer("a", bowl)
        assertEquals(result, result.estimate())
        val failed = loadingA.fail("a", "network")
        assertEquals(failed, failed.estimate())
    }

    @Test fun theAnswerForTheWaitingPhotoBecomesTheResult() {
        val result = loadingA.answer("a", bowl)
        assertEquals(MealFlow.Stage.Result, result.stage)
        assertEquals(bowl, result.estimate)
        assertEquals("a", result.photo)
        assertNull(result.error)
    }

    @Test fun lateAnswerForAnotherPhotoIsIgnored() {
        val loadingB = loadingA.pick("b").estimate()
        assertEquals(loadingB, loadingB.answer("a", bowl))
        assertEquals(loadingB, loadingB.fail("a", "network"))
        // The answer for the photo that is waited for still gets through afterwards.
        assertEquals(MealFlow.Stage.Result, loadingB.answer("a", bowl).answer("b", bowl).stage)
    }

    @Test fun anAnswerNobodyWaitsForIsIgnored() {
        val ready = MealFlow().pick("a")
        assertEquals(ready, ready.answer("a", bowl))
        assertEquals(ready, ready.fail("a", "network"))
        assertEquals(MealFlow(), MealFlow().answer("a", bowl))
        // Once the flow was given up, the answer still under way changes nothing.
        assertEquals(MealFlow(), loadingA.clear().answer("a", bowl))
        // A result stays as it is when the same answer comes a second time with other numbers.
        val result = loadingA.answer("a", bowl)
        assertEquals(result, result.answer("a", bowl.copy(name = "Something else")))
        assertEquals(result, result.fail("a", "network"))
    }

    @Test fun aFailureCanBeTriedAgain() {
        val failed = loadingA.fail("a", "network")
        assertEquals(MealFlow.Stage.Failed, failed.stage)
        assertEquals("network", failed.error)
        assertNull(failed.estimate)
        val again = failed.retry()
        assertEquals(MealFlow.Stage.Loading, again.stage)
        assertEquals("a", again.photo)
        assertNull(again.error)
        assertEquals(MealFlow.Stage.Result, again.answer("a", bowl).stage)
    }

    @Test fun withoutAKeyThereIsNothingToTryAgain() {
        assertEquals("no_key", MealFlow.NO_KEY)
        val noKey = loadingA.fail("a", "no_key")
        assertEquals(MealFlow.Stage.Failed, noKey.stage)
        assertEquals("no_key", noKey.error)
        assertEquals(noKey, noKey.retry())
    }

    @Test fun onlyAFailureCanBeTriedAgain() {
        assertEquals(MealFlow(), MealFlow().retry())
        val ready = MealFlow().pick("a")
        assertEquals(ready, ready.retry())
        assertEquals(loadingA, loadingA.retry())
        val result = loadingA.answer("a", bowl)
        assertEquals(result, result.retry())
    }

    @Test fun aNewPhotoDropsWhatWasKnownAboutTheOldOne() {
        assertEquals(MealFlow("b", MealFlow.Stage.Ready), loadingA.answer("a", bowl).pick("b"))
        assertEquals(MealFlow("b", MealFlow.Stage.Ready), loadingA.fail("a", "network").pick("b"))
    }

    @Test fun clearStartsOver() {
        assertEquals(MealFlow(), loadingA.answer("a", bowl).clear())
        assertEquals(MealFlow(), loadingA.fail("a", "network").clear())
        assertEquals(MealFlow(), loadingA.clear())
    }

    @Test fun leavesSaysWhatTheMealLeavesOfTheDay() {
        val day = DayFood.of(eaten = Macros(720, 57, 90, 20), target = Macros(2450, 170, 250, 70))
        assertEquals("Leaves 1,040 kcal and 55 g protein for today.", MealFlow.leaves(day, bowl.macros))
    }

    @Test fun leavesSaysHowFarOverTheMealTakesTheDay() {
        val target = Macros(2450, 170, 250, 70)
        val bothOver = DayFood.of(eaten = Macros(1880, 124, 200, 60), target = target)
        assertEquals("Leaves 120 kcal over and 12 g protein over for today.", MealFlow.leaves(bothOver, bowl.macros))
        val caloriesOver = DayFood.of(eaten = Macros(3000, 57, 200, 60), target = target)
        assertEquals("Leaves 1,240 kcal over and 55 g protein for today.", MealFlow.leaves(caloriesOver, bowl.macros))
        // A meal that lands exactly on the target leaves nothing, and is not over.
        val exact = DayFood.of(eaten = Macros(1760, 112, 200, 60), target = target)
        assertEquals("Leaves 0 kcal and 0 g protein for today.", MealFlow.leaves(exact, bowl.macros))
    }

    @Test fun leavesWritesItsThousandsWithACommaOnEveryPhone() {
        val before = Locale.getDefault()
        try {
            Locale.setDefault(Locale.GERMANY)
            val day = DayFood.of(eaten = Macros(720, 57, 90, 20), target = Macros(2450, 170, 250, 70))
            assertEquals("Leaves 1,040 kcal and 55 g protein for today.", MealFlow.leaves(day, bowl.macros))
        } finally {
            Locale.setDefault(before)
        }
    }
}
