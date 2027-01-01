package app.footyos.ui

import app.footyos.domain.SessionKind
import app.footyos.domain.WeekPlan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

/**
 * Which of the two gym sessions the Training page shows. Monday's is Upper and Wednesday's is
 * Power, and the app can stay open, or be kept by the phone, from one to the other.
 */
class GymSessionChoiceTest {
    // 28 December 2026 is a Monday.
    private val monday = LocalDate.of(2026, 12, 28)
    private val tuesday = monday.plusDays(1)
    private val wednesday = monday.plusDays(2)

    // The app was last used on Monday and left on the Today tab. That is still its state on Wednesday.
    private val leftOnMonday = NavState()
    private val mondaysChoice = GymChoice.due(monday)

    @Test fun theSessionDueIsTheDaysOwnOrTheNextOne() {
        assertEquals(GymChoice(SessionKind.Upper, monday), mondaysChoice)
        assertEquals(GymChoice(SessionKind.Power, tuesday), GymChoice.due(tuesday))
        assertEquals(GymChoice(SessionKind.Power, wednesday), GymChoice.due(wednesday))
        assertEquals(SessionKind.Upper, GymChoice.due(wednesday.plusDays(1)).kind)
    }

    @Test fun aTapOnTrainFromAnotherTabOnALaterDayShowsThatDaysSession() {
        val onMonday = leftOnMonday.select(Tab.Train, trainPageOn(DayOfWeek.MONDAY))
        val onWednesday = leftOnMonday.select(Tab.Train, trainPageOn(DayOfWeek.WEDNESDAY))
        val shownOnMonday = mondaysChoice.after(leftOnMonday, onMonday, monday)
        val shownOnWednesday = mondaysChoice.after(leftOnMonday, onWednesday, wednesday)
        assertNotEquals(shownOnMonday, shownOnWednesday)
        assertEquals(SessionKind.Upper, shownOnMonday.kind)
        assertEquals(GymChoice(SessionKind.Power, wednesday), shownOnWednesday)
    }

    @Test fun trainLeftOnShowShowsTheSessionOfTheDayTheAppComesBackOn() {
        // Monday's Upper was on show when the app was left. On Wednesday it is in front again,
        // still running or put together from its saved state, and no tap has led anywhere.
        assertEquals(GymChoice(SessionKind.Power, wednesday), mondaysChoice.returning(wednesday, underWay = false))
        assertEquals(GymChoice(SessionKind.Power, tuesday), mondaysChoice.returning(tuesday, underWay = false))
        // Whichever session was on show, and however it got there.
        assertEquals(SessionKind.Upper, GymChoice(SessionKind.Power, wednesday).returning(wednesday.plusDays(1), underWay = false).kind)
    }

    @Test fun comingBackOnTheSameDayKeepsWhatWasOnShow() {
        assertEquals(mondaysChoice, mondaysChoice.returning(monday, underWay = false))
        // A session picked by hand too: Power on a Monday is still Power after a look at another app.
        val picked = GymChoice(SessionKind.Power, monday)
        assertEquals(picked, picked.returning(monday, underWay = false))
    }

    @Test fun aSessionUnderWayIsKeptWhenTheAppComesBackOnALaterDay() {
        // Started late on Monday and still being done after midnight, or left half done until Wednesday.
        assertEquals(mondaysChoice, mondaysChoice.returning(tuesday, underWay = true))
        assertEquals(mondaysChoice, mondaysChoice.returning(wednesday, underWay = true))
    }

    @Test fun aLinkToTrainingOnALaterDayShowsThatDaysSession() {
        // The link that names no session, as reminders of earlier versions carry it.
        val target = checkNotNull(linkTarget(listOf("training")))
        assertNull(target.gym)
        val opened = leftOnMonday.open(target.page)
        assertEquals(SessionKind.Power, mondaysChoice.after(leftOnMonday, opened, wednesday).kind)
        // The same when Train is already the tab on show, where the link is followed as an entering.
        assertEquals(SessionKind.Power, mondaysChoice.entering(wednesday).kind)
    }

