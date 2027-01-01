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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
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

/** The name beside a [FieldSpot], on a patch of grass that keeps the field's lines off the letters. A tap on it counts too. */
@Composable
fun FieldName(drill: FieldDrill, onOpen: () -> Unit) {
    val colors = LocalFootyColors.current
    val open by rememberUpdatedState(onOpen)
    Text(
        drill.name,
        Modifier
            .pointerInput(Unit) { detectTapGestures { open() } }
            // The spot already says the name.
            .semantics { hideFromAccessibility() }
            .padding(vertical = Space.x4)
            .background(colors.pitch, MaterialTheme.shapes.extraSmall)
            .padding(horizontal = Space.x4),
        style = MaterialTheme.typography.labelMedium,
        color = colors.ink,
        maxLines = 1,
        softWrap = false,
    )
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
 * dot or an earlier name or leave [inside]. Where neither is free it stays below. It is centred on
 * its dot and pushed sideways as far as it has to be to stay [inside].
 */
fun nameSides(dots: List<Offset>, names: List<Size>, dot: Float, inside: Rect): List<Pair<NameSide, Float>> {
    val taken = mutableListOf<Rect>()
    return dots.mapIndexed { index, own ->
        val name = names[index]
        val left = (own.x - name.width / 2).coerceAtMost(inside.right - name.width).coerceAtLeast(inside.left)
        fun place(side: NameSide) = Rect(Offset(left, side.top(own.y, name.height, dot)), name)
        fun free(place: Rect) = place.top >= inside.top && place.bottom <= inside.bottom &&
            taken.none(place::overlaps) &&
            dots.withIndex().none { (other, at) -> other != index && place.distanceTo(at) < dot / 2 }
        val side = NameSide.entries.firstOrNull { free(place(it)) } ?: NameSide.Below
        taken += place(side)
        side to left
    }
}

private fun Rect.distanceTo(point: Offset): Float =
    (point - Offset(point.x.coerceIn(left, right), point.y.coerceIn(top, bottom))).getDistance()
