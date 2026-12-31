package app.footyos.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDateTime

/**
 * Three things that must hold for what is already there when the app looks again: an alarm
 * that is still on its way, a reminder that was shown days ago, and a match stored before the
 * review had its limits.
 */
class ReminderAndStoredMatchTest {
    // 31 December 2026 is a Thursday, and its reminder is due at 19:30.
    private val setFor = LocalDateTime.of(2026, 12, 31, 19, 30)

    /**
     * The alarms are looked over at every start of the app, and Android may deliver one a few
     * minutes late. Five minutes past its time, Thursday's alarm is still waiting, and looking
     * it over must not move it to next week.
     */
    @Test fun anAlarmStillWaitingShortlyAfterItsTimeKeepsThisWeek() {
        val lookedOverAt = LocalDateTime.of(2026, 12, 31, 19, 35)
        assertEquals(setFor, ReminderPlan.next(DayOfWeek.THURSDAY, lookedOverAt, waiting = setFor))
    }

    /** Once the alarm has gone off nothing waits, and the same five minutes later the next one is a week on. */
    @Test fun anAlarmThatWentOffIsFollowedByNextWeeks() {
        val lookedOverAt = LocalDateTime.of(2026, 12, 31, 19, 35)
        assertEquals(setFor.plusWeeks(1), ReminderPlan.next(DayOfWeek.THURSDAY, lookedOverAt))
    }

    /**
     * A tapped reminder hands the app its link and nothing else. Monday's and Wednesday's are
     * different gym sessions on the same page, so the link has to say which one.
     */
    @Test fun theTwoGymRemindersLeadToDifferentPlaces() {
        val monday = WeekPlan.on(DayOfWeek.MONDAY)
        val wednesday = WeekPlan.on(DayOfWeek.WEDNESDAY)
        assertNotEquals(monday.kind, wednesday.kind)
        assertNotEquals(monday.link, wednesday.link)
    }

    /** A match stored with 130 minutes, more than the review lets in now: one press of minus is one step of five. */
    @Test fun minusOnAStoredLongMatchIsOneStepDown() {
        assertEquals(125, MatchDraft(minutes = 130).minutes(-1).minutes)
    }
}
