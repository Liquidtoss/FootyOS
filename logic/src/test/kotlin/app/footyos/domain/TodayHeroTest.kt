package app.footyos.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek

class TodayHeroTest {
    @Test fun ballDayOpensTheSessionAndDrawsTheCutInside() {
        assertEquals(
            TodayHero("Winger session, 8 pm", "Open session", SessionKind.Ball, KeyMove.CutInside),
            TodayHero.on(DayOfWeek.THURSDAY),
        )
    }

    @Test fun gymDaysOpenTheirSessionWithoutATimeOrARun() {
        assertEquals(TodayHero("Strength and power", "Open session", SessionKind.Power, null), TodayHero.on(DayOfWeek.WEDNESDAY))
        assertEquals(TodayHero("Upper body", "Open session", SessionKind.Upper, null), TodayHero.on(DayOfWeek.MONDAY))
    }

    @Test fun matchDayOpensTheMatchReview() {
        assertEquals(TodayHero("11v11 match, 8–10 pm", "Review match", SessionKind.Match, null), TodayHero.on(DayOfWeek.TUESDAY))
    }

    @Test fun weekendMatchesAreNamedWithTheirMorningHours() {
        for (day in listOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)) {
            assertEquals("$day", TodayHero("11v11 match, 7–9 am", "Review match", SessionKind.Match, null), TodayHero.on(day))
        }
    }

    @Test fun restDayLooksAheadToTheNextSession() {
        // Saturday's match is what follows Friday.
        assertEquals(TodayHero("Walk and mobility", "See next session", SessionKind.Match, null), TodayHero.on(DayOfWeek.FRIDAY))
    }

    @Test fun theButtonNeverLeadsToARestDay() {
        DayOfWeek.values().forEach { day -> assertNotEquals("$day", SessionKind.Rest, TodayHero.on(day).target) }
    }

    @Test fun everyDayButARestDayIsAboutItsOwnSession() {
        WeekPlan.days.filter { it.kind != SessionKind.Rest }.forEach { plan ->
            assertEquals("${plan.day}", plan.kind, TodayHero.on(plan.day).target)
        }
    }

    @Test fun onlyTheBallSessionHasARun() {
        WeekPlan.days.forEach { plan ->
            val run = TodayHero.on(plan.day).run
            if (plan.kind == SessionKind.Ball) assertEquals(KeyMove.CutInside, run) else assertNull("${plan.day}", run)
        }
    }

    @Test fun everyTitleStartsWithThePlansOwnName() {
        WeekPlan.days.forEach { plan ->
            val title = TodayHero.on(plan.day).title
            assertTrue("${plan.day}: $title", title.startsWith(plan.title))
            // "Any time" is no hour to announce.
            assertTrue("${plan.day}: $title", plan.start != null || title == plan.title)
        }
    }

    @Test fun theMovesAreTheThreeThePitchCanDraw() {
        assertEquals(listOf("CutInside", "BodyFeint", "StopAndGo"), KeyMove.values().map { it.name })
    }
}
