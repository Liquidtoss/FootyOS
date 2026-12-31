package app.footyos.ui

import app.footyos.domain.PlanDay
import app.footyos.domain.SessionKind
import app.footyos.domain.TrainRules
import app.footyos.domain.WeekPlan
import java.time.DayOfWeek

/** Every screen the app can show. The names are also what a saved state and a link refer to. */
enum class Destination { Today, Nutrition, Training, Soccer, Progress, Schedule, Match }

/** The four entries of the bottom bar. */
enum class Tab { Today, Train, Food, Progress }

/**
 * Where the user is. [page] is the screen of the selected tab. [cover] is a screen lying over
 * it that Back closes. [resets] goes up each time a tab is sent back to its start, so whoever
 * draws the tab knows to forget what it kept.
 */
data class NavState(val page: Destination = Destination.Today, val cover: Destination? = null, val resets: Int = 0) {
    val tab: Tab
        get() = when (page) {
            Destination.Training, Destination.Soccer -> Tab.Train
            Destination.Nutrition -> Tab.Food
            Destination.Progress -> Tab.Progress
            else -> Tab.Today
        }

    /** The screen on top, which is the one to draw. */
    val showing: Destination get() = cover ?: page

    /** Goes to [d]. The week and the match review open over the page, anything else replaces it. */
    fun open(d: Destination): NavState =
        if (d in COVERS) copy(cover = d) else copy(page = d, cover = null)

    /**
     * A tap on [tab] in the bar. It shows the tab's first page, which for Train is [trainPage].
     * A tap on the tab that is already selected also counts as a reset.
     */
    fun select(tab: Tab, trainPage: Destination): NavState {
        val first = when (tab) {
            Tab.Today -> Destination.Today
            Tab.Train -> trainPage
            Tab.Food -> Destination.Nutrition
            Tab.Progress -> Destination.Progress
        }
        return NavState(first, cover = null, resets = if (tab == this.tab) resets + 1 else resets)
    }

    /** What Back leads to: the page under a cover, then Today. Null means there is nothing left but leaving the app. */
    fun back(): NavState? = when {
        cover != null -> copy(cover = null)
        page != Destination.Today -> copy(page = Destination.Today)
        else -> null
    }

    private companion object {
        val COVERS = setOf(Destination.Schedule, Destination.Match)
    }
}

/** The sessions the Train tab holds, in the order of its switch. */
internal val TrainKinds = listOf(SessionKind.Ball, SessionKind.Power, SessionKind.Upper)

/** The two gym sessions, which share the Training page. */
internal val GymKinds = setOf(SessionKind.Power, SessionKind.Upper)

/** The first day from [day] on, [day] included, that holds one of [kinds]. */
internal fun firstSession(day: DayOfWeek, kinds: Collection<SessionKind>): PlanDay =
    (0L..6L).map { WeekPlan.on(day.plus(it)) }.first { it.kind in kinds }

/**
 * The page Today's main button opens for [target], the session it is about, on a day whose own
 * session is [today]. A match is reviewed on its own day only: seen from a rest day it hasn't
 * been played yet, so the button shows the week, which says when it is.
 */
internal fun sessionPage(target: SessionKind, today: SessionKind): Destination = when (target) {
    SessionKind.Ball -> Destination.Soccer
    SessionKind.Upper, SessionKind.Power -> Destination.Training
    SessionKind.Match -> if (today == SessionKind.Match) Destination.Match else Destination.Schedule
    SessionKind.Rest -> Destination.Schedule
}

/** The page the Train tab starts on: the one for the session that [TrainRules.opensOn] names for [day]. */
internal fun trainPageOn(day: DayOfWeek): Destination =
    if (TrainRules.opensOn(day) == SessionKind.Ball) Destination.Soccer else Destination.Training
