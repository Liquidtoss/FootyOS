package app.footyos.data

import android.content.Context
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import app.footyos.domain.CalorieAdvice
import app.footyos.domain.PerformancePlan
import app.footyos.domain.ReminderPlan
import java.time.DayOfWeek
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore("footyos_settings")

data class UserSettings(
    val startingWeightKg: Double = 89.0,
    val targetWeightKg: Double = 67.0,
    val proteinTargetGrams: Int = 170,
    val calorieOffset: Int = 0,
    val carbsTargetGrams: Int = 250,
    val fatTargetGrams: Int = 70,
    val lastCalorieChange: LocalDate? = null,
)

class SettingsRepository(private val context: Context) {
    private object Keys {
        val startWeight = doublePreferencesKey("start_weight")
        val targetWeight = doublePreferencesKey("target_weight")
        val protein = intPreferencesKey("protein_target")
        val carbs = intPreferencesKey("carbs_target")
        val fat = intPreferencesKey("fat_target")
        val calorieOffset = intPreferencesKey("calorie_offset")
        val lastCalorieChange = stringPreferencesKey("last_calorie_change")
        val reminderDays = stringSetPreferencesKey("reminder_days")
    }

    val settings: Flow<UserSettings> = context.dataStore.data.map { values ->
        UserSettings(
            startingWeightKg = values[Keys.startWeight] ?: 89.0,
            targetWeightKg = values[Keys.targetWeight] ?: 67.0,
            proteinTargetGrams = values[Keys.protein] ?: 170,
            calorieOffset = values[Keys.calorieOffset] ?: 0,
            carbsTargetGrams = values[Keys.carbs] ?: 250,
            fatTargetGrams = values[Keys.fat] ?: 70,
            lastCalorieChange = values[Keys.lastCalorieChange]?.let(LocalDate::parse),
        )
    }

    suspend fun updateMacros(protein: Int, carbs: Int, fat: Int) {
        require(protein in 1..1000 && carbs in 1..1000 && fat in 1..1000)
        context.dataStore.edit { it[Keys.protein] = protein; it[Keys.carbs] = carbs; it[Keys.fat] = fat }
    }

    /** Applies a weekly change once. A second tap, or another within the week, changes nothing. */
    suspend fun adjustCalories(change: Int, today: LocalDate) {
        context.dataStore.edit {
            val last = it[Keys.lastCalorieChange]?.let(LocalDate::parse)
            if (last != null && CalorieAdvice.nextChangeAllowed(last).isAfter(today)) return@edit
            val offset = it[Keys.calorieOffset] ?: 0
            it[Keys.calorieOffset] = offset + PerformancePlan.safeChange(change, offset)
            it[Keys.lastCalorieChange] = today.toString()
        }
    }

    /** The days whose weekly reminder is switched on. Empty until a day is stored. The alarms are made from this. */
    val reminderDays: Flow<Set<DayOfWeek>> = context.dataStore.data.map { values ->
        ReminderPlan.parseDays(values[Keys.reminderDays].orEmpty())
    }

    suspend fun setReminderDay(day: DayOfWeek, on: Boolean) {
        context.dataStore.edit {
            val days = ReminderPlan.parseDays(it[Keys.reminderDays].orEmpty())
            it[Keys.reminderDays] = (if (on) days + day else days - day).mapTo(mutableSetOf()) { stored -> stored.name }
        }
    }

    /** Stores [days] only if reminder days were never stored, so a choice the user has made is never replaced. */
    suspend fun startReminderDays(days: Set<DayOfWeek>) {
        context.dataStore.edit {
            if (Keys.reminderDays !in it) it[Keys.reminderDays] = days.mapTo(mutableSetOf()) { stored -> stored.name }
        }
    }
}
