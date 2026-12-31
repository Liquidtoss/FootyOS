package app.footyos.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.util.Locale

class WeekRowsTest {
    @Test fun detailGivesTheSetTimeThenTheCalories() {
        assertEquals("8 pm, 2,450 kcal", WeekRows.detail(WeekPlan.on(DayOfWeek.THURSDAY), 2450))
    }

    @Test fun detailOfADayWithoutASetTime() {
        assertEquals("Any time, 2,200 kcal", WeekRows.detail(WeekPlan.on(DayOfWeek.MONDAY), 2200))
    }

    @Test fun detailKeepsATimeTextThatHasItsOwnComma() {
        assertEquals("30–60 min, any time, 2,000 kcal", WeekRows.detail(WeekPlan.on(DayOfWeek.FRIDAY), 2000))
    }

    @Test fun detailUsesTheCaloriesItIsGiven() {
        // A changed target arrives as the number, so the plan's own figure for the day plays no part.
        assertEquals("7–9 am, 2,350 kcal", WeekRows.detail(WeekPlan.on(DayOfWeek.SATURDAY), 2350))
    }

    @Test fun detailHasNoThousandsMarkBelowAThousand() {
        assertEquals("8 pm, 950 kcal", WeekRows.detail(WeekPlan.on(DayOfWeek.THURSDAY), 950))
    }

    @Test fun detailGroupsWithACommaOnAnyPhone() {
        val phone = Locale.getDefault()
        try {
            Locale.setDefault(Locale.GERMANY)
            assertEquals("8 pm, 2,450 kcal", WeekRows.detail(WeekPlan.on(DayOfWeek.THURSDAY), 2450))
        } finally {
            Locale.setDefault(phone)
        }
    }

    @Test fun everyDayOfTheWeekHasADetail() {
        WeekPlan.days.forEach { day ->
            val calories = PerformancePlan.calories(day.day)
            val detail = WeekRows.detail(day, calories)
            assertTrue(detail, detail.startsWith(day.timeText + ", ") && detail.endsWith(" kcal"))
        }
    }

    @Test fun switchShowsOnWhenStoredAndAllowed() {
        assertTrue(WeekRows.switchOn(stored = true, allowed = true))
    }

    @Test fun switchShowsOffWithoutPermission() {
        assertFalse(WeekRows.switchOn(stored = true, allowed = false))
    }

    @Test fun switchShowsOffWhenTheDayIsNotStored() {
        assertFalse(WeekRows.switchOn(stored = false, allowed = true))
        assertFalse(WeekRows.switchOn(stored = false, allowed = false))
    }
}
