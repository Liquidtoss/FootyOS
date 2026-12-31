package app.footyos.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class AmountTest {
    @Test fun underTargetShowsWhatIsLeft() {
        val amount = Amount(1410, 2450)
        assertEquals(1040, amount.left)
        assertEquals(0, amount.over)
        assertEquals(1410f / 2450f, amount.share, 0.0001f)
        assertEquals("1,040 kcal left", amount.text("kcal"))
    }

    @Test fun overTargetShowsHowFarOver() {
        val amount = Amount(2570, 2450)
        assertEquals(0, amount.left)
        assertEquals(120, amount.over)
        assertEquals(1f, amount.share, 0f)
        assertEquals("120 kcal over", amount.text("kcal"))
    }

    @Test fun exactlyOnTargetHasNothingLeftAndNothingOver() {
        val amount = Amount(140, 140)
        assertEquals(0, amount.left)
        assertEquals(0, amount.over)
        assertEquals(1f, amount.share, 0f)
        assertEquals("0 g left", amount.text("g"))
    }

    @Test fun nothingEatenLeavesTheWholeTarget() {
        val amount = Amount(0, 2200)
        assertEquals(2200, amount.left)
        assertEquals(0f, amount.share, 0f)
        assertEquals("2,200 kcal left", amount.text("kcal"))
    }

    @Test fun withoutATargetTheShareIsZero() {
        assertEquals(0f, Amount(300, 0).share, 0f)
        assertEquals(0f, Amount(0, 0).share, 0f)
        assertEquals(300, Amount(300, 0).over)
        assertEquals("300 kcal over", Amount(300, 0).text("kcal"))
    }

    @Test fun thousandsUseACommaInEveryLocale() {
        val before = Locale.getDefault()
        try {
            Locale.setDefault(Locale.GERMANY)
            assertEquals("1,040 kcal left", Amount(1410, 2450).text("kcal"))
            assertEquals("1,200 kcal over", Amount(3650, 2450).text("kcal"))
        } finally {
            Locale.setDefault(before)
        }
    }
}
