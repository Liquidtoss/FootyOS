package app.footyos.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDateTime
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

    // ---- What comes next after a session that was just finished ----

    private val power = WeekPlan.on(DayOfWeek.WEDNESDAY)
    private val upper = WeekPlan.on(DayOfWeek.MONDAY)

    /** A moment in the week of Monday 28 December 2026. */
    private fun at(day: DayOfWeek, hour: Int, minute: Int = 0): LocalDateTime =
        LocalDateTime.of(2026, 12, 28, hour, minute).plusDays(day.value - 1L)

    @Test fun todaysSessionIsNextWhileItsHourIsStillAhead() {
        // Wednesday's gym session caught up on at midday on Thursday: the 8 pm session is still to come.
        assertEquals(DayOfWeek.THURSDAY, at(DayOfWeek.THURSDAY, 12, 45).dayOfWeek)
        assertEquals(WeekPlan.on(DayOfWeek.THURSDAY), WeekPlan.nextSession(at(DayOfWeek.THURSDAY, 12, 45), power))
        assertEquals(WeekPlan.on(DayOfWeek.THURSDAY), WeekPlan.nextSession(at(DayOfWeek.THURSDAY, 19, 59), power))
        assertEquals(WeekPlan.on(DayOfWeek.SATURDAY), WeekPlan.nextSession(at(DayOfWeek.SATURDAY, 6, 0), upper))
    }

    @Test fun todaysSessionIsNotNextOnceItsHourHasCome() {
        assertEquals(WeekPlan.on(DayOfWeek.SATURDAY), WeekPlan.nextSession(at(DayOfWeek.THURSDAY, 20, 0), power))
        assertEquals(WeekPlan.on(DayOfWeek.SATURDAY), WeekPlan.nextSession(at(DayOfWeek.THURSDAY, 22, 30), power))
        assertEquals(WeekPlan.on(DayOfWeek.SUNDAY), WeekPlan.nextSession(at(DayOfWeek.SATURDAY, 7, 0), upper))
    }

    @Test fun theSessionJustFinishedIsNeverNext() {
        // Done on its own day: the day after follows.
        assertEquals(WeekPlan.on(DayOfWeek.THURSDAY), WeekPlan.nextSession(at(DayOfWeek.WEDNESDAY, 18, 0), power))
        assertEquals(WeekPlan.on(DayOfWeek.TUESDAY), WeekPlan.nextSession(at(DayOfWeek.MONDAY, 9, 0), upper))
        // Done a day early, after that day's match: tomorrow is the session just finished, so the one after it follows.
        assertEquals(WeekPlan.on(DayOfWeek.THURSDAY), WeekPlan.nextSession(at(DayOfWeek.TUESDAY, 22, 30), power))
        // Today's own timed session, finished before its hour, isn't offered again either.
        val ball = WeekPlan.on(DayOfWeek.THURSDAY)
        assertEquals(WeekPlan.on(DayOfWeek.SATURDAY), WeekPlan.nextSession(at(DayOfWeek.THURSDAY, 18, 0), ball))
    }

    @Test fun aSessionForAnyTimeOfTodayIsNotNext() {
        // Monday's upper body has no hour, so on a Monday nothing says it is still ahead.
        assertEquals(WeekPlan.on(DayOfWeek.TUESDAY), WeekPlan.nextSession(at(DayOfWeek.MONDAY, 7, 0), power))
        // A rest day is never next, with or without an hour.
        assertEquals(WeekPlan.on(DayOfWeek.SATURDAY), WeekPlan.nextSession(at(DayOfWeek.FRIDAY, 7, 0), power))
    }

    @Test fun nextAfterAFinishedSessionIsNeverRestNorThatSession() {
        for (day in DayOfWeek.values()) for (hour in listOf(0, 6, 12, 19, 21)) for (finished in WeekPlan.days) {
            val now = at(day, hour)
            val next = WeekPlan.nextSession(now, finished)
            assertNotEquals("$day $hour h after ${finished.day}", SessionKind.Rest, next.kind)
            assertNotEquals("$day $hour h after ${finished.day}", finished, next)
            // Today's session only with its hour still ahead.
            if (next.day == day) assertEquals(true, next.start?.isAfter(now.toLocalTime()))
        }
    }
}
