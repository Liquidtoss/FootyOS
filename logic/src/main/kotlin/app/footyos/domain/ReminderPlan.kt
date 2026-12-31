package app.footyos.domain

import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.TemporalAdjusters

/** When each day's weekly reminder goes off, and the number its alarm is known by. */
object ReminderPlan {
    private const val LEAD_MINUTES = 30L
    private val noSetTime = LocalTime.of(9, 0)

    /** One code per day. Thursday keeps 400, the code of the single reminder the app had before. */
    fun requestCode(day: DayOfWeek): Int = 396 + day.value

    /** Reads stored day names. A name that isn't exactly a `DayOfWeek` is dropped. */
    fun parseDays(stored: Set<String>): Set<DayOfWeek> =
        DayOfWeek.values().filterTo(mutableSetOf()) { it.name in stored }

    /**
     * The first reminder for [day] that is later than [now]: half an hour before the session starts,
     * or 9 am on a day with no set hour. A reminder due at [now] itself counts as gone.
     */
    fun next(day: DayOfWeek, now: LocalDateTime): LocalDateTime {
        val date = now.toLocalDate().with(TemporalAdjusters.nextOrSame(day))
        val start = WeekPlan.on(day).start
        val thisWeek = if (start != null) date.atTime(start).minusMinutes(LEAD_MINUTES) else date.atTime(noSetTime)
        return if (thisWeek.isAfter(now)) thisWeek else thisWeek.plusWeeks(1)
    }
}
