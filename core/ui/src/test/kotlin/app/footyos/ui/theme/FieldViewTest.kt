package app.footyos.ui.theme

import androidx.compose.ui.geometry.Offset
import app.footyos.domain.Place
import org.junit.Assert.assertEquals
import org.junit.Test

class FieldViewTest {
    @Test fun bothGoalsFitUnderTheChoices() {
        val whole = FieldViews.whole(width = 1080f, edge = 21f, room = 500f..2060f, least = 8f)
        val metre = 1560f / 109
        assertEquals(metre, whole.metre, 0.001f)
        // Each goal is 2 m deep, and both lie inside the room.
        assertEquals(500 + 2 * metre, whole.at(Place(0.0, 0.0), 1080f).y, 0.01f)
        assertEquals(2060 - 2 * metre, whole.at(Place(0.0, 105.0), 1080f).y, 0.01f)
    }

    @Test fun aNarrowRoomIsLimitedByItsWidth() {
        val whole = FieldViews.whole(width = 600f, edge = 21f, room = 500f..2060f, least = 1f)
        assertEquals((600f - 2 * 21f) / 68, whole.metre, 0.001f)
        assertEquals(500 + 2 * whole.metre, whole.top, 0.01f)
        assertEquals(21f, whole.at(Place(-34.0, 0.0), 600f).x, 0.01f)
        assertEquals(579f, whole.at(Place(34.0, 0.0), 600f).x, 0.01f)
    }

    @Test fun theFieldStopsShrinkingAtTheLeast() {
        assertEquals(8f, FieldViews.whole(width = 1080f, edge = 21f, room = 500f..1000f, least = 8f).metre, 0.001f)
        // A phone on its side with large text can have no room left at all.
        assertEquals(8f, FieldViews.whole(width = 1080f, edge = 21f, room = 500f..400f, least = 8f).metre, 0.001f)
    }

    @Test fun theLeastNeverMakesTheFieldWiderThanTheScreen() {
        val whole = FieldViews.whole(width = 600f, edge = 21f, room = 500f..2060f, least = 30f)
        assertEquals((600f - 2 * 21f) / 68, whole.metre, 0.001f)
    }

    @Test fun theFirstViewIsAsWideAsTheScreenAllows() {
        val first = FieldViews.first(width = 1080f, edge = 21f, top = 640f)
        assertEquals(FieldView(top = 640f, metre = (1080f - 2 * 21f) / 68), first)
        assertEquals(Offset(540f, 640f), first.at(Place(0.0, 0.0), 1080f))
    }

    @Test fun betweenRunsFromOneViewToTheOther() {
        val a = FieldView(top = 640.3f, metre = 15.27f)
        val b = FieldView(top = 528.7f, metre = 14.31f)
        assertEquals(a, FieldViews.between(a, b, 0f))
        assertEquals(b, FieldViews.between(a, b, 1f))
        val half = FieldViews.between(a, b, 0.5f)
        assertEquals((640.3f + 528.7f) / 2, half.top, 0.001f)
        assertEquals((15.27f + 14.31f) / 2, half.metre, 0.001f)
    }
}
