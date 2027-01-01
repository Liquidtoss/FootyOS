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

    @Test fun aWaitingAlarmKeepsItsTimeForTwoHours() {
        val due = LocalDateTime.of(2026, 12, 31, 19, 30)
        // At its time, and for as long as Android may hold it back on an idle phone, it is still this week's.
        for (late in listOf(0L, 1L, 5L, 14L, 15L, 16L, 60L, 119L)) {
            assertEquals("$late min late", due, ReminderPlan.next(DayOfWeek.THURSDAY, due.plusMinutes(late), waiting = due))
        }
        // After that it is taken for lost, and the next one is set.
        for (late in listOf(120L, 121L, 180L, 24 * 60L)) {
            assertEquals("$late min late", due.plusWeeks(1), ReminderPlan.next(DayOfWeek.THURSDAY, due.plusMinutes(late), waiting = due))
        }
    }

    @Test fun aMorningAlarmStillHeldWhenTheAppStartsIsNotPutOffAWeek() {
        // Saturday's match starts at 07:00, so its reminder is due at 06:30. The phone lay idle all
        // night and Android still holds the alarm when the app's process starts at 06:50.
        val due = LocalDateTime.of(2027, 1, 2, 6, 30)
        assertEquals(due, ReminderPlan.next(DayOfWeek.SATURDAY, due.plusMinutes(20), waiting = due))
        // Once it has gone off nothing waits, and the same look finds next week's.
        assertEquals(due.plusWeeks(1), ReminderPlan.next(DayOfWeek.SATURDAY, due.plusMinutes(20)))
    }

    @Test fun aWaitingAlarmAheadOfNowChangesNothing() {
        val due = LocalDateTime.of(2026, 12, 31, 19, 30)
        assertEquals(due, ReminderPlan.next(DayOfWeek.THURSDAY, thursdayMorning, waiting = due))
        // One set for next week stays next week's after this week's has gone off.
        assertEquals(due.plusWeeks(1), ReminderPlan.next(DayOfWeek.THURSDAY, due.plusMinutes(5), waiting = due.plusWeeks(1)))
    }

    @Test fun onlyAnAlarmSetForTheDaysOwnReminderIsKept() {
        val due = LocalDateTime.of(2026, 12, 31, 19, 30)
        val now = due.plusMinutes(5)
        // Set under another clock or time zone, the alarm sits at some other minute or on another day.
        assertEquals(due.plusWeeks(1), ReminderPlan.next(DayOfWeek.THURSDAY, now, waiting = due.minusMinutes(3)))
        assertEquals(due.plusWeeks(1), ReminderPlan.next(DayOfWeek.THURSDAY, now, waiting = due.minusHours(1)))
        assertEquals(LocalDateTime.of(2027, 1, 1, 9, 0), ReminderPlan.next(DayOfWeek.FRIDAY, now, waiting = due))
        // Last week's alarm, a week late, is not on its way any more.
        assertEquals(due.plusWeeks(1), ReminderPlan.next(DayOfWeek.THURSDAY, now, waiting = due.minusWeeks(1)))
    }

    @Test fun withoutAWaitingAlarmNothingIsEverSetForThePast() {
        // The alarm that just went off must be followed by a later one, or it would go off again at once.
        DayOfWeek.values().forEach { day ->
            (0L until 7 * 24 * 4).map { thursdayMorning.plusMinutes(it * 15 + 1) }.forEach { now ->
                assertTrue("$day from $now", ReminderPlan.next(day, now).isAfter(now))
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
