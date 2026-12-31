package app.footyos.data

import app.footyos.data.local.MealEntryEntity
import app.footyos.data.local.NutritionDayEntity
import app.footyos.domain.Amount
import app.footyos.domain.Macros
import java.time.LocalDate
import java.time.LocalDateTime
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class FoodTodayTest {
    // A Thursday, whose plan is 2,450 kcal, and the Friday after it, with 2,000.
    private val thursday = LocalDate.of(2026, 12, 31)
    private val friday = thursday.plusDays(1)

    private fun meal(id: String, date: LocalDate, calories: Int, protein: Int, carbs: Int, fat: Int) =
        MealEntryEntity(id, date.toString(), "Meal $id", null, calories, protein, carbs, fat)

    private val oats = meal("oats", thursday, 520, 32, 74, 11)
    private val bowl = meal("bowl", thursday, 690, 58, 78, 15)
    private val skyr = meal("skyr", thursday, 200, 25, 18, 3)

    @Test fun theMealsOfTheDayAreHeldAgainstItsTargets() {
        val day = FoodToday(thursday, UserSettings(), listOf(skyr, bowl, oats))
        assertEquals(Macros(1410, 115, 170, 29), day.eaten)
        assertEquals(Macros(2450, 170, 250, 70), day.target)
        assertEquals("1,040 kcal left", day.food.calories.text("kcal"))
        assertEquals("55 g left", day.food.protein.text("g"))
        assertEquals(80, day.food.carbs.left)
        assertEquals(41, day.food.fat.left)
    }

    @Test fun theOldDayEntryCountsAsEatenUntilItIsCleared() {
        val old = NutritionDayEntity(thursday.toString(), 500, 30, 50, 20, waistCm = 84.0, readiness = 3)
        val day = FoodToday(thursday, UserSettings(), listOf(oats), old)
        assertEquals(Macros(1020, 62, 124, 31), day.eaten)
        assertEquals(Macros(520, 32, 74, 11), day.copy(entered = old.copy(calories = 0, proteinGrams = 0, carbsGrams = 0, fatGrams = 0)).eaten)
    }

    @Test fun theTargetsFollowTheDayOfTheWeekAndTheSettings() {
        val settings = UserSettings(proteinTargetGrams = 180, carbsTargetGrams = 300, fatTargetGrams = 65, calorieOffset = -100)
        assertEquals(Macros(2350, 180, 300, 65), FoodToday(thursday, settings).target)
        assertEquals(Macros(1900, 180, 300, 65), FoodToday(friday, settings).target)
        // No day goes below the plan's floor, whatever offset is stored.
        assertEquals(1800, FoodToday(friday, settings.copy(calorieOffset = -900)).target.calories)
    }

    @Test fun aDayWithNothingLoggedHasEverythingLeft() {
        val day = FoodToday(thursday)
        assertEquals(Macros(0, 0, 0, 0), day.eaten)
        assertEquals(Amount(0, 2450), day.food.calories)
        assertNull(day.entered)
    }

    @Test fun aSavedMealOrAChangedGoalComesThroughAtOnce() = runTest {
        val settings = MutableStateFlow(UserSettings())
        val meals = MutableStateFlow(listOf(oats))
        val seen = mutableListOf<FoodToday>()
        backgroundScope.launch {
            FoodToday.observe(settings, flowOf(thursday), { meals }, { flowOf(null) }).toList(seen)
        }
        runCurrent()
        assertEquals(Amount(520, 2450), seen.last().food.calories)

        meals.value = listOf(bowl, oats)
        runCurrent()
        assertEquals(Amount(1210, 2450), seen.last().food.calories)
        assertEquals(listOf(bowl, oats), seen.last().meals)

        settings.value = UserSettings(proteinTargetGrams = 190)
        runCurrent()
        assertEquals(Amount(90, 190), seen.last().food.protein)
    }

    @Test fun atMidnightTheNewDayStartsWithItsOwnMealsAndTarget() = runTest {
        val dates = MutableStateFlow(thursday)
        val asked = mutableListOf<String>()
        val stored = mapOf(thursday.toString() to listOf(oats, bowl), friday.toString() to emptyList())
        val seen = mutableListOf<FoodToday>()
        backgroundScope.launch {
            FoodToday.observe(flowOf(UserSettings()), dates, { date -> asked += date; flowOf(stored.getValue(date)) }, { flowOf(null) }).toList(seen)
        }
        runCurrent()
        assertEquals(Amount(1210, 2450), seen.last().food.calories)

        dates.value = friday
        runCurrent()
        assertEquals(friday, seen.last().date)
        assertEquals(Amount(0, 2000), seen.last().food.calories)
        assertEquals(listOf(thursday.toString(), friday.toString()), asked)
    }

    @Test fun theSameDateAgainReadsNothingAgain() = runTest {
        var reads = 0
        val day = FoodToday.observe(flowOf(UserSettings()), flowOf(thursday, thursday, thursday), { reads++; flowOf(listOf(oats)) }, { flowOf(null) }).toList()
        assertEquals(1, day.size)
        assertEquals(1, reads)
    }

    @Test fun theDateTurnsAtMidnightAndNotBefore() = runTest {
        // The clock starts ten seconds before Friday and runs with the test's own time.
        val start = LocalDateTime.of(2026, 12, 31, 23, 59, 50)
        val seen = mutableListOf<LocalDate>()
        backgroundScope.launch { FoodToday.days { start.plusNanos(currentTime * 1_000_000) }.toList(seen) }
        runCurrent()
        assertEquals(listOf(thursday), seen)

        advanceTimeBy(9_999)
        runCurrent()
        assertEquals(listOf(thursday), seen)

        advanceTimeBy(1)
        runCurrent()
        assertEquals(listOf(thursday, friday), seen)

        // A whole day of looking again every half minute reports each date once.
        advanceTimeBy(24 * 60 * 60 * 1000L)
        runCurrent()
        assertEquals(listOf(thursday, friday, friday.plusDays(1)), seen)
    }

    @Test fun aClockSetForwardIsNoticedWithinHalfAMinute() = runTest {
        var clock = LocalDateTime.of(2026, 12, 31, 12, 0)
        val seen = mutableListOf<LocalDate>()
        backgroundScope.launch { FoodToday.days { clock }.toList(seen) }
        runCurrent()
        clock = clock.plusDays(1)
        advanceTimeBy(30_000)
        runCurrent()
        assertEquals(listOf(thursday, friday), seen)
    }

    @Test fun theFirstDateIsThereWithoutWaiting() = runTest {
        assertEquals(thursday, FoodToday.days { LocalDateTime.of(2026, 12, 31, 8, 0) }.first())
    }
}
