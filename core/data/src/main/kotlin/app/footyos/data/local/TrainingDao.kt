package app.footyos.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface TrainingDao {
    @Query("SELECT * FROM workout_entries ORDER BY date DESC, id DESC")
    fun observeWorkoutEntries(): Flow<List<WorkoutEntryEntity>>

    @Insert
    suspend fun insertWorkoutEntry(value: WorkoutEntryEntity)

    @Query("SELECT * FROM performance_tests ORDER BY date")
    fun observePerformanceTests(): Flow<List<PerformanceTestEntity>>

    @Insert
    suspend fun insertPerformanceTest(value: PerformanceTestEntity)
}
