package app.footyos.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import app.footyos.domain.FieldDrill
import app.footyos.domain.Side

/** The dot of a [FieldSpot], in the middle of the larger area that takes the touch. */
val SpotDot = Space.x32

/**
 * The shortest a metre is drawn, in dp, for the names of all the drills to stand free with text
 * of normal size. Larger text needs as much more.
 */
const val LEAST_METRE: Float = 3.7f

/**
 * Where a drill starts on the field: a dot with an arrow for the way the run sets off, in
 * orange for [today]'s move. It speaks for its [FieldName] too, which whoever shows it places
 * with [nameSides].
 */
@Composable
fun FieldSpot(drill: FieldDrill, today: Boolean, onOpen: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val colors = LocalFootyColors.current
    Box(
        Modifier
            .size(Target)
            .pressable(CircleShape, onClick = onOpen)
            .semantics { contentDescription = spotWords(drill) }
            .padding((Target - SpotDot) / 2)
            .background(if (today) scheme.tertiary else colors.ink, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            Icons.Outlined.ArrowUpward,
            contentDescription = null,
            modifier = Modifier.size(Space.x16).rotate(drill.arrowDegrees.toFloat()),
            tint = if (today) scheme.onTertiary else colors.ground,
        )
    }
}

/**
 * The name beside a [FieldSpot], on a patch of grass that keeps the field's lines off the letters.
 * With large text a wide one takes two lines. A tap on it counts too.
 */
@Composable
fun FieldName(drill: FieldDrill, onOpen: () -> Unit) {
    val colors = LocalFootyColors.current
    val open by rememberUpdatedState(onOpen)
    val style = MaterialTheme.typography.labelMedium
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val name = remember(drill.name, style, density, measurer) {
        val width = measurer.measure(drill.name, style, softWrap = false, density = density).size.width
        nameLines(drill.name, with(density) { width.toDp().value })
    }
    Text(
        name,
        Modifier
            .pointerInput(Unit) { detectTapGestures { open() } }
            // The spot already says the name.
            .semantics { hideFromAccessibility() }
            .padding(vertical = Space.x4)
            .background(colors.pitch, MaterialTheme.shapes.extraSmall)
            .padding(horizontal = Space.x4),
        style = style,
        color = colors.ink,
        textAlign = TextAlign.Center,
        maxLines = 2,
        softWrap = false,
    )
}

/** The widest a name is on one line, in dp. Chosen so that all eleven stand free with text at 200 %. */
private const val WIDEST_LINE = 136f

/** [name], which is [width] dp wide, in one line or else broken at the space that leaves the shortest lines. */
internal fun nameLines(name: String, width: Float): String {
    if (width <= WIDEST_LINE) return name
    val space = name.indices.filter { name[it] == ' ' }.minByOrNull { maxOf(it, name.length - it - 1) } ?: return name
    return name.replaceRange(space, space + 1, "\n")
}

/** What a screen reader says for the spot of [drill]: "Far-post finish, shoot, right side". */
fun spotWords(drill: FieldDrill): String {
    val place = when (drill.side) {
        Side.Left -> "left side"
        Side.Middle -> "in the middle"
        Side.Right -> "right side"
    }
    return "${drill.name}, ${drill.skill.name.lowercase()}, $place"
}

/** Where a name stands from its dot. The first is taken where both are free. */
enum class NameSide {
    Below, Above;

    /** The top edge of a name of this [height] at a dot that is [dot] across with its middle at [dotY]. */
    fun top(dotY: Float, height: Float, dot: Float): Float = if (this == Below) dotY + dot / 2 else dotY - dot / 2 - height
}

/**
 * The side and the left edge for each of the [names], given by size in the order of their [dots],
 * which are [dot] across. A name goes below its dot, or above it if below it would touch another
 * dot or an earlier name, leave [inside] or take the only place of a later name. Where not all can
 * stand free, each takes what the earlier ones left, and one with no free place stays below. A name
 * is centred on its dot and pushed sideways as far as it has to be to stay [inside].
 */
fun nameSides(dots: List<Offset>, names: List<Size>, dot: Float, inside: Rect): List<Pair<NameSide, Float>> {
    val lefts = dots.mapIndexed { index, own ->
        (own.x - names[index].width / 2).coerceAtMost(inside.right - names[index].width).coerceAtLeast(inside.left)
    }
    fun place(index: Int, side: NameSide) = Rect(Offset(lefts[index], side.top(dots[index].y, names[index].height, dot)), names[index])
    // The sides of each name that are clear of the edges and the other dots, whatever the other names do.
    val open = dots.indices.map { index ->
        NameSide.entries.filter { side ->
            val place = place(index, side)
            place.top >= inside.top && place.bottom <= inside.bottom &&
                dots.withIndex().none { (other, at) -> other != index && place.distanceTo(at) < dot / 2 }
        }
    }
    fun free(sides: List<NameSide>): List<NameSide> {
        val index = sides.size
        return open[index].filter { side -> sides.withIndex().none { (other, taken) -> place(index, side).overlaps(place(other, taken)) } }
    }
    fun allFree(sides: List<NameSide>): List<NameSide>? =
        if (sides.size == dots.size) sides else free(sides).firstNotNullOfOrNull { allFree(sides + it) }
    val sides = allFree(emptyList()) ?: dots.fold(emptyList()) { sides, _ -> sides + (free(sides).firstOrNull() ?: NameSide.Below) }
    return sides.zip(lefts)
}

private fun Rect.distanceTo(point: Offset): Float =
    (point - Offset(point.x.coerceIn(left, right), point.y.coerceIn(top, bottom))).getDistance()
