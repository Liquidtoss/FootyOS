package app.footyos.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import app.footyos.domain.FieldDrill
import app.footyos.domain.Place
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.sin

/** The move a session teaches, drawn on the [Pitch] as a run. */
enum class PitchRun { CutInside, BodyFeint, StopAndGo }

// A full-size pitch in metres, seen from above with the goal at the top. Places on it are
// given as metres from the left touchline and from the goal line.
private const val WIDTH = FIELD_WIDTH
private const val HALF_LENGTH = FIELD_LENGTH / 2
private const val MIDDLE = WIDTH / 2
private const val BOX_WIDTH = 40.32f
private const val BOX_DEPTH = 16.5f
private const val GOAL_AREA_WIDTH = 18.32f
private const val GOAL_AREA_DEPTH = 5.5f
private const val PENALTY_SPOT = 11f
private const val CIRCLE = 9.15f
private const val GOAL_WIDTH = 7.32f
private const val CORNER = 1f

private const val CHALK = 0.55f

/**
 * The field from above, to scale and as wide as it is given, with the attacked goal at the
 * top. The other half is drawn for as far as there is room, and the grass fills the rest.
 * [run] is the one thing in orange. The pale dot beside it is the defender.
 * [lit] switches the floodlights on. They and their glow show in the dark scheme only.
 * [top] is how far down the goal line lies, for a pitch that runs on under a heading: the
 * grass and the glow of the lights fill the room above it.
 * [view] says how the field lies instead of [top], for a field that moves, and [runAlpha] how
 * much of the run shows. [drill] is drawn with where it starts, the run, the ball's way, its
 * cones and defenders and the area where it is useful, as far as [drillAlpha] says. These
 * three functions are read while drawing, so a change of what they give composes nothing again.
 */
@Composable
fun Pitch(
    run: PitchRun?,
    lit: Boolean,
    modifier: Modifier = Modifier,
    top: Dp = Space.x16,
    view: (() -> FieldView)? = null,
    runAlpha: () -> Float = { 1f },
    drill: FieldDrill? = null,
    drillAlpha: () -> Float = { 1f },
) {
    val colors = LocalFootyColors.current
    val orange = MaterialTheme.colorScheme.tertiary
    val dark = colors.ground.luminance() < 0.5f
    Canvas(modifier, contentDescription = pitchWords(run)) {
        val band = Space.x48.toPx()
        var mown = 0f
        var bands = 0
        while (mown < size.height) {
            drawRect(if (bands % 2 == 0) colors.pitch else colors.pitchBand, Offset(0f, mown), Size(size.width, band))
            mown += band
            bands++
        }

        val seen = view?.invoke() ?: FieldViews.first(size.width, edge = Space.x8.toPx(), top = top.toPx())
        val field = Field(left = size.width / 2 - MIDDLE * seen.metre, top = seen.top, scale = seen.metre)
        val corners = listOf(field.at(0f, 0f), field.at(WIDTH, 0f))
        if (lit && dark) {
            for (corner in corners) {
                drawRect(
                    Brush.radialGradient(
                        0f to colors.ink.copy(alpha = 0.5f),
                        0.4f to colors.ink.copy(alpha = 0.14f),
                        1f to Color.Transparent,
                        center = corner,
                        radius = size.width * 0.7f,
                    ),
                )
            }
        }
        clipRect { drawLines(field, colors.ink) }
        // The lamps go with their glow. Without it, four dots at the screen's edge read as a fault.
        if (lit && dark) {
            val apart = Space.x4.toPx()
            for (corner in corners) {
                for (lamp in listOf(Offset(-apart, -apart), Offset(apart, -apart), Offset(-apart, apart), Offset(apart, apart))) {
                    drawCircle(colors.ink, apart * 0.75f, corner + lamp)
                }
            }
        }
        val shown = runAlpha()
        if (run != null && shown > 0f) drawRun(run, field, orange.copy(alpha = shown), colors.ink.copy(alpha = shown))
        val opened = drillAlpha()
        if (drill != null && opened > 0f) drawDrill(drill, seen, orange.copy(alpha = opened), colors.ink.copy(alpha = opened))
    }
}

/** What a screen reader says for a [Pitch] with [run] on it. */
fun pitchWords(run: PitchRun?): String {
    val pitch = "The attacking half of the pitch from above"
    return when (run) {
        null -> "$pitch."
        PitchRun.CutInside -> "$pitch. The run goes down the left wing, cuts inside at the box and ends in a shot."
        PitchRun.BodyFeint -> "$pitch. The run goes at a defender, leans to the outside and passes on the inside."
        PitchRun.StopAndGo -> "$pitch. The run goes down the left wing, stops beside a defender and sprints on."
    }
}

/** Turns metres on the pitch into places on the canvas. */
private class Field(val left: Float, val top: Float, val scale: Float) {
    fun at(x: Float, y: Float) = Offset(left + x * scale, top + y * scale)

