package app.footyos.data

import app.footyos.data.local.WeightDao
import app.footyos.data.local.WeightEntity
import app.footyos.domain.Limits
import kotlinx.coroutines.flow.Flow

class WeightRepository(private val dao: WeightDao) {
    /** Oldest first. */
    val weights: Flow<List<WeightEntity>> = dao.observeWeights()

    suspend fun saveWeight(value: WeightEntity) {
        require(value.kilograms in Limits.weightKg)
        dao.upsertWeight(value)
    }
}
