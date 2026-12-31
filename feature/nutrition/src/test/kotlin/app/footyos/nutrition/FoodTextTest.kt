package app.footyos.nutrition

import app.footyos.domain.Amount
import app.footyos.domain.Macros
import java.time.LocalDate
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class FoodTextTest {
    @Test fun theDayLineNamesTheDayAndWhatIsOnIt() {
        // The week from Monday 28 December 2026.
        val monday = LocalDate.of(2026, 12, 28)
        assertEquals(
            listOf(
                "Monday, upper body day",
                "Tuesday, match day",
                "Wednesday, strength and power day",
                "Thursday, ball session day",
                "Friday, rest day",
                "Saturday, match day",
                "Sunday, match day",
            ),
            (0L..6L).map { FoodText.dayLine(monday.plusDays(it)) },
        )
    }

    @Test fun theDayLineIsEnglishOnEveryPhone() {
        val before = Locale.getDefault()
        try {
            Locale.setDefault(Locale.GERMANY)
            assertEquals("Thursday, ball session day", FoodText.dayLine(LocalDate.of(2026, 12, 31)))
        } finally {
            Locale.setDefault(before)
        }
    }

    @Test fun whatIsLeftSplitsIntoTheNumberAndItsWords() {
        assertEquals("1,040" to "kcal left", FoodText.leftParts(Amount(1410, 2450), "kcal"))
        assertEquals("120" to "kcal over", FoodText.leftParts(Amount(2570, 2450), "kcal"))
        assertEquals("0" to "kcal left", FoodText.leftParts(Amount(2450, 2450), "kcal"))
        val (number, words) = FoodText.leftParts(Amount(700, 12450), "kcal")
        assertEquals(Amount(700, 12450).text("kcal"), "$number $words")
    }

    @Test fun eatenAndTargetGroupTheirThousands() {
        val calories = Amount(1410, 2450)
        assertEquals("1,410 eaten", FoodText.eaten(calories))
        assertEquals("2,450 today", FoodText.target(calories))
        assertEquals("0 eaten", FoodText.eaten(Amount(0, 2000)))
        assertEquals("980", FoodText.grouped(980))
    }

    @Test fun aMealsMacrosReadAsOneLine() {
        assertEquals("32 g protein, 74 g carbs, 11 g fat", FoodText.macros(Macros(520, 32, 74, 11)))
    }
}
