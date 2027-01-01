package app.footyos.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import app.footyos.domain.FieldDrill
import app.footyos.domain.Place
import app.footyos.domain.Side
import app.footyos.ui.components.Demo
import app.footyos.ui.theme.DrillDot
import app.footyos.ui.theme.FieldView
import app.footyos.ui.theme.FieldViews
import app.footyos.ui.theme.IconChip
import app.footyos.ui.theme.LocalFootyColors
import app.footyos.ui.theme.QuietButton
import app.footyos.ui.theme.Space
import app.footyos.ui.theme.TabBarHeight
import app.footyos.ui.theme.drillLabels
import kotlin.math.roundToInt

/** The clip that shows how [drill] is done, if this build has one. A new clip is one more line here. */
internal fun clipOf(drill: FieldDrill): Demo? = when (drill.id) {
    "cut_inside" -> Demo.cutInside
    "body_feint" -> Demo.bodyFeint
    "stop_and_go" -> Demo.stopStart
    "cruyff_turn" -> Demo.cruyffTurn
    "far_post_finish" -> Demo.finish
    "cross" -> Demo.cross
    "first_touch_away" -> Demo.firstTouch
    else -> null
}

/**
 * What lies over the field while [drill] is open: its two labels where they belong, and the
 * panel with its words above the tabs. The field itself is drawn behind, so [onView] is told how it
 * has to lie for the whole drill to show above the panel.
 *
 * It comes and goes with [opening], from 0 to 1. Meanwhile [view] says how the field lies, and the
 * labels stay on it. Both are read while placing, so nothing is composed or measured again. No
 * touch gets through to what is behind.
 */
@Composable
internal fun OpenDrill(
    drill: FieldDrill,
    opening: () -> Float,
    view: () -> FieldView,
    onView: (FieldView) -> Unit,
    onWatch: (() -> Unit)?,
    onMirror: () -> Unit,
    onClose: () -> Unit,
) {
    val statusBars = WindowInsets.statusBars
    val navigationBars = WindowInsets.navigationBars
    Layout(
        contents = listOf<@Composable () -> Unit>(
            { Label("Start here") },
            { Label("Useful here") },
            {
                DrillPanel(
                    drill, onWatch, onMirror, onClose,
                    Modifier.windowInsetsPadding(navigationBars.only(WindowInsetsSides.Horizontal)).padding(horizontal = Space.x8),
                )
            },
        ),
        // A swipe sideways stays in here too: it leads to the next tab only while no drill is open.
        Modifier.fillMaxSize().pointerInput(Unit) { }.draggable(rememberDraggableState { }, Orientation.Horizontal),
    ) { (starts, usefuls, panels), constraints ->
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        val gap = Space.x8.toPx()
        val top = statusBars.getTop(this)
        val bottom = height - navigationBars.getBottom(this) - (TabBarHeight + Space.x8).roundToPx()
        val most = ((bottom - top) * PANEL_SHARE).roundToInt().coerceAtLeast(0)
        val panel = panels.single().measure(Constraints(minWidth = width, maxWidth = width, maxHeight = most))
        val panelTop = bottom - panel.height

        val room = top.toFloat()..maxOf(top.toFloat(), panelTop - gap)
        val rest = FieldViews.drill(drill, room, FieldViews.first(width.toFloat(), edge = gap, top = 0f).metre)
        onView(rest)
        val start = starts.single().measure(Constraints())
        val useful = usefuls.single().measure(Constraints())
        val labels = drillLabels(
            drill, rest, width.toFloat(),
            Size(start.width.toFloat(), start.height.toFloat()),
            Size(useful.width.toFloat(), useful.height.toFloat()),
            inside = Rect(gap, room.start, width - gap, room.endInclusive),
            dot = DrillDot.toPx() / 2,
        )
        layout(width, height) {
            val seen = view()
            fun Placeable.placeAt(corner: Offset, place: Place) {
                val at = corner + seen.at(place, width.toFloat()) - rest.at(place, width.toFloat())
                placeWithLayer(at.x.roundToInt(), at.y.roundToInt()) { alpha = opening() }
            }
            useful.placeAt(labels.useful, drill.useful.first())
            start.placeAt(labels.start, drill.start)
            panel.placeWithLayer(0, panelTop) {
                alpha = opening()
                translationY = (1f - opening()) * Space.x48.toPx()
            }
        }
    }
}

