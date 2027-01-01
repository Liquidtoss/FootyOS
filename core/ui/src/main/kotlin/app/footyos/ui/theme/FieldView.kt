package app.footyos.ui.theme

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.util.lerp
import app.footyos.domain.FieldDrill
import app.footyos.domain.Place

// A full-size field in metres. A goal stands behind each goal line.
internal const val FIELD_WIDTH = 68f
internal const val FIELD_LENGTH = 105f
internal const val GOAL_DEPTH = 2f

/** The field that stays in sight around a drill, in metres. */
private const val AROUND = 3f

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

    /**
     * All of [drill] with a little of the field around it, in the middle of [room] from its top
     * down. A metre is never drawn longer than [most], which has to fit the width.
     */
    fun drill(drill: FieldDrill, room: ClosedFloatingPointRange<Float>, most: Float): FieldView {
        val down = with(drill) { run + ball + cones + defenders + useful }.map { it.y.toFloat() }
        val near = down.min()
        val far = down.max()
        val fits = (room.endInclusive - room.start).coerceAtLeast(0f) / (far - near + 2 * AROUND)
        val metre = minOf(most, fits)
        return FieldView((room.start + room.endInclusive) / 2 - (near + far) / 2 * metre, metre)
    }

    private fun widest(width: Float, edge: Float): Float = (width - 2 * edge) / FIELD_WIDTH
}

/** One bend of a curve: from [from] to [to], drawn toward [by] on its way. */
internal class Bend(val from: Offset, val by: Offset, val to: Offset) {
    /** The point at [share] of the way, from 0 to 1. */
    fun at(share: Float): Offset = from * ((1 - share) * (1 - share)) + by * (2 * share * (1 - share)) + to * (share * share)
}

/** The smooth curve for two or more [corners]. It starts on the first, ends on the last and passes halfway between the others. */
internal fun bends(corners: List<Offset>): List<Bend> {
    if (corners.size == 2) return listOf(Bend(corners[0], (corners[0] + corners[1]) / 2f, corners[1]))
    var from = corners.first()
    return (1 until corners.lastIndex).map { index ->
        val to = if (index == corners.lastIndex - 1) corners.last() else (corners[index] + corners[index + 1]) / 2f
        Bend(from, corners[index], to).also { from = to }
    }
}

/** The top left corners of the two labels on an open drill: at its [start], and at the area where it is [useful]. */
class DrillLabels(val start: Offset, val useful: Offset)

/**
 * Finds room for the labels of [drill], which are [start] and [useful] large, in a [view] on a
 * screen [width] wide. The first goes beside the dot where the drill starts, which reaches [dot] from
 * its middle, and the second to an edge of the useful area. Both stay [inside], and of the places
 * there each takes the one that hides the least of the drawing.
 */
fun drillLabels(drill: FieldDrill, view: FieldView, width: Float, start: Size, useful: Size, inside: Rect, dot: Float): DrillLabels {
    fun List<Place>.seen() = map { view.at(it, width) }
    val from = view.at(drill.start, width)
    val lines = listOf(drill.run, drill.ball).filter { it.isNotEmpty() }.flatMap { bends(it.seen()) }
    val marks = lines.flatMap { bend -> (0..STEPS).map { bend.at(it / STEPS.toFloat()) } } + (drill.cones + drill.defenders).seen()

    fun place(left: Float, top: Float, size: Size) = Rect(
        Offset(
            left.coerceAtMost(inside.right - size.width).coerceAtLeast(inside.left),
            top.coerceAtMost(inside.bottom - size.height).coerceAtLeast(inside.top),
        ),
        size,
    )
    // The dot itself counts for more than all the rest, because the label belongs to it.
    fun hidden(label: Rect) = label.inflate(dot / 2).let { near -> marks.count(near::contains) } + if (label.inflate(dot).contains(from)) marks.size else 0

    val off = dot * 1.5f
    val run = drill.run.seen()
    val startAt = listOf(
        place(from.x - off - start.width, from.y - start.height / 2, start),
        place(from.x + off, from.y - start.height / 2, start),
        place(from.x - start.width / 2, from.y + off, start),
        place(from.x - start.width / 2, from.y - off - start.height, start),
        // A run that turns back can take all four, so the last two lie on the far side of it.
        place(run.minOf { it.x } - off - start.width, from.y - start.height / 2, start),
        place(run.maxOf { it.x } + off, from.y - start.height / 2, start),
    ).minBy(::hidden)

    val corners = drill.useful.seen()
    val left = corners.minOf { it.x }
    val right = corners.maxOf { it.x }
    val top = corners.minOf { it.y }
    val bottom = corners.maxOf { it.y }
    val apart = dot / 2
    val usefulAt = listOf(top - apart - useful.height, bottom + apart, top + apart, bottom - apart - useful.height)
        .flatMap { y -> listOf((left + right - useful.width) / 2, left, right - useful.width).map { x -> place(x, y, useful) } }
        .minBy { hidden(it) + if (it.overlaps(startAt)) 2 * marks.size else 0 }
    return DrillLabels(startAt.topLeft, usefulAt.topLeft)
}

/** How many points of a bend are looked at to see whether a label would hide it. */
private const val STEPS = 8