    fun Path.start(x: Float, y: Float) = at(x, y).let { moveTo(it.x, it.y) }

    fun Path.line(x: Float, y: Float) = at(x, y).let { lineTo(it.x, it.y) }

    fun Path.bend(x1: Float, y1: Float, x2: Float, y2: Float, x3: Float, y3: Float) {
        val first = at(x1, y1)
        val second = at(x2, y2)
        val end = at(x3, y3)
        cubicTo(first.x, first.y, second.x, second.y, end.x, end.y)
    }

    /** Three sides of a box that stands on the goal line of [end], [width] across and [depth] into the field. */
    fun Path.onGoalLine(end: End, width: Float, depth: Float) {
        start(MIDDLE - width / 2, end.line)
        line(MIDDLE - width / 2, end.line + end.into * depth)
        line(MIDDLE + width / 2, end.line + end.into * depth)
        line(MIDDLE + width / 2, end.line)
    }
}

/** One end of the field: its goal [line], the way [into] the field from there, and where the arcs in its two corners start. */
private enum class End(val line: Float, val into: Float, val leftCorner: Float, val rightCorner: Float) {
    Attacked(line = 0f, into = 1f, leftCorner = 0f, rightCorner = 90f),
    Defended(line = FIELD_LENGTH, into = -1f, leftCorner = 270f, rightCorner = 180f),
}

private fun DrawScope.drawLines(field: Field, ink: Color) = with(field) {
    val chalk = ink.copy(alpha = CHALK)
    val thin = Stroke(width = Space.x4.toPx() / 2, join = StrokeJoin.Round)
    val marked = Path().apply {
        start(0f, 0f)
        line(WIDTH, 0f)
        line(WIDTH, FIELD_LENGTH)
        line(0f, FIELD_LENGTH)
        close()
        for (end in End.entries) {
            onGoalLine(end, BOX_WIDTH, BOX_DEPTH)
            onGoalLine(end, GOAL_AREA_WIDTH, GOAL_AREA_DEPTH)
        }
        start(0f, HALF_LENGTH)
        line(WIDTH, HALF_LENGTH)
    }
    drawPath(marked, chalk, style = thin)

    fun arc(x: Float, y: Float, radius: Float, start: Float, sweep: Float) =
        drawArc(chalk, start, sweep, useCenter = false, topLeft = at(x - radius, y - radius), size = Size(2 * radius * scale, 2 * radius * scale), style = thin)

    arc(MIDDLE, HALF_LENGTH, CIRCLE, 0f, 360f)
    drawCircle(chalk, thin.width, at(MIDDLE, HALF_LENGTH))
    // Only the part of the circle around a penalty spot that lies outside the box is marked.
    val reach = Math.toDegrees(acos((BOX_DEPTH - PENALTY_SPOT) / CIRCLE).toDouble()).toFloat()
    for (end in End.entries) {
        val spot = end.line + end.into * PENALTY_SPOT
        arc(MIDDLE, spot, CIRCLE, end.into * 90f - reach, 2 * reach)
        drawCircle(chalk, thin.width, at(MIDDLE, spot))
        arc(0f, end.line, CORNER, end.leftCorner, 90f)
        arc(WIDTH, end.line, CORNER, end.rightCorner, 90f)
        // The goal stands behind its line.
        drawPath(Path().apply { onGoalLine(end, GOAL_WIDTH, -GOAL_DEPTH) }, ink, style = thin)
    }
}

private fun DrawScope.drawRun(run: PitchRun, field: Field, orange: Color, ink: Color) = with(field) {
    val thick = thick()

    fun defender(x: Float, y: Float) = drawDefender(ink, at(x, y))

    // An arrowhead at [tip] for a run that came from the direction of [before].
    fun arrow(tip: Offset, before: Offset) = drawArrow(orange, tip, before, barb = 2f * scale)

    when (run) {
        PitchRun.CutInside -> {
            val path = Path().apply {
                start(10f, 50f)
                bend(10f, 38f, 8.4f, 30f, 8.4f, 20.3f)
                bend(9.1f, 15.5f, 13.1f, 14.7f, 19.1f, 16.3f)
                bend(23.1f, 17.3f, 25.8f, 17.5f, 28.2f, 17.1f)
            }
            drawPath(path, orange, style = thick)
            // The shot, in dots from where the run ends to the goal.
            drawPath(Path().apply { start(29f, 14.6f); line(MIDDLE - 0.4f, 0.6f) }, ink, style = dots())
            defender(10.8f, 18.6f)
        }
        PitchRun.BodyFeint -> {
            val path = Path().apply {
                start(21f, 50f)
                bend(21f, 45f, 21f, 41f, 21f, 38f)
                bend(21f, 35.5f, 17.5f, 35.5f, 17.5f, 33f)
                bend(17.5f, 30.5f, 24f, 31.5f, 24f, 27f)
                bend(24f, 23f, 24.5f, 20f, 24.5f, 15f)
            }
            drawPath(path, orange, style = thick)
            arrow(at(24.5f, 15f), at(24.5f, 20f))
            defender(20.5f, 28.5f)
        }
        PitchRun.StopAndGo -> {
            val before = Path().apply {
                start(8f, 50f)
                bend(8f, 46f, 8f, 42f, 8f, 38f)
            }
            val after = Path().apply {
                start(8f, 34f)
                bend(8f, 29f, 8f, 22f, 9.5f, 14f)
            }
            drawPath(before, orange, style = thick)
            // Where the run stops, before it goes again.
            drawCircle(orange, Space.x4.toPx(), at(8f, 38f))
            drawPath(after, orange, style = thick)
            arrow(at(9.5f, 14f), at(8f, 22f))
            defender(11.5f, 37f)
        }
    }
}

