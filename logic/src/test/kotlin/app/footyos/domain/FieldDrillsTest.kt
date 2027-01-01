package app.footyos.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot

class FieldDrillsTest {
    private val drills = FieldDrills.all

    private fun drill(id: String) = checkNotNull(FieldDrills.byId(id)) { id }

    private val FieldDrill.words get() = steps + inMatch

    @Test fun theElevenDrillsStartWhereTheyShouldInTheOrderOfTheirSkills() {
        assertEquals(
            listOf(
                Triple(Skill.Shoot, "cut_inside" to "Cut inside", Place(-25.0, 33.0)),
                Triple(Skill.Shoot, "box_edge_shot" to "Box-edge shot", Place(0.0, 23.0)),
                Triple(Skill.Shoot, "far_post_finish" to "Far-post finish", Place(23.0, 33.0)),
                Triple(Skill.Dribble, "body_feint" to "Body feint", Place(-12.0, 48.0)),
                Triple(Skill.Dribble, "stop_and_go" to "Stop and go", Place(-26.0, 56.0)),
                Triple(Skill.Dribble, "cruyff_turn" to "Cruyff turn", Place(27.0, 9.0)),
                Triple(Skill.Pass, "cross" to "Cross", Place(26.0, 50.0)),
                Triple(Skill.Pass, "switch_of_play" to "Switch of play", Place(12.0, 64.0)),
                Triple(Skill.Pass, "overlap" to "Overlap", Place(26.0, 80.0)),
                Triple(Skill.Receive, "half_turn" to "Half turn", Place(-7.0, 70.0)),
                Triple(Skill.Receive, "first_touch_away" to "First touch away", Place(-25.0, 83.0)),
            ),
            drills.map { Triple(it.skill, it.id to it.name, it.start) },
        )
    }

    @Test fun everyPlaceIsOnTheField() {
        for (drill in drills) {
            for (place in with(drill) { run + ball + defenders + cones + useful }) {
                assertTrue("${drill.id} $place", place.x in -34.0..34.0 && place.y in 0.0..105.0)
            }
        }
    }

    @Test fun everyDrillHasARunAnAreaAndShortWords() {
        for (drill in drills) {
            assertTrue(drill.id, drill.run.size >= 2)
            assertTrue(drill.id, drill.useful.size >= 3)
            assertTrue(drill.id, drill.steps.size in 1..3)
            for (step in drill.steps) assertTrue("${drill.id}: ${step.text}", step.text.length in 1..90)
            val inMatch = drill.inMatch.text
            assertTrue("${drill.id}: $inMatch", inMatch.length <= 110 && inMatch.indexOf('.') == inMatch.lastIndex)
            assertTrue(drill.id, drill.amount.isNotBlank())
            assertTrue(drill.id, drill.source.startsWith("https://"))
        }
    }

    @Test fun aShotStartsWhereTheRunEndsAndGoesInTheGoal() {
        for (drill in FieldDrills.of(Skill.Shoot)) {
            assertEquals(drill.id, drill.run.last(), drill.ball.first())
            assertEquals(drill.id, 0.0, drill.ball.last().y, 0.0)
            assertTrue(drill.id, drill.ball.last().x in -3.66..3.66)
        }
    }

    @Test fun anyTwoStartsLeaveRoomForAFinger() {
        for (a in drills) for (b in drills) {
            if (a != b) assertTrue("${a.id} ${b.id}", hypot(a.start.x - b.start.x, a.start.y - b.start.y) >= 15.0)
        }
    }

    @Test fun theSideComesFromTheStart() {
        assertEquals(Side.Right, drill("far_post_finish").side)
        assertEquals(Side.Left, drill("far_post_finish").mirrored().side)
        assertEquals(Side.Middle, drill("box_edge_shot").side)
        assertEquals(Side.Middle, drill("half_turn").side)
        fun sideAt(x: Double) = drill("cross").copy(run = listOf(Place(x, 50.0), Place(x, 40.0))).side
        assertEquals(listOf(Side.Left, Side.Middle, Side.Middle, Side.Right), listOf(-9.16, -9.15, 9.15, 9.16).map(::sideAt))
    }

    @Test fun theArrowTurnsClockwiseFromUpTheField() {
        fun arrowTo(x: Double, y: Double) = drill("cross").copy(run = listOf(Place(0.0, 50.0), Place(x, y))).arrowDegrees
        assertEquals(0.0, arrowTo(0.0, 40.0), 1e-9)
        assertEquals(45.0, arrowTo(10.0, 40.0), 1e-9)
        assertEquals(90.0, arrowTo(10.0, 50.0), 1e-9)
        assertEquals(180.0, arrowTo(0.0, 60.0), 1e-9)
    }

    @Test fun wordsNameTheirSideAndTheOtherOneWhenMirrored() {
        val words = Words("Use your {left} foot")
        assertEquals("Use your left foot", words.text)
        assertEquals("Use your right foot", words.mirrored().text)
        assertEquals("From right to left", Words("From {left} to {right}").mirrored().text)
    }

    @Test fun everySideInTheWordsCanBeMirrored() {
        for (drill in drills) {
            for (raw in drill.words.map { it.raw } + drill.name + drill.amount) {
                val outside = raw.replace("{left}", "").replace("{right}", "")
                assertFalse("${drill.id}: $raw", Regex("left|right|[{}]", RegexOption.IGNORE_CASE).containsMatchIn(outside))
            }
        }
    }

    @Test fun mirroringMovesEveryPlaceAndWordToTheOtherSide() {
        for (drill in drills) {
            val mirrored = drill.mirrored()
            fun List<Place>.across() = map { (if (it.x == 0.0) 0.0 else -it.x) to it.y }
            fun List<Place>.pairs() = map { it.x to it.y }
            assertEquals(drill.id, drill.run.across(), mirrored.run.pairs())
            assertEquals(drill.id, drill.ball.across(), mirrored.ball.pairs())
            assertEquals(drill.id, drill.defenders.across(), mirrored.defenders.pairs())
            assertEquals(drill.id, drill.cones.across(), mirrored.cones.pairs())
            assertEquals(drill.id, drill.useful.across(), mirrored.useful.pairs())
            assertEquals(drill.id, drill.words.map { it.mirrored() }, mirrored.words)
        }
    }

    @Test fun mirroringTwiceGivesTheSameDrill() {
        for (drill in drills) {
            assertNotEquals(drill.id, drill, drill.mirrored())
            assertEquals(drill.id, drill, drill.mirrored().mirrored())
        }
    }

    @Test fun anUnknownNameIsNoDrill() {
        assertNull(FieldDrills.byId(null))
        assertNull(FieldDrills.byId("gone"))
        for (drill in drills) assertEquals(drill, FieldDrills.byId(drill.id))
    }

    @Test fun noSkillMeansAllDrills() {
        assertEquals(11, FieldDrills.of(null).size)
        assertEquals(drills, FieldDrills.of(null))
        assertEquals(listOf("half_turn", "first_touch_away"), FieldDrills.of(Skill.Receive).map { it.id })
    }

    @Test fun threeDrillsTeachAMoveOfTheSession() {
        assertEquals(
            mapOf("cut_inside" to KeyMove.CutInside, "body_feint" to KeyMove.BodyFeint, "stop_and_go" to KeyMove.StopAndGo),
            drills.mapNotNull { drill -> drill.move?.let { drill.id to it } }.toMap(),
        )
    }
}
