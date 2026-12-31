package app.footyos.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalTime

class WeekPlanTest {
    @Test fun weekHasSevenDaysFromMonday() {
        assertEquals(DayOfWeek.values().toList(), WeekPlan.days.map { it.day })
    }

    @Test fun onGivesThatDay() {
        DayOfWeek.values().forEach { assertEquals(it, WeekPlan.on(it).day) }
    }

    @Test fun mondayIsUpperBodyAtAnyTime() {
        assertEquals(
            PlanDay(DayOfWeek.MONDAY, SessionKind.Upper, "Upper body", null, "Any time", "training/upper"),
            WeekPlan.on(DayOfWeek.MONDAY),
        )
    }

    @Test fun tuesdayIsTheEveningMatch() {
        assertEquals(
            PlanDay(DayOfWeek.TUESDAY, SessionKind.Match, "11v11 match", LocalTime.of(20, 0), "8–10 pm", "today"),
            WeekPlan.on(DayOfWeek.TUESDAY),
        )
    }

    @Test fun wednesdayIsStrengthAndPowerAtAnyTime() {
        assertEquals(
            PlanDay(DayOfWeek.WEDNESDAY, SessionKind.Power, "Strength and power", null, "Any time", "training/power"),
            WeekPlan.on(DayOfWeek.WEDNESDAY),
        )
    }

    @Test fun thursdayIsTheBallSessionAtEight() {
        val thursday = WeekPlan.on(DayOfWeek.THURSDAY)
        assertEquals(SessionKind.Ball, thursday.kind)
        assertEquals("Winger session", thursday.title)
        assertEquals(LocalTime.of(20, 0), thursday.start)
        assertEquals("8 pm", thursday.timeText)
        assertEquals("soccer", thursday.link)
    }

    @Test fun fridayIsRestWithAWalk() {
        val friday = WeekPlan.on(DayOfWeek.FRIDAY)
        assertEquals(SessionKind.Rest, friday.kind)
        assertEquals("Walk and mobility", friday.title)
        assertNull(friday.start)
        assertEquals("30–60 min, any time", friday.timeText)
        assertEquals("today", friday.link)
    }

    @Test fun weekendDaysAreMorningMatches() {
        listOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY).forEach { day ->
            assertEquals(
                PlanDay(day, SessionKind.Match, "11v11 match", LocalTime.of(7, 0), "7–9 am", "today"),
                WeekPlan.on(day),
            )
        }
    }

    @Test fun daysThatShareAPageNameTheirSessionInTheLink() {
        // Every link starts with its page, as the links of earlier versions did.
        assertEquals(
            listOf("training", "today", "training", "soccer", "today", "today", "today"),
            WeekPlan.days.map { it.link.substringBefore('/') },
        )
        val gym = WeekPlan.days.filter { it.link.startsWith("training") }
        assertEquals(gym.size, gym.map { it.link }.toSet().size)
        gym.forEach { assertEquals(it.kind.name.lowercase(), it.link.substringAfter('/')) }
    }

    @Test fun onlyBallAndMatchDaysHaveAStart() {
        WeekPlan.days.forEach { assertEquals(it.kind in setOf(SessionKind.Ball, SessionKind.Match), it.start != null) }
    }

    @Test fun nextSessionAfterFridayIsSaturdaysMatch() {
        assertEquals(WeekPlan.on(DayOfWeek.SATURDAY), WeekPlan.nextSession(DayOfWeek.FRIDAY))
    }

    @Test fun nextSessionAfterSundayWrapsToMonday() {
        assertEquals(WeekPlan.on(DayOfWeek.MONDAY), WeekPlan.nextSession(DayOfWeek.SUNDAY))
    }

    @Test fun nextSessionSkipsTheRestDay() {
        assertEquals(WeekPlan.on(DayOfWeek.SATURDAY), WeekPlan.nextSession(DayOfWeek.THURSDAY))
    }

    @Test fun nextSessionIsNeverTheSameDayOrRest() {
        DayOfWeek.values().forEach { day ->
            val next = WeekPlan.nextSession(day)
            assertNotEquals(day, next.day)
            assertNotEquals(SessionKind.Rest, next.kind)
        }
    }
}
