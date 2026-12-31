package app.footyos.data

import app.footyos.data.local.MatchDao
import app.footyos.data.local.MatchEntity
import app.footyos.domain.MatchDraft
import app.footyos.domain.MatchSkill
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class MatchRepositoryTest {
    private val stored = MatchEntity(
        id = 7, date = "2026-11-05", minutes = 70, rating = 6, energy = null, speed = 14, firstTouch = 0,
        scanning = 5, weakFoot = 4, dribbling = null, goals = 2, assists = 1, notes = "Scan sooner",
    )

    @Test fun aNewMatchWithNothingRatedStoresEveryRatingEmpty() {
        val match = MatchDraft().goals(+1).toMatch("2026-12-31")
        assertEquals(0L, match.id)
        assertEquals("2026-12-31", match.date)
        assertEquals(1, match.goals)
        assertEquals(90, match.minutes)
        assertEquals(List(7) { null }, match.ratingColumns())
    }

    @Test fun eachSkillIsStoredInItsOwnColumn() {
        val draft = MatchSkill.entries.fold(MatchDraft()) { draft, skill -> draft.rate(skill, skill.ordinal + 2) }
        assertEquals(listOf<Int?>(2, 3, 4, 5, 6, 7, 8), draft.toMatch("2026-12-31").ratingColumns())
    }

    @Test fun aStoredMatchOpensWithItsOwnNumbersAndNothingChanged() {
        val draft = stored.toDraft()
        assertEquals(2, draft.goals)
        assertEquals(1, draft.assists)
        assertEquals(70, draft.minutes)
        assertEquals("Scan sooner", draft.note)
        assertEquals(6, draft.rating(MatchSkill.Overall))
        assertNull(draft.rating(MatchSkill.Energy))
        assertEquals(4, draft.rating(MatchSkill.LeftFoot))
        assertNull(draft.rating(MatchSkill.Dribbling))
        assertFalse(draft.changed)
    }

    @Test fun aStoredMatchSavedUntouchedIsTheSameRow() {
        assertEquals(stored, stored.toDraft().toMatch(stored.date, stored.id))
    }

    @Test fun aStoredRatingOutsideTheRangeIsKeptUnlessItsSliderIsMoved() {
        val edited = stored.toDraft().goals(+1).rate(MatchSkill.FirstTouch, 0)
        val saved = edited.toMatch(stored.date, stored.id)
        assertEquals(14, saved.speed)
        assertEquals(1, saved.firstTouch)
        assertEquals(3, saved.goals)
        assertEquals(7L, saved.id)
        assertEquals("2026-11-05", saved.date)
    }

    @Test fun savingAnOpenedMatchTwiceKeepsOneRow() = runBlocking {
        val dao = FakeDao()
        val repository = MatchRepository(dao)
        val id = repository.saveMatch(MatchDraft().goals(+1).toMatch("2026-12-31"))
        val opened = checkNotNull(repository.match(id))
        assertEquals(id, repository.saveMatch(opened.toDraft().goals(+1).toMatch(opened.date, opened.id)))
        assertEquals(id, repository.saveMatch(opened.toDraft().goals(+2).toMatch(opened.date, opened.id)))
        assertEquals(listOf(3), dao.rows.value.values.map { it.goals })
    }

    @Test fun twoNewMatchesAreTwoRows() = runBlocking {
        val dao = FakeDao()
        val repository = MatchRepository(dao)
        val first = repository.saveMatch(MatchDraft().toMatch("2026-12-24"))
        val second = repository.saveMatch(MatchDraft().toMatch("2026-12-31"))
        assertEquals(listOf(first, second), dao.rows.value.keys.toList())
    }

    @Test fun theMatchOfADayIsTheOneAddedLast() = runBlocking {
        val repository = MatchRepository(FakeDao())
        repository.saveMatch(MatchDraft().toMatch("2026-12-24"))
        repository.saveMatch(MatchDraft().goals(+1).toMatch("2026-12-31"))
        val last = repository.saveMatch(MatchDraft().goals(+2).toMatch("2026-12-31"))
        assertEquals(last, repository.matchOn("2026-12-31")?.id)
        assertNull(repository.matchOn("2026-12-30"))
        assertNull(repository.match(99))
    }

    private fun MatchEntity.ratingColumns() = listOf(rating, energy, speed, firstTouch, scanning, weakFoot, dribbling)

    /** Keeps rows in memory the way the table does: id 0 gets the next free id, any other id is written over. */
    private class FakeDao : MatchDao {
        val rows = MutableStateFlow(emptyMap<Long, MatchEntity>())

        override fun observeMatches(): Flow<List<MatchEntity>> = rows.map { all ->
            all.values.sortedWith(compareByDescending<MatchEntity> { it.date }.thenByDescending { it.id })
        }

        override suspend fun match(id: Long): MatchEntity? = rows.value[id]

        override suspend fun upsertMatch(value: MatchEntity): Long {
            val known = value.id in rows.value
            val id = if (value.id == 0L) (rows.value.keys.maxOrNull() ?: 0L) + 1 else value.id
            rows.value = rows.value + (id to value.copy(id = id))
            return if (known) -1 else id
        }
    }
}
