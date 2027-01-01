package app.footyos.ui

import app.footyos.domain.SessionKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.DayOfWeek

class NavStateTest {
    @Test fun theAppStartsOnToday() {
        val start = NavState()
        assertEquals(Destination.Today, start.page)
        assertEquals(Destination.Today, start.showing)
        assertEquals(Tab.Today, start.tab)
        assertNull(start.cover)
        assertEquals(0, start.resets)
    }

    @Test fun oldDestinationNamesAreKeptAndMatchIsNew() {
        assertEquals(
            listOf("Today", "Nutrition", "Training", "Soccer", "Progress", "Schedule", "Match"),
            Destination.entries.map { it.name },
        )
        assertEquals(listOf("Today", "Train", "Food", "Progress"), Tab.entries.map { it.name })
    }

    @Test fun soccerLinkOpensBallSessionUnderTrain() {
        val opened = NavState().open(Destination.Soccer)
        assertEquals(Destination.Soccer, opened.page)
        assertEquals(Tab.Train, opened.tab)
        assertNull(opened.cover)
    }

    @Test fun everyPageBelongsToItsTab() {
        assertEquals(Tab.Today, NavState().open(Destination.Today).tab)
        assertEquals(Tab.Train, NavState().open(Destination.Training).tab)
        assertEquals(Tab.Food, NavState().open(Destination.Nutrition).tab)
        assertEquals(Tab.Progress, NavState().open(Destination.Progress).tab)
    }

    @Test fun theWeekOpensOverThePageAndBackClosesIt() {
        val week = NavState().open(Destination.Schedule)
        assertEquals(Destination.Schedule, week.cover)
        assertEquals(Destination.Schedule, week.showing)
        assertEquals(Destination.Today, week.page)
        assertEquals(NavState(), week.back())
    }

    @Test fun theMatchOpensOverThePageItWasOpenedFrom() {
        val match = NavState(page = Destination.Soccer).open(Destination.Match)
        assertEquals(Destination.Match, match.showing)
        assertEquals(Destination.Soccer, match.page)
        assertEquals(Tab.Train, match.tab)
        assertEquals(NavState(page = Destination.Soccer), match.back())
    }

    @Test fun openingAPageClosesACover() {
        val food = NavState().open(Destination.Schedule).open(Destination.Nutrition)
        assertEquals(NavState(page = Destination.Nutrition), food)
        assertEquals(Destination.Nutrition, food.showing)
    }

    @Test fun oneCoverReplacesAnother() {
        val match = NavState(page = Destination.Progress).open(Destination.Schedule).open(Destination.Match)
        assertEquals(NavState(page = Destination.Progress, cover = Destination.Match), match)
        assertEquals(NavState(page = Destination.Progress), match.back())
    }

    @Test fun backGoesToTodayAndThenOutOfTheApp() {
        assertEquals(NavState(), NavState(page = Destination.Progress).back())
        assertNull(NavState().back())
    }

    @Test fun backKeepsTheCountOfResets() {
        assertEquals(NavState(resets = 3), NavState(page = Destination.Soccer, resets = 3).back())
        assertNull(NavState(resets = 3).back())
    }

    @Test fun aTapOnAnotherTabShowsItsFirstPage() {
        val start = NavState()
        assertEquals(NavState(page = Destination.Soccer), start.select(Tab.Train, Destination.Soccer))
        assertEquals(NavState(page = Destination.Training), start.select(Tab.Train, Destination.Training))
        assertEquals(NavState(page = Destination.Nutrition), start.select(Tab.Food, Destination.Soccer))
        assertEquals(NavState(page = Destination.Progress), start.select(Tab.Progress, Destination.Soccer))
        assertEquals(NavState(), NavState(page = Destination.Progress).select(Tab.Today, Destination.Soccer))
    }

    @Test fun aTapOnTheSelectedTabReturnsItToItsFirstPageAndCountsAReset() {
        val again = NavState(page = Destination.Soccer).select(Tab.Train, Destination.Training)
        assertEquals(Destination.Training, again.page)
        assertEquals(1, again.resets)
        assertEquals(NavState(resets = 5), NavState(resets = 4).select(Tab.Today, Destination.Soccer))
    }

