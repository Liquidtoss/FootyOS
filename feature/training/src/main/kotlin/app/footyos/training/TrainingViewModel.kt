package app.footyos.training

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.footyos.data.TrainingRepository
import app.footyos.data.local.PerformanceTestEntity
import app.footyos.data.local.WorkoutEntryEntity
import app.footyos.ui.components.screenState
import java.time.LocalDate
import kotlinx.coroutines.launch

internal class TrainingViewModel(private val repository: TrainingRepository) : ViewModel() {
    val workouts = repository.workouts.screenState(viewModelScope)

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
