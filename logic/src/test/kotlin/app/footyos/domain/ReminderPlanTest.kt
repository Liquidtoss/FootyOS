package app.footyos.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDateTime

class ReminderPlanTest {
    // 31 December 2026 is a Thursday.
    private val thursdayMorning = LocalDateTime.of(2026, 12, 31, 10, 0)

    @Test fun thursdayKeepsTheOldRequestCode() {
        assertEquals(400, ReminderPlan.requestCode(DayOfWeek.THURSDAY))
    }

    @Test fun everyDayHasItsOwnRequestCode() {
        assertEquals(7, DayOfWeek.values().map(ReminderPlan::requestCode).toSet().size)
    }

    @Test fun thursdayReminderIsHalfAnHourBeforeEight() {
        assertEquals(LocalDateTime.of(2026, 12, 31, 19, 30), ReminderPlan.next(DayOfWeek.THURSDAY, thursdayMorning))
    }

    @Test fun reminderDueRightNowMovesToNextWeek() {
        val due = LocalDateTime.of(2026, 12, 31, 19, 30)
        assertEquals(LocalDateTime.of(2027, 1, 7, 19, 30), ReminderPlan.next(DayOfWeek.THURSDAY, due))
    }

    @Test fun oneMinuteBeforeItIsDueTheReminderIsStillToday() {
        val justBefore = LocalDateTime.of(2026, 12, 31, 19, 29)
        assertEquals(LocalDateTime.of(2026, 12, 31, 19, 30), ReminderPlan.next(DayOfWeek.THURSDAY, justBefore))
    }

    @Test fun dayWithNoSetTimeRemindsAtNine() {
        assertEquals(LocalDateTime.of(2027, 1, 1, 9, 0), ReminderPlan.next(DayOfWeek.FRIDAY, thursdayMorning))
    }

    @Test fun morningMatchRemindsAtHalfPastSix() {
        assertEquals(LocalDateTime.of(2027, 1, 2, 6, 30), ReminderPlan.next(DayOfWeek.SATURDAY, thursdayMorning))
    }

    @Test fun earlierDayOfTheWeekComesRoundNextWeek() {
        assertEquals(LocalDateTime.of(2027, 1, 4, 9, 0), ReminderPlan.next(DayOfWeek.MONDAY, thursdayMorning))
    }

    @Test fun nextIsAlwaysLaterOnTheAskedDayAndWithinAWeek() {
        DayOfWeek.values().forEach { day ->
            (0L until 7 * 24).map(thursdayMorning::plusHours).forEach { now ->
                val next = ReminderPlan.next(day, now)
                assertEquals(day, next.dayOfWeek)
                assertTrue("$day from $now gave $next", next.isAfter(now) && !next.isAfter(now.plusWeeks(1)))
            }
        }
    }

    @Test fun parseDaysDropsNamesThatAreNotDays() {
        assertEquals(setOf(DayOfWeek.THURSDAY), ReminderPlan.parseDays(setOf("THURSDAY", "Funday")))
    }

    @Test fun parseDaysWantsTheExactName() {
        assertEquals(emptySet<DayOfWeek>(), ReminderPlan.parseDays(setOf("thursday", " FRIDAY", "Thu", "")))
    }

    @Test fun parseDaysReadsAFullWeek() {
        val all = DayOfWeek.values().toSet()
        assertEquals(all, ReminderPlan.parseDays(all.map { it.name }.toSet()))
    }
}
