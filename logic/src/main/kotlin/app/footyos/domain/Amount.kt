package app.footyos.domain

import java.util.Locale

/** How much of a day's target is used, for calories or one macro. */
data class Amount(val eaten: Int, val target: Int) {
    val left: Int get() = maxOf(0, target - eaten)
    val over: Int get() = maxOf(0, eaten - target)

    /** The filled part of a bar. A day without a target shows an empty bar. */
    val share: Float get() = if (target <= 0) 0f else (eaten.toFloat() / target).coerceIn(0f, 1f)

    /** Says what is left, or how far past the target the day is. Exactly on target reads as nothing left. */
    fun text(unit: String): String =
        if (over > 0) "${grouped(over)} $unit over" else "${grouped(left)} $unit left"

    // A fixed locale, so the thousands mark is a comma on every phone.
    private fun grouped(number: Int) = String.format(Locale.US, "%,d", number)
}
