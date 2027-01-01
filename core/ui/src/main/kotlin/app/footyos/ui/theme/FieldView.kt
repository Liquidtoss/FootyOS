package app.footyos.ui.theme

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.util.lerp
import app.footyos.domain.Place

// A full-size field in metres. A goal stands behind each goal line.
internal const val FIELD_WIDTH = 68f
internal const val FIELD_LENGTH = 105f
internal const val GOAL_DEPTH = 2f

/**
 * How the field lies on a screen, in pixels: [top] is how far down the attacked goal line is,
 * and [metre] how long a metre is drawn. The middle of the field is always the middle of the screen.
 */
data class FieldView(val top: Float, val metre: Float) {
    /** Where [place] lies on a screen that is [width] wide. */
    fun at(place: Place, width: Float): Offset =
        Offset(width / 2 + place.x.toFloat() * metre, top + place.y.toFloat() * metre)
}

/** The ways the field is looked at. Widths, edges and rooms are in pixels. */
object FieldViews {
    /** As wide as the screen allows with [edge] free on both sides, with the goal line at [top]. */
    fun first(width: Float, edge: Float, top: Float): FieldView = FieldView(top, widest(width, edge))

    /**
     * Both goals inside [room], from its top down. A metre is never drawn shorter than [least],
     * so where the room is too low for that the field runs on below it. The width always fits.
     */
    fun whole(width: Float, edge: Float, room: ClosedFloatingPointRange<Float>, least: Float): FieldView {
        val fits = (room.endInclusive - room.start) / (FIELD_LENGTH + 2 * GOAL_DEPTH)
        val metre = minOf(widest(width, edge), maxOf(fits, least))
        return FieldView(room.start + GOAL_DEPTH * metre, metre)
    }

    /** The view at [share] of the way from [a] to [b], where 0 is [a] and 1 is [b]. */
    fun between(a: FieldView, b: FieldView, share: Float): FieldView =
        FieldView(lerp(a.top, b.top, share), lerp(a.metre, b.metre, share))

    private fun widest(width: Float, edge: Float): Float = (width - 2 * edge) / FIELD_WIDTH
}
