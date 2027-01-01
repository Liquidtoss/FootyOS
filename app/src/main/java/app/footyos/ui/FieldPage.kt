package app.footyos.ui

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.gestures.TargetedFlingBehavior
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import app.footyos.domain.FieldDrill
import app.footyos.domain.FieldDrills
import app.footyos.domain.KeyMove
import app.footyos.domain.Skill
import app.footyos.ui.theme.FieldName
import app.footyos.ui.theme.FieldSpot
import app.footyos.ui.theme.FieldView
import app.footyos.ui.theme.FieldViews
import app.footyos.ui.theme.IconChip
import app.footyos.ui.theme.LEAST_METRE
import app.footyos.ui.theme.LocalFootyColors
import app.footyos.ui.theme.LocalMotion
import app.footyos.ui.theme.Motion
import app.footyos.ui.theme.Space
import app.footyos.ui.theme.SpotDot
import app.footyos.ui.theme.TabBarHeight
import app.footyos.ui.theme.nameSides
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.round
import kotlin.math.roundToInt

/**
 * What lies over the whole field: its title, the way back up, the five choices and the drills of
 * the [choice], or all of them without one. The field itself is drawn behind the page, so
 * [onField] is told how it has to lie to fit between the choices and the tabs. Where it can't be
 * drawn that small, the page is taller than the screen and scrolls.
 *
 * While the page slides in, [share] of the way, the drills stay on the field and not on the page:
 * [view] says how the field lies on the screen. Both are read while placing, so nothing is
 * composed or measured again. The drill of [today]'s move is the one in orange.
 *
 * While a drill is [open] the page doesn't scroll, and as far as [opening] says, from 0 to 1, it
 * is gone. Once it is gone, neither a keyboard nor a screen reader finds anything of it.
 */
@Composable
internal fun FieldPage(
    scroll: ScrollState,
    share: () -> Float,
    view: () -> FieldView,
    choice: Skill?,
    today: KeyMove?,
    open: Boolean,
    opening: () -> Float,
    onChoice: (Skill?) -> Unit,
    onOpen: (FieldDrill) -> Unit,
    onBack: () -> Unit,
    onField: (FieldView) -> Unit,
) {
    val navigationBars = WindowInsets.navigationBars
    val drills = FieldDrills.of(choice)
    Layout(
        contents = listOf<@Composable () -> Unit>(
            { Top(choice, onChoice, onBack) },
            { for (drill in drills) key(drill.id) { FieldSpot(drill, today = today != null && drill.move == today) { onOpen(drill) } } },
            // After all the spots, so a name is never under the area around a dot that takes its touch.
            { for (drill in drills) key(drill.id) { FieldName(drill) { onOpen(drill) } } },
        ),
        Modifier.fillMaxSize().graphicsLayer { alpha = 1f - opening() }.verticalScroll(scroll, overscrollEffect = null, enabled = !open),
    ) { (tops, spots, names), constraints ->
        val width = constraints.maxWidth
        val title = tops.single().measure(Constraints.fixedWidth(width))
        val below = navigationBars.getBottom(this) + (TabBarHeight + Space.x8).roundToPx()
        // Inside the scrolling, the least height is the height of the screen.
        val screen = constraints.minHeight
        // Clear of the navigation bar, which can be at a side. The field lies in the middle of the screen, so both sides give the same.
        val edge = Space.x8.toPx() + maxOf(navigationBars.getLeft(this, layoutDirection), navigationBars.getRight(this, layoutDirection))
        val room = title.height.toFloat()..(screen - below).toFloat()
        // The names grow with the text. With small text the dots still need their room.
        val field = FieldViews.whole(width.toFloat(), edge, room, LEAST_METRE * density * maxOf(1f, fontScale))
        onField(field)
        val end = field.top + FAR_GOAL * field.metre
        val height = maxOf(screen, ceil(end).toInt() + below)

        val dot = SpotDot.toPx()
        val spotsThere = spots.map { it.measure(Constraints()) }
        val namesThere = names.map { it.measure(Constraints()) }
        val dots = drills.map { field.at(it.start, width.toFloat()) }
        val sides = nameSides(
            dots,
            namesThere.map { Size(it.width.toFloat(), it.height.toFloat()) },
            dot,
            inside = Rect(edge, title.height.toFloat(), width - edge, (height - below).toFloat()),
        )
        layout(width, height) {
            if (opening() == 1f) return@layout
            title.place(0, 0)
            val come = share()
            if (come <= 0.5f) return@layout
            val seen = view()
            val pageTop = (1 - come) * screen - scroll.value
            drills.forEachIndexed { index, drill ->
                val rest = dots[index]
                val at = seen.at(drill.start, width.toFloat()) - Offset(0f, pageTop)
                // The title slides up over the field and the page is cut off above it, so a spot
                // comes into sight only as the title leaves it behind.
                val shown = (at.y - title.height) / (rest.y - title.height)
                if (shown <= 0f) return@forEachIndexed
                val layer: GraphicsLayerScope.() -> Unit = { alpha = shown.coerceAtMost(1f) }
                val spot = spotsThere[index]
                spot.placeWithLayer((at.x - spot.width / 2f).roundToInt(), (at.y - spot.height / 2f).roundToInt(), layerBlock = layer)
                val name = namesThere[index]
                val (side, left) = sides[index]
                name.placeWithLayer((at.x + left - rest.x).roundToInt(), side.top(at.y, name.height.toFloat(), dot).roundToInt(), layerBlock = layer)
            }
        }
    }
}