    @Test fun eachGymRemindersLinkNamesItsOwnSession() {
        for (day in listOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY)) {
            val plan = WeekPlan.on(day)
            assertEquals("$day", LinkTarget(Destination.Training, plan.kind), linkTarget(plan.link.split('/')))
        }
        assertNotEquals(linkTarget(WeekPlan.on(DayOfWeek.MONDAY).link.split('/')), linkTarget(WeekPlan.on(DayOfWeek.WEDNESDAY).link.split('/')))
    }

    @Test fun everyDaysLinkLeadsToAPage() {
        val pages = WeekPlan.days.map { checkNotNull(linkTarget(it.link.split('/'))) { it.link }.page }
        assertEquals(
            listOf(Destination.Training, Destination.Today, Destination.Training, Destination.Soccer, Destination.Today, Destination.Today, Destination.Today),
            pages,
        )
    }

    @Test fun aLinkIsReadByItsFirstPartWhateverItsCase() {
        assertEquals(LinkTarget(Destination.Soccer), linkTarget(listOf("Soccer")))
        assertEquals(LinkTarget(Destination.Training, SessionKind.Upper), linkTarget(listOf("TRAINING", "Upper")))
        assertEquals(LinkTarget(Destination.Progress), linkTarget(listOf("progress")))
        assertEquals(LinkTarget(Destination.Schedule), linkTarget(listOf("schedule")))
        assertEquals(LinkTarget(Destination.Nutrition), linkTarget(listOf("nutrition")))
        // A session is only named after "training", and only one of the two the page holds.
        assertEquals(LinkTarget(Destination.Training), linkTarget(listOf("training", "ball")))
        assertEquals(LinkTarget(Destination.Training), linkTarget(listOf("training", "legs")))
        assertEquals(LinkTarget(Destination.Today), linkTarget(listOf("today", "power")))
        assertNull(linkTarget(listOf("match")))
        assertNull(linkTarget(emptyList()))
    }

    @Test fun aSessionPickedByHandStaysForItsDay() {
        // On Monday the switch was put on Power, which is Wednesday's.
        val picked = GymChoice(SessionKind.Power, monday)
        val away = NavState(page = Destination.Nutrition)
        val back = away.select(Tab.Train, trainPageOn(DayOfWeek.MONDAY))
        assertEquals(picked, picked.after(away, back, monday))
        assertEquals(picked, picked.after(leftOnMonday, leftOnMonday.open(Destination.Training), monday))
        assertEquals(picked, picked.entering(monday))
        // The day after, the pick is over, and Train shows what is due then.
        val upperOnTuesday = GymChoice(SessionKind.Upper, monday)
        assertEquals(GymChoice(SessionKind.Power, tuesday), upperOnTuesday.after(away, back, tuesday))
    }

    @Test fun movingAboutInsideTrainLeavesTheChoiceAlone() {
        val picked = GymChoice(SessionKind.Power, monday)
        val gym = NavState(page = Destination.Training)
        val ball = NavState(page = Destination.Soccer)
        // To the ball session and back, the match review over it, and Back from that review.
        assertEquals(picked, picked.after(gym, gym.open(Destination.Soccer), monday))
        assertEquals(picked, picked.after(ball, ball.open(Destination.Training), monday))
        assertEquals(picked, picked.after(ball, ball.open(Destination.Match), monday))
        assertEquals(picked, picked.after(ball.open(Destination.Match), ball, monday))
        // Past midnight too: a session that is open isn't swapped under whoever is doing it.
        assertEquals(picked, picked.after(gym, gym.open(Destination.Schedule), tuesday))
        assertEquals(picked, picked.after(gym.open(Destination.Schedule), gym, tuesday))
    }

    @Test fun leavingTrainLeavesTheChoiceAlone() {
        val picked = GymChoice(SessionKind.Power, monday)
        val gym = NavState(page = Destination.Training)
        assertEquals(picked, picked.after(gym, gym.select(Tab.Food, trainPageOn(DayOfWeek.TUESDAY)), tuesday))
        assertEquals(picked, picked.after(gym, checkNotNull(gym.back()), tuesday))
    }

    @Test fun aTapOnTrainWhileItIsSelectedStartsTheChoiceOver() {
        val picked = GymChoice(SessionKind.Power, monday)
        val gym = NavState(page = Destination.Training)
        val again = gym.select(Tab.Train, trainPageOn(DayOfWeek.MONDAY))
        assertEquals(mondaysChoice, picked.after(gym, again, monday))
    }
}
