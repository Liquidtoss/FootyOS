package app.footyos.domain

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class WeightTrendTest {
    private val today = LocalDate.of(2026, 12, 26)

    /** [count] weigh-ins ending today, losing [perWeek] kg a week, one every [everyDays] days. */
    private fun losing(perWeek: Double, everyDays: Long, count: Int, end: LocalDate = today) = List(count) {
        val daysAgo = (count - 1 - it) * everyDays
        WeighIn(end.minusDays(daysAgo), 85.0 + perWeek * daysAgo / 7)
    }

    @Test fun weeklyAndDailyWeighInsGiveTheSameLoss() {
        assertEquals(0.6, WeightTrend.weeklyLossKg(losing(0.6, 7, 14), today)!!, 0.001)
        assertEquals(0.6, WeightTrend.weeklyLossKg(losing(0.6, 1, 30), today)!!, 0.001)
    }

    @Test fun needsFourWeighInsOverTwoRecentWeeks() {
        assertNull(WeightTrend.weeklyLossKg(losing(0.6, 7, 3), today))
        assertNull(WeightTrend.weeklyLossKg(losing(0.6, 1, 10), today))
        assertNull(WeightTrend.weeklyLossKg(losing(0.6, 1, 21, end = today.minusDays(15)), today))
        assertNull(WeightTrend.weeklyLossKg(emptyList(), today))
        assertNotNull(WeightTrend.weeklyLossKg(losing(0.6, 1, 14), today))
    }

    @Test fun orderOfEntriesDoesNotMatter() {
        assertEquals(0.6, WeightTrend.weeklyLossKg(losing(0.6, 3, 8).reversed(), today)!!, 0.001)
    }

    @Test fun suggestsAtMostOneHundredCaloriesEitherWay() {
        assertEquals(-100, CalorieAdvice.from(losing(0.0, 1, 21), 0, null, today)!!.change)
        assertEquals(100, CalorieAdvice.from(losing(2.0, 1, 21), 0, null, today)!!.change)
        assertEquals(0, CalorieAdvice.from(losing(0.7, 1, 21), 0, null, today)!!.change)
    }

    @Test fun holdsASecondChangeForAWeek() {
        val flat = losing(0.0, 1, 21)
        val waiting = CalorieAdvice.from(flat, -100, today.minusDays(6), today)!!
        assertEquals(0, waiting.change)
        assertEquals(today.plusDays(1), waiting.nextCheck)
        val ready = CalorieAdvice.from(flat, -100, today.minusDays(7), today)!!
        assertEquals(-100, ready.change)
        assertNull(ready.nextCheck)
    }

    @Test fun neverSuggestsADayBelow1800() {
        // The lowest planned day is 2,000 kcal.
        assertEquals(-50, CalorieAdvice.from(losing(0.0, 1, 21), -150, null, today)!!.change)
        assertEquals(0, CalorieAdvice.from(losing(0.0, 1, 21), -200, null, today)!!.change)
        assertEquals(0, CalorieAdvice.from(losing(0.0, 1, 21), -500, null, today)!!.change)
    }
}
