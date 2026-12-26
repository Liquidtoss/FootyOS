package app.footyos.data

import app.footyos.data.local.PerformanceTestEntity
import app.footyos.data.local.TrainingDao
import app.footyos.data.local.WorkoutEntryEntity
import kotlinx.coroutines.flow.Flow

class TrainingRepository(private val dao: TrainingDao) {
    val workouts: Flow<List<WorkoutEntryEntity>> = dao.observeWorkoutEntries()
    val performanceTests: Flow<List<PerformanceTestEntity>> = dao.observePerformanceTests()

    suspend fun saveWorkout(entry: WorkoutEntryEntity) {
        require(entry.sets in 1..100)
        require(entry.loadLb == null || (entry.loadLb.isFinite() && entry.loadLb in 0.0..2000.0))
        require(entry.reps == null || entry.reps in 1..1000)
        require(entry.rpe == null || entry.rpe in 1..10)
        dao.insertWorkoutEntry(entry)
    }

    suspend fun savePerformanceTest(test: PerformanceTestEntity) = dao.insertPerformanceTest(test)
}
