package app.footyos.domain

import java.time.DayOfWeek

/** The move a ball session works on, which Today draws on its pitch as a run. */
enum class KeyMove { CutInside, BodyFeint, StopAndGo }

/**
 * What Today leads with: the day's session as the [title], the words on the one main [button],
 * the session that button is about as [target], and the [run] to draw on the pitch. Only a
 * ball session has a run.
 */
data class TodayHero(val title: String, val button: String, val target: SessionKind, val run: KeyMove?) {
    companion object {
        private const val OPEN = "Open session"

        fun on(day: DayOfWeek): TodayHero {
            val plan = WeekPlan.on(day)
            // A session with a set hour is named with it. The gym and the rest day can be done at any time.
            val timed = "${plan.title}, ${plan.timeText}"
            return when (plan.kind) {
                SessionKind.Ball -> TodayHero(timed, OPEN, plan.kind, KeyMove.CutInside)
                SessionKind.Upper, SessionKind.Power -> TodayHero(plan.title, OPEN, plan.kind, null)
                SessionKind.Match -> TodayHero(timed, "Review match", plan.kind, null)
                // Nothing to open on a rest day, so the button looks ahead to the session that comes next.
                SessionKind.Rest -> TodayHero(plan.title, "See next session", WeekPlan.nextSession(day).kind, null)
            }
        }
    }
}
