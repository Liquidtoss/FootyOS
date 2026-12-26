package app.footyos.training

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.footyos.data.TrainingRepository
import app.footyos.data.local.PerformanceTestEntity
import app.footyos.data.local.WorkoutEntryEntity
import java.time.LocalDate
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

internal class TrainingViewModel(private val repository: TrainingRepository) : ViewModel() {
    val workouts = repository.workouts.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    suspend fun saveWorkout(entry: WorkoutEntryEntity) = repository.saveWorkout(entry)

    fun savePerformance(sprint10: Double?, sprint20: Double?, sprint30: Double?, jumpCm: Double?) {
        viewModelScope.launch {
            repository.savePerformanceTest(
                PerformanceTestEntity(
                    date = LocalDate.now().toString(),
                    sprint10 = sprint10,
                    sprint20 = sprint20,
                    sprint30 = sprint30,
                    broadJumpCm = jumpCm,
                ),
            )
        }
    }
}
