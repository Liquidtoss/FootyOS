package app.footyos.data

import app.footyos.data.local.PerformanceTestEntity
import app.footyos.data.local.TrainingDao
import app.footyos.data.local.WorkoutEntryEntity
import app.footyos.domain.Limits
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

    suspend fun savePerformanceTest(test: PerformanceTestEntity) {
        val sprints = listOfNotNull(test.sprint10, test.sprint20, test.sprint30)
        require(sprints.isNotEmpty() || test.broadJumpCm != null)
        require(sprints.all { it in Limits.sprintSeconds })
        require(test.broadJumpCm == null || test.broadJumpCm in Limits.jumpCm)
        dao.insertPerformanceTest(test)
    }
}
