package app.footyos.data

import app.footyos.data.local.MatchDao
import app.footyos.data.local.MatchEntity
import kotlinx.coroutines.flow.Flow

class MatchRepository(private val dao: MatchDao) {
    val matches: Flow<List<MatchEntity>> = dao.observeMatches()

    suspend fun saveMatch(match: MatchEntity) = dao.insertMatch(match)
}
