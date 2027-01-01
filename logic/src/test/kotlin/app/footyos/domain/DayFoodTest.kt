package app.footyos.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class DayFoodTest {
    private val target = Macros(2450, 170, 250, 70)

    @Test fun leftAndOverForEveryMacro() {
        val under = DayFood.of(eaten = Macros(1410, 115, 170, 29), target = target)
        assertEquals("1,040 kcal left", under.calories.text("kcal"))
        assertEquals("55 g left", under.protein.text("g"))
        assertEquals(80, under.carbs.left)
        assertEquals(41, under.fat.left)
        assertEquals(listOf(0, 0, 0, 0), under.all().map { it.over })

        val over = DayFood.of(eaten = Macros(2570, 182, 251, 95), target = target)
        assertEquals("120 kcal over", over.calories.text("kcal"))
        assertEquals("12 g over", over.protein.text("g"))
        assertEquals(1, over.carbs.over)
        assertEquals(25, over.fat.over)
        assertEquals(listOf(0, 0, 0, 0), over.all().map { it.left })
    }

    @Test fun pastTheTargetTheCalorieBarIsFull() {
        val day = DayFood.of(eaten = Macros(2570, 115, 170, 29), target = target)
        assertEquals("120 kcal over", day.calories.text("kcal"))
        assertEquals(1f, day.calories.share, 0f)
        // The macros are judged each by itself: protein is still short.
        assertEquals("55 g left", day.protein.text("g"))
    }

    @Test fun eachAmountKeepsItsOwnEatenAndTarget() {
        val day = DayFood.of(eaten = Macros(1, 2, 3, 4), target = Macros(10, 20, 30, 40))
        assertEquals(DayFood(Amount(1, 10), Amount(2, 20), Amount(3, 30), Amount(4, 40)), day)
    }

    @Test fun aDayWithNothingEatenLeavesEveryTargetWhole() {
        val day = DayFood.of(eaten = Macros.sum(emptyList()), target = target)
        assertEquals(listOf(2450, 170, 250, 70), day.all().map { it.left })
        assertEquals(listOf(0f, 0f, 0f, 0f), day.all().map { it.share })
        assertEquals("2,450 kcal left", day.calories.text("kcal"))
    }

    @Test fun sumAddsEachMacroByItself() {
        val meals = listOf(Macros(520, 32, 74, 11), Macros(690, 58, 78, 15), Macros(200, 25, 18, 3))
        assertEquals(Macros(1410, 115, 170, 29), Macros.sum(meals))
        assertEquals(Macros(0, 0, 0, 0), Macros.sum(emptyList()))
        assertEquals(meals.first(), Macros.sum(meals.take(1)))
    }

    private fun DayFood.all() = listOf(calories, protein, carbs, fat)
}
