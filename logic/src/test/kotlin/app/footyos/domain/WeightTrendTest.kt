package app.footyos.domain

import org.junit.Assert.*
import org.junit.Test

class WeightTrendTest {
    @Test fun needsFourOlderWeighInsBeforeComparing() {
        assertNull(WeightTrend.from(List(10) { 85.0 }))
        assertNotNull(WeightTrend.from(List(11) { 85.0 }))
    }

    @Test fun suggestsLessFoodWhenWeightHolds() {
        val trend = WeightTrend.from(List(14) { 85.0 })!!
        assertEquals(0.0, trend.weeklyLossKg, 0.0001)
        assertEquals(-150, trend.calorieAdjustment)
    }

    @Test fun suggestsMoreFoodWhenWeightFallsTooFast() {
        val trend = WeightTrend.from(List(7) { 90.0 } + List(7) { 88.0 })!!
        assertEquals(2.0, trend.weeklyLossKg, 0.0001)
        assertEquals(150, trend.calorieAdjustment)
    }
}
