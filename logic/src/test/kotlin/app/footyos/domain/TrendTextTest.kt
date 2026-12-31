package app.footyos.domain

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class TrendTextTest {
    // 88.6 kg lies in the first phase of the plan, which aims for 0.60 to 0.80 kg a week.
    private val weight = 88.6

    @Test fun withoutAWeighInTheTitleAsksForOne() {
        assertEquals("Weigh in to start your trend", TrendText.title(null, weight, hasWeighIns = false))
    }

    @Test fun withTooFewWeighInsTheTitleSaysWhatATrendNeeds() {
        assertEquals("A trend needs 4 weigh-ins over 2 weeks", TrendText.title(null, weight, hasWeighIns = true))
    }

    @Test fun onPlanWhenInsideThePhaseRange() {
        assertEquals("0.7 kg a week, on plan", TrendText.title(0.7, weight, true))
        // Both ends of the range belong to it.
        assertEquals("0.6 kg a week, on plan", TrendText.title(0.6, weight, true))
        assertEquals("0.8 kg a week, on plan", TrendText.title(0.8, weight, true))
    }

    @Test fun fasterThanPlanAboveTheRange() {
        assertEquals("0.9 kg a week, faster than plan", TrendText.title(0.9, weight, true))
        assertEquals("1.4 kg a week, faster than plan", TrendText.title(1.42, weight, true))
    }

    @Test fun slowerThanPlanBelowTheRange() {
        assertEquals("0.3 kg a week, slower than plan", TrendText.title(0.3, weight, true))
        assertEquals("0.0 kg a week, slower than plan", TrendText.title(0.0, weight, true))
    }

    @Test fun theRangeFollowsThePhaseOfTheWeight() {
        // From 80 kg down the plan slows to 0.50 to 0.70, and from 74 kg down to 0.35 to 0.55.
        assertEquals("0.8 kg a week, faster than plan", TrendText.title(0.8, 79.0, true))
        assertEquals("0.5 kg a week, on plan", TrendText.title(0.5, 79.0, true))
        assertEquals("0.5 kg a week, on plan", TrendText.title(0.5, 70.0, true))
        assertEquals("0.3 kg a week, slower than plan", TrendText.title(0.3, 70.0, true))
    }

    @Test fun aGainIsWrittenAsUp() {
        assertEquals("Up 0.2 kg a week", TrendText.title(-0.2, weight, true))
        assertEquals("Up 1.0 kg a week", TrendText.title(-1.04, weight, true))
        // Too small a gain to write isn't called one.
        assertEquals("0.0 kg a week, slower than plan", TrendText.title(-0.04, weight, true))
    }

    @Test fun sprintsAreFasterOrSlowerToAHundredth() {
        assertEquals("0.05 faster", TrendText.change(1.84, 1.89, "s", lowerIsBetter = true))
        assertEquals("0.03 slower", TrendText.change(3.15, 3.12, "s", lowerIsBetter = true))
        assertEquals("0.10 faster", TrendText.change(4.21, 4.31, "s", lowerIsBetter = true))
    }

    @Test fun jumpsAreFurtherOrShorterInWholeCentimetres() {
        assertEquals("6 further", TrendText.change(231.0, 225.0, "cm", lowerIsBetter = false))
        assertEquals("4 shorter", TrendText.change(221.0, 225.0, "cm", lowerIsBetter = false))
    }

    @Test fun theSameResultIsNoChange() {
        assertEquals("no change", TrendText.change(1.84, 1.84, "s", lowerIsBetter = true))
        assertEquals("no change", TrendText.change(231.0, 231.0, "cm", lowerIsBetter = false))
        // Closer together than the last digit that is written.
        assertEquals("no change", TrendText.change(1.841, 1.844, "s", lowerIsBetter = true))
        assertEquals("no change", TrendText.change(231.2, 231.0, "cm", lowerIsBetter = false))
    }

    @Test fun withoutAnEarlierResultItIsTheFirstTest() {
        assertEquals("first test", TrendText.change(1.84, null, "s", lowerIsBetter = true))
        assertEquals("first test", TrendText.change(231.0, null, "cm", lowerIsBetter = false))
    }

    @Test fun numbersKeepTheirPointOnEveryPhone() {
        val before = Locale.getDefault()
        try {
            Locale.setDefault(Locale.GERMANY)
            assertEquals("0.7 kg a week, on plan", TrendText.title(0.7, weight, true))
            assertEquals("Up 0.2 kg a week", TrendText.title(-0.2, weight, true))
            assertEquals("0.05 faster", TrendText.change(1.84, 1.89, "s", lowerIsBetter = true))
        } finally {
            Locale.setDefault(before)
        }
    }
}
