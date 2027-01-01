package app.footyos.domain

import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.TemporalAdjusters

/** When each day's weekly reminder goes off, and the number its alarm is known by. */
object ReminderPlan {
    private const val LEAD_MINUTES = 30L

    /**
     * How long after its time an alarm that hasn't gone off yet still counts as on its way.
     * Android may hold an alarm back for up to an hour while the phone lies idle, and this is
     * twice that, so one it still holds is never taken for lost.
     */
    private const val LATE_MINUTES = 120L
    private val noSetTime = LocalTime.of(9, 0)

    /** One code per day. Thursday keeps 400, the code of the single reminder the app had before. */
    fun requestCode(day: DayOfWeek): Int = 396 + day.value

    /** Reads stored day names. A name that isn't exactly a `DayOfWeek` is dropped. */
    fun parseDays(stored: Set<String>): Set<DayOfWeek> =
        DayOfWeek.values().filterTo(mutableSetOf()) { it.name in stored }

    /**
     * The time [day]'s alarm belongs at, seen from [now]: the first reminder later than [now],
     * half an hour before the session starts or 9 am on a day with no set hour. A reminder due
     * at [now] itself counts as gone.
     *
     * [waiting] is the time an alarm that has not gone off yet was set for, when there is one.
     * Android may hold an alarm back while the phone lies idle, so one whose time passed less
     * than [LATE_MINUTES] ago is still on its way and keeps its time. Leave [waiting] out once
     * the alarm has gone off, or the same reminder would be set a second time.
     */
    fun next(day: DayOfWeek, now: LocalDateTime, waiting: LocalDateTime? = null): LocalDateTime {
        if (waiting != null && isReminder(day, waiting) && !waiting.isAfter(now) && now.isBefore(waiting.plusMinutes(LATE_MINUTES))) return waiting
        val thisWeek = now.toLocalDate().with(TemporalAdjusters.nextOrSame(day)).atTime(timeOn(day))
        return if (thisWeek.isAfter(now)) thisWeek else thisWeek.plusWeeks(1)
    }

    private fun timeOn(day: DayOfWeek): LocalTime = WeekPlan.on(day).start?.minusMinutes(LEAD_MINUTES) ?: noSetTime

    // An alarm set under another clock or time zone no longer falls on the day's reminder, and is not kept.
    private fun isReminder(day: DayOfWeek, at: LocalDateTime) = at.dayOfWeek == day && at.toLocalTime() == timeOn(day)
}