private fun DrawScope.drawDrill(drill: FieldDrill, view: FieldView, orange: Color, ink: Color) {
    val width = size.width
    fun List<Place>.seen() = map { view.at(it, width) }

    val useful = rounded(drill.useful.seen(), Space.x16.toPx())
    drawPath(useful, ink.copy(alpha = ink.alpha * SHADE))
    val dashes = PathEffect.dashPathEffect(floatArrayOf(Space.x8.toPx(), Space.x4.toPx()))
    drawPath(useful, ink, style = Stroke(width = Space.x4.toPx() / 2, pathEffect = dashes))

    if (drill.ball.isNotEmpty()) drawPath(curve(bends(drill.ball.seen())), ink, style = dots())
    val run = bends(drill.run.seen())
    drawPath(curve(run), orange, style = thick())
    // Where the ball goes on from the end of the run, its dots show the way.
    if (drill.ball.firstOrNull() != drill.run.last()) drawArrow(orange, run.last().to, run.last().by, barb = Space.x8.toPx())

    val cone = Space.x4.toPx() * 1.5f
    for (at in drill.cones.seen()) {
        val triangle = Path().apply {
            moveTo(at.x, at.y - cone)
            lineTo(at.x + cone, at.y + cone)
            lineTo(at.x - cone, at.y + cone)
            close()
        }
        drawPath(triangle, ink)
    }
    for (at in drill.defenders.seen()) drawDefender(ink, at)
    drawCircle(orange, DrillDot.toPx() / 2, view.at(drill.start, width))
}

/** The dot where an open drill starts. */
val DrillDot = Space.x16

/** How much ink the useful area has in it. */
private const val SHADE = 0.12f

private fun DrawScope.thick() = Stroke(width = Space.x4.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)

/** The way of a ball that is shot or passed. */
private fun DrawScope.dots() = Stroke(
    width = Space.x4.toPx() * 0.75f,
    cap = StrokeCap.Round,
    pathEffect = PathEffect.dashPathEffect(floatArrayOf(Space.x4.toPx() / 2, Space.x8.toPx())),
)

private fun DrawScope.drawDefender(ink: Color, at: Offset) = drawCircle(ink, Space.x4.toPx(), at)

/** An arrowhead at [tip] for a run that came from the direction of [before], with two lines of the length of [barb]. */
private fun DrawScope.drawArrow(orange: Color, tip: Offset, before: Offset, barb: Float) {
    val back = before - tip
    val length = back.getDistance()
    if (length == 0f) return
    val line = back / length * barb
    fun turned(degrees: Double): Offset {
        val angle = Math.toRadians(degrees)
        return Offset(
            (line.x * cos(angle) - line.y * sin(angle)).toFloat(),
            (line.x * sin(angle) + line.y * cos(angle)).toFloat(),
        )
    }
    val left = tip + turned(35.0)
    val right = tip + turned(-35.0)
    val head = Path().apply {
        moveTo(left.x, left.y)
        lineTo(tip.x, tip.y)
        lineTo(right.x, right.y)
    }
    drawPath(head, orange, style = thick())
}

private fun curve(bends: List<Bend>) = Path().apply {
    bends.first().from.let { moveTo(it.x, it.y) }
    for (bend in bends) quadraticTo(bend.by.x, bend.by.y, bend.to.x, bend.to.y)
}

/** The closed shape between [corners], each rounded from [round] pixels before it, or from halfway where a side is short. */
private fun rounded(corners: List<Offset>, round: Float) = Path().apply {
    corners.forEachIndexed { index, corner ->
        fun toward(other: Offset): Offset {
            val side = other - corner
            val length = side.getDistance()
            return if (length == 0f) corner else corner + side * (minOf(round, length / 2) / length)
        }
        val before = toward(corners[(index + corners.size - 1) % corners.size])
        val after = toward(corners[(index + 1) % corners.size])
        if (index == 0) moveTo(before.x, before.y) else lineTo(before.x, before.y)
        quadraticTo(corner.x, corner.y, after.x, after.y)
    }
    close()
}
