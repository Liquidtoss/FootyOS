package app.footyos.ui.components

import app.footyos.domain.ExerciseCatalog
import org.junit.Assert.assertEquals
import org.junit.Test

class DemoTest {
    @Test fun everyMovementHasItsOwnClip() {
        val demos = ExerciseCatalog.exercises.map(Demo::of) + listOf(Demo.bodyFeint, Demo.cutInside, Demo.stopStart)
        assertEquals(demos.size, demos.map { it.clip }.toSet().size)
    }
}
