package app.footyos.ui.theme

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import app.footyos.domain.FieldDrill
import app.footyos.domain.FieldDrills
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DrillViewTest {
    private val drills = FieldDrills.all.flatMap { listOf(it, it.mirrored()) }

    private val FieldDrill.places get() = run + ball + cones + defenders + useful

    private fun drill(id: String) = checkNotNull(FieldDrills.byId(id)) { id }

    @Test fun theWholeDrillLiesAboveThePanel() {
        val width = 1080f
        val most = FieldViews.first(width, edge = 21f, top = 0f).metre
        for (drill in drills) for (room in listOf(63f..1100f, 63f..540f, 63f..200f)) {
            val view = FieldViews.drill(drill, room, most)
            assertTrue("${drill.id} in $room: ${view.metre}", view.metre > 0 && view.metre <= most)
            for (place in drill.places) {
                val at = view.at(place, width)
                assertTrue("${drill.id} $place in $room at $at", at.y in room && at.x in 0f..width)
            }
        }
    }

    @Test fun aDrillIsNeverDrawnLargerThanTheMost() {
        for (drill in drills) assertEquals(drill.id, 15f, FieldViews.drill(drill, 63f..5000f, most = 15f).metre, 0f)
    }

    @Test fun aDrillStandsInTheMiddleOfItsRoomWithThreeMetresAroundIt() {
        // From the goal line to 33 m out.
        val finish = drill("far_post_finish")
        val tight = FieldViews.drill(finish, 100f..490f, most = 50f)
        assertEquals(10f, tight.metre, 0.001f)
        assertEquals(130f, tight.top, 0.001f)
        val wide = FieldViews.drill(finish, 100f..490f, most = 5f)
        assertEquals(295f - 16.5f * 5, wide.top, 0.001f)
    }

    @Test fun aRoomWithNoHeightStillGivesAView() {
        assertEquals(FieldView(top = 90f, metre = 0f), FieldViews.drill(drill("cross"), 100f..80f, most = 15f))
    }

    @Test fun aCurveRunsThroughTheMiddlesFromItsFirstToItsLastCorner() {
        val a = Offset(0f, 0f)
        val b = Offset(10f, 0f)
        val c = Offset(10f, 20f)
        val d = Offset(30f, 20f)
        assertEquals(listOf(a to Offset(10f, 10f), Offset(10f, 10f) to d), bends(listOf(a, b, c, d)).map { it.from to it.to })
        assertEquals(listOf(b, c), bends(listOf(a, b, c, d)).map { it.by })
        assertEquals(listOf(a to c), bends(listOf(a, b, c)).map { it.from to it.to })
        val straight = bends(listOf(a, d)).single()
        assertEquals(Offset(15f, 10f), straight.at(0.5f))
        assertEquals(listOf(a, d), listOf(straight.at(0f), straight.at(1f)))
    }

    @Test fun bothLabelsStandFreeInTheRoomOfAPhone() {
        // In dp: the width of a screen, and the room that the largest panel leaves above itself on it.
        for ((width, room) in listOf(360f to 24f..208f, 412f to 24f..310f)) for ((text, line) in listOf(1f to 20f, 1.3f to 26f, 1.86f to 34f)) {
            val inside = Rect(8f, room.start, width - 8f, room.endInclusive)
            val start = Size(67 * text + 8, line)
            val useful = Size(78 * text + 8, line)
            for (drill in drills) {
                val view = FieldViews.drill(drill, room, FieldViews.first(width, edge = 8f, top = 0f).metre)
                val labels = drillLabels(drill, view, width, start, useful, inside, dot = 8f)
                val name = "${drill.id} ${drill.side} at $width dp, text $text"
                val startAt = Rect(labels.start, start)
                val usefulAt = Rect(labels.useful, useful)
                for (place in listOf(startAt, usefulAt)) {
                    assertTrue("$name leaves the room: $place", place.left >= inside.left && place.right <= inside.right && place.top >= inside.top && place.bottom <= inside.bottom)
                    assertFalse("$name covers the start", place.inflate(8f).contains(view.at(drill.start, width)))
                    assertFalse("$name covers the end of the run", place.contains(view.at(drill.run.last(), width)))
                }
                assertFalse("$name has one label on the other", startAt.overlaps(usefulAt))
            }
        }
    }
}
