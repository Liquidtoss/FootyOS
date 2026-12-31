package app.footyos.domain

import org.junit.Assert.*
import org.junit.Test

class GuidedDrillTest {
    @Test fun repsNeverAutoComplete() {
        val plan = DrillPlan(3)
        var drill = GuidedDrill().start()
        repeat(10) { drill = drill.tick(plan) }
        assertEquals(DrillPhase.Work, drill.phase)
        repeat(300) { drill = drill.tick(plan) }
        assertEquals(0, drill.round)
        assertEquals(DrillPhase.Rest, drill.finishRound(plan).phase)
    }
    @Test fun timedSidesMustBothFinishBeforeNextSet() {
        val plan = DrillPlan(2, 2, 20)
        var drill = GuidedDrill().start()
        repeat(30) { drill = drill.tick(plan) }
        assertEquals(1, drill.round)
        assertEquals(15, drill.remaining)
        repeat(35) { drill = drill.tick(plan) }
        assertEquals(2, drill.round)
        assertEquals(60, drill.remaining)
        repeat(80) { drill = drill.tick(plan) }
        repeat(35) { drill = drill.tick(plan) }
        assertEquals(DrillPhase.Complete, drill.phase)
        assertEquals(4, drill.round)
        assertEquals(drill, drill.tick(plan))
    }
    @Test fun floorPressWorksOneSideAtATime() {
        assertEquals(DrillPlan(3, 2), ExerciseCatalog.byId("floor_press")!!.drillPlan())
    }
    @Test fun everyCatalogPrescriptionHasAPlan() {
        ExerciseCatalog.exercises.forEach { assertTrue(it.drillPlan().sets in 2..4) }
        assertEquals(DrillPlan(3, 2, 40), ExerciseCatalog.byId("suitcase_carry")!!.drillPlan())
        assertEquals(DrillPlan(2, 2, 20), ExerciseCatalog.byId("copenhagen")!!.drillPlan())
    }
    @Test fun addRestAddsFifteenSeconds() {
        val rest = GuidedDrill(DrillPhase.Rest, round = 1, remaining = 60)
        assertEquals(75, rest.addRest().remaining)
        assertEquals(rest.copy(remaining = 75), rest.addRest())
        assertEquals(90, rest.addRest(30).remaining)
        assertEquals(90, rest.addRest().addRest().remaining)
    }
    @Test fun addRestOutsideRestChangesNothing() {
        for (phase in DrillPhase.entries.filter { it != DrillPhase.Rest }) {
            val drill = GuidedDrill(phase, round = 1, remaining = 60)
            assertEquals(phase.name, drill, drill.addRest())
        }
    }
    @Test fun skipRestStartsTheWaitingRoundAtOnce() {
        val rest = GuidedDrill(DrillPhase.Rest, round = 2, remaining = 42)
        assertEquals(GuidedDrill(DrillPhase.Work, round = 2, remaining = 0), rest.skipRest(DrillPlan(4)))
        // A timed round gets its full time, whatever was left of the rest.
        assertEquals(GuidedDrill(DrillPhase.Work, round = 2, remaining = 20), rest.skipRest(DrillPlan(2, 2, 20)))
    }
    @Test fun skipRestOutsideRestChangesNothing() {
        val plan = DrillPlan(3, 2, 40)
        for (phase in DrillPhase.entries.filter { it != DrillPhase.Rest }) {
            val drill = GuidedDrill(phase, round = 1, remaining = 5)
            assertEquals(phase.name, drill, drill.skipRest(plan))
        }
    }
    @Test fun aRestThatRunsOutStartsTheNextSetByItself() {
        val plan = DrillPlan(4)
        var drill = GuidedDrill(DrillPhase.Work).finishRound(plan).addRest()
        repeat(74) { drill = drill.tick(plan) }
        assertEquals(GuidedDrill(DrillPhase.Rest, round = 1, remaining = 1), drill)
        assertEquals(GuidedDrill(DrillPhase.Work, round = 1, remaining = 0), drill.tick(plan))
    }
    @Test fun setsDoneCountsWholeSets() {
        val plain = DrillPlan(4)
        val afterTwo = GuidedDrill(DrillPhase.Work).finishRound(plain).skipRest(plain).finishRound(plain)
        assertEquals(2, afterTwo.setsDone(plain))
        val sided = DrillPlan(3, sides = 2)
        var drill = GuidedDrill(DrillPhase.Work)
        assertEquals(0, drill.setsDone(sided))
        repeat(3) { drill = drill.finishRound(sided).skipRest(sided) }
        assertEquals(3, drill.round)
        assertEquals(1, drill.setsDone(sided))
        repeat(3) { drill = drill.finishRound(sided).skipRest(sided) }
        assertEquals(DrillPhase.Complete, drill.phase)
        assertEquals(3, drill.setsDone(sided))
    }
}
