package app.footyos.domain

import java.time.DayOfWeek

/** What the Train tab works out before it draws: which session it opens on, and how a row names the last load. */
object TrainRules {
    /** The sessions the tab holds. A match and a rest day have no page there. */
    private val held = setOf(SessionKind.Upper, SessionKind.Power, SessionKind.Ball)

    /** The session of [day] when the tab holds it, else the one of the first later day that it does hold. */
    fun opensOn(day: DayOfWeek): SessionKind =
        (0L..6L).map { WeekPlan.on(day.plus(it)).kind }.first { it in held }

    /**
     * "last 53 lb" for the load an exercise was last done with. Half pounds keep their decimal.
     * An exercise never done with a load says "no load yet".
     */
    fun lastLoad(loadLb: Double?): String =
        if (loadLb == null || !loadLb.isFinite() || loadLb <= 0.0) "no load yet" else "last ${TrainingRecords.number(loadLb)} lb"
}
