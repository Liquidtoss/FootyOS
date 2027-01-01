package app.footyos.ui.components

import app.footyos.domain.ExerciseCatalog
import org.junit.Assert.assertEquals
import org.junit.Test

class DemoTest {
    @Test fun everyMovementHasItsOwnClip() {
        val demos = ExerciseCatalog.exercises.map(Demo::of) + listOfNotNull(Demo.bodyFeint, Demo.cutInside, Demo.stopStart, Demo.cruyffTurn, Demo.finish, Demo.firstTouch)
        val clips = demos.flatMap { it.clips }
        assertEquals(clips.size, clips.toSet().size)
    }

    @Test fun everyExerciseHasItsOwnStill() {
        val stills = ExerciseCatalog.exercises.map { Demo.of(it).still }
        assertEquals(emptyList<String>(), ExerciseCatalog.exercises.filter { Demo.of(it).still == null }.map { it.id })
        assertEquals(stills.size, stills.toSet().size)
    }

    @Test fun aMovementOpensOnItsFirstAngle() {
        assertEquals(Demo.cutInside.clip, Demo.cutInside.clips.first())
    }
}