    @Test fun aTapOnATabClosesACover() {
        val state = NavState(page = Destination.Nutrition, cover = Destination.Schedule)
        assertEquals(NavState(page = Destination.Progress), state.select(Tab.Progress, Destination.Soccer))
        assertEquals(NavState(page = Destination.Nutrition, resets = 1), state.select(Tab.Food, Destination.Soccer))
    }

    @Test fun trainStartsOnTheDaysOwnSessionOrTheNextOne() {
        assertEquals(Destination.Training, trainPageOn(DayOfWeek.MONDAY))
        // Tuesday is a match, so the next session of the tab is Wednesday's.
        assertEquals(Destination.Training, trainPageOn(DayOfWeek.TUESDAY))
        assertEquals(Destination.Training, trainPageOn(DayOfWeek.WEDNESDAY))
        assertEquals(Destination.Soccer, trainPageOn(DayOfWeek.THURSDAY))
        // From Friday to Sunday the next one is Monday's.
        for (day in listOf(DayOfWeek.FRIDAY, DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)) {
            assertEquals("$day", Destination.Training, trainPageOn(day))
        }
    }

    @Test fun theGymSessionShownIsTheNextOneDue() {
        assertEquals(SessionKind.Upper, firstSession(DayOfWeek.MONDAY, GymKinds).kind)
        assertEquals(SessionKind.Power, firstSession(DayOfWeek.TUESDAY, GymKinds).kind)
        assertEquals(SessionKind.Power, firstSession(DayOfWeek.WEDNESDAY, GymKinds).kind)
        assertEquals(SessionKind.Upper, firstSession(DayOfWeek.THURSDAY, GymKinds).kind)
        assertEquals(SessionKind.Upper, firstSession(DayOfWeek.SUNDAY, GymKinds).kind)
    }

    @Test fun eachSessionOfTheSwitchHasItsDay() {
        assertEquals(
            listOf(DayOfWeek.THURSDAY, DayOfWeek.WEDNESDAY, DayOfWeek.MONDAY),
            TrainKinds.map { firstSession(DayOfWeek.MONDAY, listOf(it)).day },
        )
    }

    @Test fun theTabsLieSideBySideInTheOrderOfTheBar() {
        fun row(side: Int, from: NavState) = generateSequence(from) { it.beside(side, Destination.Soccer) }.map { it.page }.toList()
        val all = listOf(Destination.Today, Destination.Soccer, Destination.Nutrition, Destination.Progress)
        assertEquals(all, row(1, NavState()))
        assertEquals(all.reversed(), row(-1, NavState(page = Destination.Progress)))
        // Both pages of Train have the same tabs beside them, and going on to one isn't a reset.
        assertEquals(NavState(page = Destination.Nutrition, resets = 3), NavState(page = Destination.Training, resets = 3).beside(1, Destination.Soccer))
    }

    @Test fun nothingLiesBesideACover() {
        assertEquals(null, NavState(page = Destination.Nutrition, cover = Destination.Match).beside(1, Destination.Soccer))
    }

    @Test fun aFlickTurnsToTheTabThatWayAndASlowPullToTheNearerOne() {
        // The next tab is on the right, so a finger that moves left brings it.
        assertEquals(true, turns(offset = -50f, velocity = -2000f, side = 1, width = 1000, flick = 1000f))
        assertEquals(false, turns(offset = -900f, velocity = 2000f, side = 1, width = 1000, flick = 1000f))
        assertEquals(false, turns(offset = -400f, velocity = -500f, side = 1, width = 1000, flick = 1000f))
        assertEquals(true, turns(offset = -600f, velocity = 500f, side = 1, width = 1000, flick = 1000f))
        assertEquals(true, turns(offset = 50f, velocity = 2000f, side = -1, width = 1000, flick = 1000f))
        assertEquals(false, turns(offset = 400f, velocity = 0f, side = -1, width = 1000, flick = 1000f))
    }
}
