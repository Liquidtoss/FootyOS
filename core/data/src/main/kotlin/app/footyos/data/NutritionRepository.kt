package app.footyos.data

import app.footyos.data.local.MealEntryEntity
import app.footyos.data.local.MealEstimateEntity
import app.footyos.data.local.NutritionDao
import app.footyos.data.local.NutritionDayEntity
import kotlinx.coroutines.flow.Flow

class NutritionRepository(private val dao: NutritionDao) {
    fun meals(date: String): Flow<List<MealEntryEntity>> = dao.observeMeals(date)
    fun dayTotals(date: String): Flow<NutritionDayEntity?> = dao.observeNutrition(date)

    suspend fun saveMeal(meal: MealEntryEntity, offline: MealEstimateEntity?) {
        require(meal.name.isNotBlank())
        require(listOf(meal.calories, meal.proteinGrams, meal.carbsGrams, meal.fatGrams).all { it in 0..10000 })
        dao.saveConfirmedMeal(meal, offline)
    }

    suspend fun deleteMeal(id: String) = dao.deleteMeal(id)
    suspend fun saveDayTotals(value: NutritionDayEntity) = dao.upsertNutrition(value)
}
