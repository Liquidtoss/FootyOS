package app.footyos.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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

    @Test fun aTypedNumberCountsOnlyWithinTheLimits() {
        assertEquals(53.0, ControlRules.typed("53", 0.0, 2000.0, decimal = true)!!, 0.0)
        assertEquals(0.0, ControlRules.typed("0", 0.0, 2000.0, decimal = true)!!, 0.0)
        assertEquals(2000.0, ControlRules.typed("2000", 0.0, 2000.0, decimal = true)!!, 0.0)
        assertNull(ControlRules.typed("2001", 0.0, 2000.0, decimal = true))
        assertNull(ControlRules.typed("2000.5", 0.0, 2000.0, decimal = true))
        // A food goal is any whole gram from 5 to 1000, not only every fifth.
        assertEquals(137.0, ControlRules.typed("137", 5.0, 1000.0, decimal = false)!!, 0.0)
        assertNull(ControlRules.typed("4", 5.0, 1000.0, decimal = false))
        assertNull(ControlRules.typed("1001", 5.0, 1000.0, decimal = false))
    }

    @Test fun aDecimalPartCountsOnlyWhereTheValueHasOne() {
        assertEquals(44.5, ControlRules.typed("44.5", 0.0, 2000.0, decimal = true)!!, 0.0)
        assertEquals(44.5, ControlRules.typed("44,5", 0.0, 2000.0, decimal = true)!!, 0.0)
        assertEquals(44.0, ControlRules.typed("44.", 0.0, 2000.0, decimal = true)!!, 0.0)
        assertEquals(0.5, ControlRules.typed(".5", 0.0, 2000.0, decimal = true)!!, 0.0)
        assertNull(ControlRules.typed("44.5", 0.0, 2000.0, decimal = false))
        assertNull(ControlRules.typed("8.0", 1.0, 1000.0, decimal = false))
    }

    @Test fun whatIsNotAPlainNumberIsNeverTaken() {
        for (text in listOf("", " ", ".", "-5", "+5", "1e3", "NaN", "Infinity", "0x10", "5f", "5 lb", "4.4.5", "12345678901")) {
            assertNull("\"$text\"", ControlRules.typed(text, 0.0, 1.0e12, decimal = true))
            assertNull("\"$text\"", ControlRules.typed(text, 0.0, 1.0e12, decimal = false))
        }
        assertEquals(8.0, ControlRules.typed(" 8 ", 1.0, 1000.0, decimal = false)!!, 0.0)
    }

    @Test fun theFieldOpensOnTheNumberAsItWouldBeTyped() {
        assertEquals("53", ControlRules.typedText(53.0, decimal = true))
        assertEquals("44.5", ControlRules.typedText(44.5, decimal = true))
        assertEquals("0", ControlRules.typedText(0.0, decimal = true))
        assertEquals("2000", ControlRules.typedText(2000.0, decimal = true))
        assertEquals("8", ControlRules.typedText(8.0, decimal = false))
        // What it opens on is taken again as it stands.
        for (value in listOf(0.0, 0.5, 44.5, 53.0, 2000.0)) {
            assertEquals(value, ControlRules.typed(ControlRules.typedText(value, decimal = true), 0.0, 2000.0, decimal = true)!!, 0.0)
        }
        assertTrue(ControlRules.typedText(2000.5, decimal = true).length <= ControlRules.TYPED_MOST)
    }

    @Test fun aHeldButtonRepeatsFasterThanAFingerTaps() {
        assertTrue(ControlRules.REPEAT_MS in 50..150)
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
