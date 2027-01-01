package app.footyos.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface MatchDao {
    @Query("SELECT * FROM matches ORDER BY date DESC, id DESC")
    fun observeMatches(): Flow<List<MatchEntity>>

    @Query("SELECT * FROM matches WHERE id = :id")
    suspend fun match(id: Long): MatchEntity?

    /**
     * Writes [value] over the row with its id. Without such a row it is added, and with id 0
     * the database picks the id. Gives the new row's id, or -1 when a row was written over.
     */
    @Upsert
    suspend fun upsertMatch(value: MatchEntity): Long
}
