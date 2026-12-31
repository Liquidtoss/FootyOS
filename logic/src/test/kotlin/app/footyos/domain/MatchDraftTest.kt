package app.footyos.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MatchDraftTest {
    @Test fun aNewDraftIsAFullMatchWithNothingScoredOrRated() {
        val draft = MatchDraft()
        assertEquals(0, draft.goals)
        assertEquals(0, draft.assists)
        assertEquals(90, draft.minutes)
        assertEquals(emptyMap<MatchSkill, Int>(), draft.ratings)
        assertEquals("", draft.note)
        assertFalse(draft.changed)
    }

    @Test fun untouchedRatingsStayEmpty() {
        val draft = MatchDraft().goals(+1)
        assertNull(draft.rating(MatchSkill.Overall))
        assertEquals("–", draft.ratingText(MatchSkill.Overall))
        // Other edits leave every skill without a rating, not at some middle value.
        val busy = draft.assists(+2).minutes(-3).note("Scan sooner")
        MatchSkill.entries.forEach { skill ->
            assertNull(skill.name, busy.rating(skill))
            assertEquals(skill.name, "–", busy.ratingText(skill))
        }
    }

    @Test fun ratingOneSkillLeavesTheOthersEmpty() {
        val draft = MatchDraft().rate(MatchSkill.Speed, 8)
        assertEquals(8, draft.rating(MatchSkill.Speed))
        assertEquals("8", draft.ratingText(MatchSkill.Speed))
        assertEquals(mapOf(MatchSkill.Speed to 8), draft.ratings)
        assertNull(draft.rating(MatchSkill.Overall))
    }

    @Test fun aRatingIsHeldBetweenOneAndTen() {
        MatchSkill.entries.forEach { skill ->
            assertEquals(skill.name, 10, MatchDraft().rate(skill, 14).rating(skill))
            assertEquals(skill.name, 1, MatchDraft().rate(skill, 0).rating(skill))
            assertEquals(skill.name, 1, MatchDraft().rate(skill, -3).rating(skill))
        }
        assertEquals(1, MatchDraft().rate(MatchSkill.Energy, 1).rating(MatchSkill.Energy))
        assertEquals(10, MatchDraft().rate(MatchSkill.Energy, 10).rating(MatchSkill.Energy))
    }

    @Test fun ratingAgainReplacesTheEarlierValue() {
        val draft = MatchDraft().rate(MatchSkill.Dribbling, 4).rate(MatchSkill.Dribbling, 7)
        assertEquals(7, draft.rating(MatchSkill.Dribbling))
        assertEquals(1, draft.ratings.size)
    }

    @Test fun aStoredRatingOutsideTheRangeIsShownAsItIs() {
        val stored = MatchDraft(ratings = mapOf(MatchSkill.Scanning to 14, MatchSkill.LeftFoot to 0))
        assertEquals(14, stored.rating(MatchSkill.Scanning))
        assertEquals("14", stored.ratingText(MatchSkill.Scanning))
        assertEquals("0", stored.ratingText(MatchSkill.LeftFoot))
        assertFalse(stored.changed)
    }

    @Test fun aStoredRatingOutsideTheRangeIsKeptUntilThatSkillIsRated() {
        val stored = MatchDraft(ratings = mapOf(MatchSkill.Scanning to 14, MatchSkill.LeftFoot to 0))
        val edited = stored.goals(+1).rate(MatchSkill.LeftFoot, 0)
        assertEquals(14, edited.rating(MatchSkill.Scanning))
        assertEquals(1, edited.rating(MatchSkill.LeftFoot))
    }

    @Test fun minutesMoveFiveAtATime() {
        assertEquals(85, MatchDraft().minutes(-1).minutes)
        assertEquals(95, MatchDraft().minutes(+1).minutes)
        assertEquals(60, MatchDraft().minutes(-6).minutes)
    }

    @Test fun minutesStayBetweenNoneAndExtraTime() {
        assertEquals(120, MatchDraft().minutes(+6).minutes)
        assertEquals(120, MatchDraft().minutes(+7).minutes)
        assertEquals(0, MatchDraft().minutes(-18).minutes)
        assertEquals(0, MatchDraft().minutes(-19).minutes)
        assertEquals(120, MatchDraft().minutes(Int.MAX_VALUE).minutes)
        assertEquals(0, MatchDraft().minutes(Int.MIN_VALUE).minutes)
        // From a stored value between two steps, the ends are still reached exactly.
        assertEquals(120, MatchDraft(minutes = 118).minutes(+1).minutes)
        assertEquals(0, MatchDraft(minutes = 3).minutes(-1).minutes)
    }

    @Test fun goalsAndAssistsStayBetweenNoneAndTwenty() {
        assertEquals(1, MatchDraft().goals(+1).goals)
        assertEquals(0, MatchDraft().goals(-1).goals)
        assertEquals(20, MatchDraft().goals(+25).goals)
        assertEquals(20, MatchDraft(goals = 20).goals(+1).goals)
        assertEquals(20, MatchDraft().goals(Int.MAX_VALUE).goals)
        assertEquals(0, MatchDraft(goals = 3).goals(Int.MIN_VALUE).goals)

        assertEquals(2, MatchDraft().assists(+2).assists)
        assertEquals(0, MatchDraft().assists(-1).assists)
        assertEquals(20, MatchDraft().assists(+21).assists)
        assertEquals(20, MatchDraft().assists(Int.MAX_VALUE).assists)
    }

    @Test fun aStoredNumberAboveItsLimitComesDownOneStepAtATime() {
        // Stored by a version without these limits: 125 minutes, and more than twenty goals.
        assertEquals(120, MatchDraft(minutes = 125).minutes(-1).minutes)
        assertEquals(115, MatchDraft(minutes = 125).minutes(-1).minutes(-1).minutes)
        assertEquals(125, MatchDraft(minutes = 130).minutes(-1).minutes)
        assertEquals(23, MatchDraft(goals = 24).goals(-1).goals)
        assertEquals(21, MatchDraft(assists = 22).assists(-1).assists)
        assertEquals(0, MatchDraft(goals = 24).goals(Int.MIN_VALUE).goals)
    }

    @Test fun aStoredNumberAboveItsLimitCannotBeRaised() {
        // Plus neither adds to it nor pulls it down to the limit.
        assertEquals(125, MatchDraft(minutes = 125).minutes(+1).minutes)
        assertEquals(24, MatchDraft(goals = 24).goals(+1).goals)
        assertEquals(22, MatchDraft(assists = 22).assists(Int.MAX_VALUE).assists)
        assertTrue(MatchDraft(minutes = 125).minutes(+1).changed)
    }

    @Test fun aTypedNumberIsHeldWithinTheLimits() {
        assertEquals(87, MatchDraft().minutesTyped(87).minutes)
        assertEquals(120, MatchDraft().minutesTyped(500).minutes)
        assertEquals(0, MatchDraft().minutesTyped(-5).minutes)
        assertEquals(3, MatchDraft().goalsTyped(3).goals)
        assertEquals(20, MatchDraft(goals = 24).goalsTyped(21).goals)
        assertEquals(20, MatchDraft().assistsTyped(99).assists)
        assertTrue(MatchDraft().assistsTyped(0).changed)
    }

    @Test fun goalsAndAssistsAreCountedApart() {
        val draft = MatchDraft().goals(+2).assists(+1)
        assertEquals(2, draft.goals)
        assertEquals(1, draft.assists)
        assertEquals(90, draft.minutes)
    }

    @Test fun theNoteIsKeptAsTyped() {
        assertEquals("Look up sooner ", MatchDraft().note("Look up sooner ").note)
        assertEquals("", MatchDraft().note("first").note("").note)
    }

    @Test fun everyEditMarksTheDraftChanged() {
        val edits: List<(MatchDraft) -> MatchDraft> = listOf(
            { it.goals(+1) },
            { it.assists(+1) },
            { it.minutes(-1) },
            { it.rate(MatchSkill.Overall, 6) },
            { it.note("Scan sooner") },
            // An edit that leaves the numbers where they were is still something the player did.
            { it.goals(-1) },
        )
        edits.forEachIndexed { index, edit -> assertTrue("edit $index", edit(MatchDraft()).changed) }
    }

    @Test fun anEditLeavesTheDraftItStartedFromAlone() {
        val start = MatchDraft()
        start.goals(+1).rate(MatchSkill.Speed, 8)
        assertEquals(MatchDraft(), start)
    }

    @Test fun thereAreSevenThingsToRateWithOverallFirst() {
        assertEquals(
            listOf("Overall", "Energy", "Speed", "FirstTouch", "Scanning", "LeftFoot", "Dribbling"),
            MatchSkill.entries.map { it.name },
        )
    }
}
