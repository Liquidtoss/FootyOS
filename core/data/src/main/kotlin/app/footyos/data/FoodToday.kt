package app.footyos.data

import app.footyos.data.local.MealEntryEntity
import app.footyos.data.local.NutritionDayEntity
import app.footyos.domain.DayFood
import app.footyos.domain.Macros
import app.footyos.domain.PerformancePlan
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow

/**
 * What is eaten today against today's targets. Every screen that shows food numbers reads this,
 * so they can't disagree. [meals] are the day's meals, the newest first. [entered] is the older
 * one-entry-a-day total, which counts as eaten until the user clears it.
 */
data class FoodToday(
    val date: LocalDate,
    val settings: UserSettings = UserSettings(),
    val meals: List<MealEntryEntity> = emptyList(),
    val entered: NutritionDayEntity? = null,
) {
    /** The calories of this day of the week, and the three macro goals the user set. */
    val target: Macros = Macros(
        calories = PerformancePlan.calories(date.dayOfWeek, settings.calorieOffset),
        protein = settings.proteinTargetGrams,
        carbs = settings.carbsTargetGrams,
        fat = settings.fatTargetGrams,
    )

    val eaten: Macros = Macros.sum(meals.map { it.macros() } + listOfNotNull(entered?.macros()))

    val food: DayFood = DayFood.of(eaten, target)

    companion object {
        /** Follows the settings and the meals, and moves on to the new day's meals and target at midnight. */
        fun observe(settings: SettingsRepository, nutrition: NutritionRepository, dates: Flow<LocalDate> = days()): Flow<FoodToday> =
            observe(settings.settings, dates, nutrition::meals, nutrition::dayTotals)

        @OptIn(ExperimentalCoroutinesApi::class)
        internal fun observe(
            settings: Flow<UserSettings>,
            dates: Flow<LocalDate>,
            meals: (date: String) -> Flow<List<MealEntryEntity>>,
            entered: (date: String) -> Flow<NutritionDayEntity?>,
        ): Flow<FoodToday> = dates.distinctUntilChanged().flatMapLatest { date ->
            val day = date.toString()
            combine(settings, meals(day), entered(day)) { saved, eaten, old -> FoodToday(date, saved, eaten, old) }
        }

        /**
         * Today's date, and each new date as it begins. It looks again at midnight, and every
         * half minute besides, because the phone's clock and time zone can be changed under it.
         */
        fun days(now: () -> LocalDateTime = LocalDateTime::now): Flow<LocalDate> = flow {
            while (true) {
                val moment = now()
                emit(moment.toLocalDate())
                val untilMidnight = Duration.between(moment, moment.toLocalDate().plusDays(1).atStartOfDay()).toMillis()
                delay(untilMidnight.coerceIn(1, RECHECK_MS))
            }
        }.distinctUntilChanged()

        private const val RECHECK_MS = 30_000L
    }
}

fun MealEntryEntity.macros(): Macros = Macros(calories, proteinGrams, carbsGrams, fatGrams)

/** The totals of the older one-entry-a-day record. Its waist and readiness are not food. */
fun NutritionDayEntity.macros(): Macros = Macros(calories, proteinGrams, carbsGrams, fatGrams)
