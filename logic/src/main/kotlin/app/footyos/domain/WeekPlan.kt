package app.footyos.domain

import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.LocalTime

enum class SessionKind { Upper, Power, Ball, Match, Rest }

/**
 * One day of the fixed week. `start` is null when the session has no set hour, and `link` is the
 * page it opens. The two gym days share a page, so their links also name the session.
 */
data class PlanDay(
    val day: DayOfWeek,
    val kind: SessionKind,
    val title: String,
    val start: LocalTime?,
    val timeText: String,
    val link: String,
)

/** The one place that knows what happens on which day. Screens and reminders read it and keep no copy. */
object WeekPlan {
    private val evening = LocalTime.of(20, 0)
    private val morning = LocalTime.of(7, 0)

    /** Monday first. */
    val days: List<PlanDay> = listOf(
        PlanDay(DayOfWeek.MONDAY, SessionKind.Upper, "Upper body", null, "Any time", "training/upper"),
        PlanDay(DayOfWeek.TUESDAY, SessionKind.Match, "11v11 match", evening, "8–10 pm", "today"),
        PlanDay(DayOfWeek.WEDNESDAY, SessionKind.Power, "Strength and power", null, "Any time", "training/power"),
        PlanDay(DayOfWeek.THURSDAY, SessionKind.Ball, "Winger session", evening, "8 pm", "soccer"),
        PlanDay(DayOfWeek.FRIDAY, SessionKind.Rest, "Walk and mobility", null, "30–60 min, any time", "today"),
        PlanDay(DayOfWeek.SATURDAY, SessionKind.Match, "11v11 match", morning, "7–9 am", "today"),
        PlanDay(DayOfWeek.SUNDAY, SessionKind.Match, "11v11 match", morning, "7–9 am", "today"),
    )

    fun on(day: DayOfWeek): PlanDay = days[day.value - 1]

    /** The first later day with something to do. It looks at the six days that follow, so never at `after`. */
    fun nextSession(after: DayOfWeek): PlanDay =
        (1L..6L).map { on(after.plus(it)) }.first { it.kind != SessionKind.Rest }

    /**
     * What comes next for someone who has just [finished] a session at [now]. That is today's
     * own session while its set hour is still ahead, and otherwise the first later day with
     * something to do. A session for any time of its day doesn't count once that day is here,
     * as nothing says it is still to come. It is never [finished] itself, on whichever day
     * that was done.
     */
    fun nextSession(now: LocalDateTime, finished: PlanDay): PlanDay {
        val today = on(now.dayOfWeek)
        val start = today.start
        if (today != finished && today.kind != SessionKind.Rest && start != null && start.isAfter(now.toLocalTime())) return today
        return (1L..6L).map { on(now.dayOfWeek.plus(it)) }.first { it.kind != SessionKind.Rest && it != finished }
    }
}
