package app.footyos.data

import android.content.Context
import androidx.room.Room
import app.footyos.calendar.CalendarRepository
import app.footyos.data.local.FootyDatabase
import app.footyos.nutrition.GeminiAnalysis
import app.footyos.nutrition.GeminiKeyStore
import app.footyos.nutrition.NutritionDependencies
import app.footyos.photos.MealPhotos
import app.footyos.reminders.ReminderScheduler

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    private val database = Room.databaseBuilder(
        appContext,
        FootyDatabase::class.java,
        "footyos.db",
    ).addMigrations(app.footyos.data.local.NUTRITION_MIGRATION, app.footyos.data.local.ESTIMATE_MIGRATION, app.footyos.data.local.GEMINI_MIGRATION).build()

    val weightRepository = WeightRepository(database.weightDao())
    val matchRepository = MatchRepository(database.matchDao())
    val settingsRepository = SettingsRepository(appContext)
    val nutrition = GeminiKeyStore(appContext).let { keys ->
        NutritionDependencies(
            repository = NutritionRepository(database.nutritionDao()),
            settings = settingsRepository,
            geminiKeys = keys,
            geminiAnalysis = GeminiAnalysis(database.nutritionDao(), MealPhotos(appContext), keys),
        )
    }
    val trainingRepository = TrainingRepository(database.trainingDao())
    val reminderScheduler = ReminderScheduler(appContext)
    val calendarRepository = CalendarRepository(appContext)
}