/** The most the panel takes of the height between the status bar and the tabs. */
private const val PANEL_SHARE = 0.6f

/** Words on the field, on a patch of grass that keeps the lines off the letters. */
@Composable
private fun Label(text: String) {
    val colors = LocalFootyColors.current
    Text(
        text,
        Modifier.background(colors.pitch, MaterialTheme.shapes.extraSmall).padding(horizontal = Space.x4),
        style = MaterialTheme.typography.labelLarge,
        color = colors.ink,
        maxLines = 1,
        softWrap = false,
    )
}

/**
 * How [drill] is done and when it helps. The name and the cross stay in place, and the rest
 * scrolls where it is too long. [onWatch] is null for a drill without a clip.
 */
@Composable
private fun DrillPanel(
    drill: FieldDrill,
    onWatch: (() -> Unit)?,
    onMirror: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    scroll: ScrollState = rememberScrollState(),
) {
    val colors = LocalFootyColors.current
    val type = MaterialTheme.typography
    Column(
        modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.extraLarge)
            .background(colors.surface)
            .semantics { paneTitle = drill.name }
            .padding(start = Space.x16, top = Space.x16, end = Space.x16),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(Space.x16)) {
            Text(
                drill.name,
                Modifier.weight(1f).align(Alignment.CenterVertically).semantics { heading() },
                style = type.headlineMedium,
                color = colors.ink,
            )
            IconChip("Close", onClose, plain = true) {
                // Fills the chip, whose own tint is lost on the panel.
                Box(Modifier.size(Space.x48).background(colors.quiet), contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.Close, contentDescription = null, modifier = Modifier.size(Space.x24))
                }
            }
        }
        Column(Modifier.verticalScroll(scroll).padding(bottom = Space.x16)) {
            Text(sideAndAmount(drill), style = type.bodyLarge, color = colors.mute)
            Spacer(Modifier.height(Space.x16))
            Column(verticalArrangement = Arrangement.spacedBy(Space.x8)) {
                for (step in drill.steps) Text(step.text, style = type.bodyLarge, color = colors.ink)
            }
            HorizontalDivider(Modifier.padding(vertical = Space.x16), thickness = 1.dp, color = colors.line)
            Text("In a match", Modifier.semantics { heading() }, style = type.titleMedium, color = colors.ink)
            Text(drill.inMatch.text, style = type.bodyLarge, color = colors.ink)
            val other = when (drill.side) {
                Side.Left -> "right"
                Side.Middle -> null
                Side.Right -> "left"
            }
            if (onWatch != null || other != null) {
                // Side by side where the words of both fit on one line, and otherwise one under the other.
                FlowRow(
                    Modifier.fillMaxWidth().padding(top = Space.x24),
                    horizontalArrangement = Arrangement.spacedBy(Space.x8),
                    verticalArrangement = Arrangement.spacedBy(Space.x8),
                ) {
                    // A row counts the least width of what it stretches, which for words is the longest one.
                    val stretched = Modifier.weight(1f).width(IntrinsicSize.Max)
                    if (onWatch != null) QuietButton("Watch the move", onWatch, stretched)
                    if (other != null) QuietButton("Show on the $other side", onMirror, stretched)
                }
            }
        }
    }
}

/** "Right side, 2 × 5 shots". */
private fun sideAndAmount(drill: FieldDrill): String {
    val side = when (drill.side) {
        Side.Left -> "Left side"
        Side.Middle -> "In the middle"
        Side.Right -> "Right side"
    }
    return "$side, ${drill.amount}"
}
