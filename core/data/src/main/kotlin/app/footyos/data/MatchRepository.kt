package app.footyos.data

import app.footyos.data.local.MatchDao
import app.footyos.data.local.MatchEntity
import app.footyos.domain.MatchDraft
import app.footyos.domain.MatchSkill
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

class MatchRepository(private val dao: MatchDao) {
    val matches: Flow<List<MatchEntity>> = dao.observeMatches()

    /** The stored match with this id, or null when there is none. */
    suspend fun match(id: Long): MatchEntity? = dao.match(id)

    /** The match stored for [date], written as 2026-12-31. Of several, the one added last. */
    suspend fun matchOn(date: String): MatchEntity? = matches.first().firstOrNull { it.date == date }

    /**
     * Stores [match] and gives back the id of its row. A match that came from storage keeps
     * its row, so saving it again never makes a second one. Only a match with id 0 is new.
     */
    suspend fun saveMatch(match: MatchEntity): Long {
        val added = dao.upsertMatch(match)
        return if (match.id != 0L) match.id else added
    }
}

/** This match as the review screen edits it. Every number is taken over as it is stored. */
fun MatchEntity.toDraft(): MatchDraft = MatchDraft(
    goals = goals,
    assists = assists,
    minutes = minutes,
    ratings = buildMap {
        MatchSkill.entries.forEach { skill -> stored(skill)?.let { put(skill, it) } }
    },
    note = notes,
)

/**
 * What this review holds as a match of [date]. With [id] 0 it is a match that isn't stored
 * yet, and with the id of a stored match it takes that match's place. A skill without a
 * rating is stored empty.
 */
fun MatchDraft.toMatch(date: String, id: Long = 0): MatchEntity = MatchEntity(
    id = id,
    date = date,
    minutes = minutes,
    rating = rating(MatchSkill.Overall),
    energy = rating(MatchSkill.Energy),
    speed = rating(MatchSkill.Speed),
    firstTouch = rating(MatchSkill.FirstTouch),
    scanning = rating(MatchSkill.Scanning),
    weakFoot = rating(MatchSkill.LeftFoot),
    dribbling = rating(MatchSkill.Dribbling),
    goals = goals,
    assists = assists,
    notes = note,
)

private fun MatchEntity.stored(skill: MatchSkill): Int? = when (skill) {
    MatchSkill.Overall -> rating
    MatchSkill.Energy -> energy
    MatchSkill.Speed -> speed
    MatchSkill.FirstTouch -> firstTouch
    MatchSkill.Scanning -> scanning
    // The table's weak foot is what the review screen calls the left foot.
    MatchSkill.LeftFoot -> weakFoot
    MatchSkill.Dribbling -> dribbling
}
