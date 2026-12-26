package app.footyos.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class NumbersTest {
    @Test fun commaAndPointBothMarkDecimals() {
        assertEquals(88.5, decimalText("88,5").toDouble(), 0.0)
        assertEquals(88.5, decimalText("88.5").toDouble(), 0.0)
    }

    @Test fun keepsOnlyDigitsAndTheFirstPoint() {
        assertEquals("88.55", decimalText("88.5,5 kg"))
        assertEquals("88.", decimalText("88,"))
        assertEquals("", decimalText("kg"))
    }
}