/** From the attacked goal line to the back of the goal at the other end, in metres. */
private const val FAR_GOAL = 107f

@Composable
private fun Top(choice: Skill?, onChoice: (Skill?) -> Unit, onBack: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Horizontal))
            .padding(top = Space.x8, bottom = Space.x16),
        verticalArrangement = Arrangement.spacedBy(Space.x8),
    ) {
        Row(
            Modifier.padding(horizontal = Space.x16),
            horizontalArrangement = Arrangement.spacedBy(Space.x16),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "Train by position",
                Modifier.weight(1f).semantics { heading() },
                style = MaterialTheme.typography.headlineLarge,
                color = LocalFootyColors.current.ink,
            )
            IconChip(Icons.Outlined.ExpandLess, "Back to today", onBack, plain = true)
        }
        // The space at the sides scrolls along, so the row runs off the edge of the screen and not short of it.
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = Space.x16).selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(Space.x8),
        ) {
            Choice("All", choice == null) { onChoice(null) }
            for (skill in Skill.entries) Choice(skill.name, choice == skill) { onChoice(skill) }
        }
    }
}

/** One of the choices above the field. The chosen one is in ink, and the others are solid, because a quiet fill is lost on the grass. */
@Composable
private fun Choice(text: String, chosen: Boolean, onChoose: () -> Unit) {
    val colors = LocalFootyColors.current
    val shape = MaterialTheme.shapes.medium
    val touches = remember { MutableInteractionSource() }
    val focused by touches.collectIsFocusedAsState()
    Box(
        Modifier
            .defaultMinSize(minWidth = Space.x48, minHeight = Space.x48)
            .clip(shape)
            .background(if (chosen) colors.ink else colors.surface)
            .then(if (focused) Modifier.border(Space.x4, if (chosen) colors.mute else colors.ink, shape) else Modifier)
            // The fill moving over is the answer to the tap, so there is no ripple.
            .selectable(chosen, interactionSource = touches, indication = null, role = Role.RadioButton, onClick = onChoose)
            .padding(horizontal = Space.x16, vertical = Space.x8),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge, color = if (chosen) colors.ground else colors.ink, maxLines = 1)
    }
}

/** How far the pages are from the first to the second, from 0 to 1. */
internal val PagerState.share: Float get() = currentPage + currentPageOffsetFraction

/** True while the pages stand between two. Being a pixel off comes from rounding, and the pager mends that itself. */
internal val PagerState.between: Boolean get() = abs(currentPageOffsetFraction) > 1e-3f

/**
 * Brings the pages to rest when a finger lets go of them: on the nearer one, or after a flick on
 * the next one that way. The pager's own way counts how far the finger went, so a finger that
 * first scrolled a tall page to its end would turn to the next one too early. It also loses the
 * speed of a flick that began on a page that can scroll, which here is every flick.
 */
internal class Settling(
    private val pager: PagerState,
    private val animated: Boolean,
    /** The least speed of a flick, in pixels a second. */
    private val flick: Float,
    within: NestedScrollConnection,
) : TargetedFlingBehavior {
    private val spec: AnimationSpec<Float> = if (animated) tween(Motion.Land.ms) else snap()

    // Not named `to`: inside [connection] that calls Kotlin's own, which makes a Pair and moves nothing.
    suspend fun turnTo(page: Int) = if (animated) pager.animateScrollToPage(page, animationSpec = spec) else pager.scrollToPage(page)

    private val tracker = VelocityTracker()

    /**
     * Measures the speed of the finger on the screen, and belongs on the pager. The speed that a page
     * reports in [connection] has its own movement in it, which makes it about double while the page
     * goes along with the finger.
     */
    val finger: Modifier = Modifier.pointerInput(tracker) {
        awaitPointerEventScope { while (true) tracker.addPointerInputChange(awaitPointerEvent(PointerEventPass.Initial).changes.first()) }
    }

    private fun pageAfter(velocity: Float): Int = when {
        velocity > flick -> ceil(pager.share)
        velocity < -flick -> floor(pager.share)
        else -> round(pager.share)
    }.toInt()

    /** For a finger that took hold of the pages themselves, which it does while they are still moving. */
    override suspend fun ScrollScope.performFling(initialVelocity: Float, onRemainingDistanceUpdated: (Float) -> Unit): Float {
        if (!pager.between) return initialVelocity
        val distance = (pageAfter(initialVelocity) - pager.share) * pager.layoutInfo.pageSize
        onRemainingDistanceUpdated(distance)
        var gone = 0f
        animate(0f, distance, animationSpec = spec) { value, _ ->
            gone += scrollBy(value - gone)
            onRemainingDistanceUpdated(distance - gone)
        }
        return 0f
    }

    /** For a finger that scrolled one of the pages and took the pager along. */
    val connection: NestedScrollConnection = object : NestedScrollConnection by within {
        override suspend fun onPreFling(available: Velocity): Velocity {
            if (!pager.between) return Velocity.Zero
            // A finger that moves up moves the pages on.
            turnTo(pageAfter(-tracker.calculateVelocity().y))
            return available
        }
    }
}

@Composable
internal fun rememberSettling(pager: PagerState): Settling {
    val animated = !LocalMotion.current.reduced
    val flick = with(LocalDensity.current) { 400.dp.toPx() }
    val within = PagerDefaults.pageNestedScrollConnection(pager, Orientation.Vertical)
    return remember(pager, animated, flick, within) { Settling(pager, animated, flick, within) }
}
