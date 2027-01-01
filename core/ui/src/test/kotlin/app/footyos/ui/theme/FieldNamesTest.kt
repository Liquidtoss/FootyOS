package app.footyos.ui.theme

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import app.footyos.domain.FieldDrills
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FieldNamesTest {
    private val inside = Rect(0f, 0f, 400f, 800f)

    private fun sides(dots: List<Offset>, names: List<Size> = dots.map { Size(80f, 16f) }) = nameSides(dots, names, dot = 32f, inside = inside)

    @Test fun aNameGoesBelowItsDotAndCentredOnIt() {
        assertEquals(listOf(NameSide.Below to 160f), sides(listOf(Offset(200f, 300f))))
    }

    @Test fun aNameGoesAboveWhenThePlaceBelowIsTaken() {
        assertEquals(
            listOf(NameSide.Above to 160f, NameSide.Below to 160f),
            sides(listOf(Offset(200f, 300f), Offset(200f, 340f))),
        )
    }

    @Test fun aNameGoesAboveWhenAnEarlierNameLiesBelow() {
        assertEquals(
            listOf(NameSide.Below to 110f, NameSide.Above to 160f),
            sides(listOf(Offset(150f, 300f), Offset(200f, 300f))),
        )
    }

    @Test fun aNameGoesAboveWhenItWouldLeaveTheBottom() {
        assertEquals(listOf(NameSide.Above to 160f), sides(listOf(Offset(200f, 780f))))
    }

    @Test fun aNameStaysBelowWhenNeitherPlaceIsFree() {
        val (first) = sides(listOf(Offset(200f, 300f), Offset(200f, 340f), Offset(200f, 260f)))
        assertEquals(NameSide.Below to 160f, first)
        // At the top edge there is no place above either.
        assertEquals(NameSide.Below to 160f, sides(listOf(Offset(200f, 20f), Offset(200f, 60f))).first())
    }

    @Test fun aNameGoesAboveToLeaveTheOnlyPlaceToALaterOne() {
        // The second has a dot above it, so it needs the place below, which the first would touch.
        assertEquals(
            listOf(NameSide.Above to 90f, NameSide.Below to 160f, NameSide.Above to 160f),
            sides(listOf(Offset(130f, 300f), Offset(200f, 300f), Offset(200f, 260f))),
        )
    }

    @Test fun onlyAWideNameTakesTwoLines() {
        assertEquals("First touch away", nameLines("First touch away", width = 96f))
        assertEquals("First\ntouch away", nameLines("First touch away", width = 192f))
        assertEquals("Switch\nof play", nameLines("Switch of play", width = 165f))
        // There is nowhere to break one word.
        assertEquals("Overlap", nameLines("Overlap", width = 200f))
    }

    @Test fun aNameIsPushedSidewaysToStayInside() {
        assertEquals(
            listOf(NameSide.Below to 0f, NameSide.Below to 320f),
            sides(listOf(Offset(20f, 300f), Offset(390f, 500f))),
        )
        // One that is too wide starts at the left edge, so its first letters can be read.
        assertEquals(listOf(NameSide.Below to 0f), sides(listOf(Offset(200f, 300f)), listOf(Size(500f, 16f))))
    }

    @Test fun aDotOnlyTakesTheRoomOfACircle() {
        // The name's corner lies in the square around the second dot, but not in the dot.
        assertEquals(NameSide.Below, sides(listOf(Offset(200f, 300f), Offset(252f, 344f))).first().first)
        assertEquals(NameSide.Above, sides(listOf(Offset(200f, 300f), Offset(248f, 340f))).first().first)
    }

    @Test fun allElevenNamesStandFreeFromTheLeastMetreUp() {
        for (width in listOf(360f, 412f)) {
            val widest = FieldViews.first(width, edge = 8f, top = 0f).metre
            for (step in 0..20) elevenStandFree(width, LEAST_METRE + (widest - LEAST_METRE) * step / 20, text = 1f)
            elevenStandFree(width, LEAST_METRE, text = 0.85f)
            elevenStandFree(width, LEAST_METRE * 1.3f, text = 1.3f)
        }
    }

    @Test fun allElevenNamesStandFreeWithLargeText() {
        for (width in listOf(360f, 412f)) {
            val widest = FieldViews.first(width, edge = 8f, top = 0f).metre
            for ((text, line) in LINE_HEIGHTS) {
                // The app never draws a metre shorter than this, and a taller screen draws it longer.
                val least = minOf(LEAST_METRE * text, widest)
                for (step in 0..20) elevenStandFree(width, least + (widest - least) * step / 20, text, line)
            }
        }
    }

    @Test fun aSpotSaysItsNameKindAndPlace() {
        assertEquals("Far-post finish, shoot, right side", spotWords(FieldDrills.all.first { it.id == "far_post_finish" }))
        assertEquals("Box-edge shot, shoot, in the middle", spotWords(FieldDrills.all.first { it.id == "box_edge_shot" }))
        assertEquals("Stop and go, dribble, left side", spotWords(FieldDrills.all.first { it.id == "stop_and_go" }))
    }

    /** In dp, with no more room than the field takes at this [metre]. */
    private fun elevenStandFree(width: Float, metre: Float, text: Float, line: Float = 16 * text) {
        val dot = 32f
        val view = FieldViews.whole(width, edge = 8f, room = 0f..0f, least = metre)
        val inside = Rect(8f, 0f, width - 8f, view.top + 107 * view.metre)
        val drills = FieldDrills.all
        val dots = drills.map { view.at(it.start, width) }
        // The patch of grass is 4 dp wider than the letters on both sides, and stands 4 dp off the dot.
        val names = drills.map { drill ->
            val lines = nameLines(drill.name, NAME_WIDTHS.getValue(drill.name) * text).split('\n')
            Size(lines.maxOf(NAME_WIDTHS::getValue) * text + 8, lines.size * line + 8)
        }
        val places = nameSides(dots, names, dot, inside).mapIndexed { index, (side, left) ->
            Rect(Offset(left, side.top(dots[index].y, names[index].height, dot)), names[index])
        }
        places.forEachIndexed { index, place ->
            val name = "${drills[index].name} at ${view.metre} dp a metre, text $text,"
            assertTrue("$name leaves the field's room", place.left >= inside.left && place.right <= inside.right && place.top >= inside.top && place.bottom <= inside.bottom)
            places.drop(index + 1).forEach { assertFalse("$name lies on another name", it.overlaps(place)) }
            dots.forEachIndexed { other, at ->
                val nearest = Offset(at.x.coerceIn(place.left, place.right), at.y.coerceIn(place.top, place.bottom))
                assertTrue("$name lies on ${drills[other].name}", other == index || (at - nearest).getDistance() >= dot / 2)
            }
        }
    }

    private companion object {
        /**
         * How high a line of a name is, in dp, for each size of text. Android enlarges a line of
         * 16 sp less than the letters once text is large: at 200 % it was 29 dp on a screen.
         */
        val LINE_HEIGHTS = mapOf(1f to 16f, 1.3f to 20.8f, 1.5f to 24f, 2f to 29f)

        /** How wide each name, and each half of one that wraps, is in the app's font at 12 sp, semibold, in dp. */
        val NAME_WIDTHS = mapOf(
            "Cut inside" to 58.5f, "Box-edge shot" to 85f, "Far-post finish" to 84.8f, "Body feint" to 59.3f,
            "Stop and go" to 69.7f, "Cruyff turn" to 64.1f, "Cross" to 33.9f, "Switch of play" to 82.3f,
            "Overlap" to 45.7f, "Half turn" to 50.7f, "First touch away" to 96.1f,
            "Box-edge" to 56.8f, "shot" to 25.5f, "Far-post" to 49.9f, "finish" to 32.2f, "Stop" to 26.8f, "and go" to 39.6f,
            "Switch" to 39.6f, "of play" to 39.6f, "First" to 25.8f, "touch away" to 67.2f,
        )
    }
}
