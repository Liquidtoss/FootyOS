package app.footyos.data

import app.footyos.data.local.WeightDao
import app.footyos.data.local.WeightEntity
import kotlinx.coroutines.flow.Flow

class WeightRepository(private val dao: WeightDao) {
    /** Oldest first. */
    val weights: Flow<List<WeightEntity>> = dao.observeWeights()

    suspend fun saveWeight(value: WeightEntity) = dao.upsertWeight(value)
}
