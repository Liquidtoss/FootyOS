package app.footyos.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ControlRulesTest {
    @Test fun stepMovesByTheDeltaAndStopsAtTheEnds() {
        assertEquals(6, ControlRules.step(5, +1, 0, 20))
        assertEquals(4, ControlRules.step(5, -1, 0, 20))
        assertEquals(20, ControlRules.step(20, +1, 0, 20))
        assertEquals(0, ControlRules.step(0, -1, 0, 20))
        assertEquals(120, ControlRules.step(118, +5, 0, 120))
        assertEquals(0, ControlRules.step(3, -5, 0, 120))
    }

    @Test fun stepNeverWrapsAround() {
        assertEquals(Int.MAX_VALUE, ControlRules.step(Int.MAX_VALUE, +1, 0, Int.MAX_VALUE))
        assertEquals(Int.MIN_VALUE, ControlRules.step(Int.MIN_VALUE, -1, Int.MIN_VALUE, 0))
    }

    @Test fun aValueOutsideItsRangeIsBroughtBackIn() {
        assertEquals(20, ControlRules.step(35, 0, 0, 20))
        assertEquals(0, ControlRules.step(-4, 0, 0, 20))
    }

    @Test fun laterRowsWaitLongerUpToTheThird() {
        assertEquals(0, ControlRules.staggerDelayMs(0))
        assertEquals(50, ControlRules.staggerDelayMs(1))
        assertEquals(100, ControlRules.staggerDelayMs(2))
        assertEquals(100, ControlRules.staggerDelayMs(9))
        assertEquals(0, ControlRules.staggerDelayMs(-3))
    }

    @Test fun staggerStaysInsideTheLimit() {
        for (index in listOf(Int.MIN_VALUE, -1, 0, 1, 2, 3, 9, 500, Int.MAX_VALUE)) {
            val delay = ControlRules.staggerDelayMs(index)
            assertTrue("row $index waits $delay ms", DesignRules.animationOk(Motion.Move.ms, delay))
        }
    }

    @Test fun everyTouchTargetIsLargeEnoughAndOnTheGrid() {
        assertTrue(ControlRules.TARGET_DP >= 48)
        assertEquals(56, ControlRules.MAIN_BUTTON_DP)
        assertTrue(ControlRules.MAIN_BUTTON_DP >= ControlRules.TARGET_DP)
        assertTrue(DesignRules.onGrid(ControlRules.TARGET_DP))
        assertTrue(DesignRules.onGrid(ControlRules.MAIN_BUTTON_DP))
    }

    @Test fun aPressedButtonShrinksALittle() {
        assertEquals(0.97f, ControlRules.PRESSED_SCALE, 0f)
    }

    @Test fun theSliderReportsEveryRatingFromOneToTen() {
        assertEquals(1, ControlRules.ratingAt(0f))
        assertEquals(10, ControlRules.ratingAt(1f))
        assertEquals(1, ControlRules.ratingAt(0.05f))
        assertEquals(2, ControlRules.ratingAt(0.06f))
        assertEquals(6, ControlRules.ratingAt(0.5f))
        for (rating in 1..10) assertEquals(rating, ControlRules.ratingAt(ControlRules.ratingShare(rating)))
    }

    @Test fun aTouchPastEitherEndOfTheSliderStillCounts() {
        assertEquals(1, ControlRules.ratingAt(-0.4f))
        assertEquals(10, ControlRules.ratingAt(1.7f))
        assertEquals(1, ControlRules.ratingAt(Float.NaN))
    }

    @Test fun noRatingYetSitsAtTheStart() {
        assertEquals(0f, ControlRules.ratingShare(null), 0f)
        assertEquals(0f, ControlRules.ratingShare(1), 0f)
        assertEquals(1f, ControlRules.ratingShare(10), 0f)
        assertEquals(1f, ControlRules.ratingShare(14), 0f)
        assertEquals(0f, ControlRules.ratingShare(-2), 0f)
    }
}
