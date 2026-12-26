package app.footyos.data

import app.footyos.data.local.FootyDao
import app.footyos.data.local.WeightEntity
import kotlinx.coroutines.flow.Flow

class FootyRepository(private val dao: FootyDao) {
    fun observeWeights(): Flow<List<WeightEntity>> = dao.observeWeights()

    suspend fun saveWeight(value: WeightEntity) = dao.upsertWeight(value)
}
