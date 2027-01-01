package app.footyos.domain

import java.util.Locale

/** What one row of the week screen says and shows, kept apart from the screen so it can be tested. */
object WeekRows {
    /** The line under a day's title: when the session is, then the day's calorie target, as in "8 pm, 2,450 kcal". */
    fun detail(day: PlanDay, calories: Int): String =
        // A fixed locale, so the thousands mark is a comma on every phone.
        "${day.timeText}, ${String.format(Locale.US, "%,d", calories)} kcal"

    /**
     * Whether a day's reminder switch shows on. A stored day is only a wish while the phone
     * blocks the app's notifications, so the switch then shows off, as nothing would appear.
     */
    fun switchOn(stored: Boolean, allowed: Boolean): Boolean = stored && allowed
}
