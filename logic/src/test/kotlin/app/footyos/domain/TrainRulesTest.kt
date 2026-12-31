package app.footyos.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.util.Locale

class TrainRulesTest {
    @Test fun trainOpensOnTodaysSession() {
        assertEquals(SessionKind.Upper, TrainRules.opensOn(DayOfWeek.MONDAY))
        assertEquals(SessionKind.Power, TrainRules.opensOn(DayOfWeek.WEDNESDAY))
        assertEquals(SessionKind.Ball, TrainRules.opensOn(DayOfWeek.THURSDAY))
    }

    @Test fun trainOpensOnTheNextSessionOnAMatchDay() {
        // Tuesday's match is followed by Wednesday's gym session.
        assertEquals(SessionKind.Power, TrainRules.opensOn(DayOfWeek.TUESDAY))
        // After the weekend's matches the week starts again with Monday's.
        assertEquals(SessionKind.Upper, TrainRules.opensOn(DayOfWeek.SATURDAY))
        assertEquals(SessionKind.Upper, TrainRules.opensOn(DayOfWeek.SUNDAY))
    }

    @Test fun trainOpensOnTheNextSessionOnARestDay() {
        assertEquals(SessionKind.Upper, TrainRules.opensOn(DayOfWeek.FRIDAY))
    }

    @Test fun trainNeverOpensOnAMatchOrARestDay() {
        val held = setOf(SessionKind.Upper, SessionKind.Power, SessionKind.Ball)
        DayOfWeek.values().forEach { day -> assertTrue("$day", TrainRules.opensOn(day) in held) }
    }

    @Test fun trainOpensOnTheDaysOwnSessionWheneverItHoldsOne() {
        WeekPlan.days.filter { it.kind != SessionKind.Match && it.kind != SessionKind.Rest }.forEach { plan ->
            assertEquals("${plan.day}", plan.kind, TrainRules.opensOn(plan.day))
        }
    }

    @Test fun lastLoadNamesAWholeNumberOfPoundsWithoutADecimal() {
        assertEquals("last 53 lb", TrainRules.lastLoad(53.0))
    }

    @Test fun lastLoadKeepsAHalfPound() {
        assertEquals("last 44.5 lb", TrainRules.lastLoad(44.5))
    }

    @Test fun lastLoadWithoutALoadSaysSo() {
        assertEquals("no load yet", TrainRules.lastLoad(null))
        assertEquals("no load yet", TrainRules.lastLoad(0.0))
    }

    @Test fun lastLoadTakesNoNumberThatIsNotALoad() {
        assertEquals("no load yet", TrainRules.lastLoad(-5.0))
        assertEquals("no load yet", TrainRules.lastLoad(Double.NaN))
        assertEquals("no load yet", TrainRules.lastLoad(Double.POSITIVE_INFINITY))
    }

    @Test fun lastLoadWritesAPointOnAnyPhone() {
        val phone = Locale.getDefault()
        try {
            Locale.setDefault(Locale.GERMANY)
            assertEquals("last 44.5 lb", TrainRules.lastLoad(44.5))
        } finally {
            Locale.setDefault(phone)
        }
    }
}
