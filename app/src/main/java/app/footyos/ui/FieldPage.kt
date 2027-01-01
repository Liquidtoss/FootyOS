package app.footyos.ui

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.gestures.TargetedFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import app.footyos.ui.theme.FieldView
import app.footyos.ui.theme.FieldViews
import app.footyos.ui.theme.IconChip
import app.footyos.ui.theme.LocalFootyColors
import app.footyos.ui.theme.LocalMotion
import app.footyos.ui.theme.Motion
import app.footyos.ui.theme.Space
import app.footyos.ui.theme.TabBarHeight
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.round

/**
 * What lies over the whole field: its title and the way back up. The field itself is drawn
 * behind the page, so [onField] is told how it has to lie to fit between the title and the tabs.
 * Where it can't be drawn that small, the page is taller than the screen and scrolls.
 */
@Composable
internal fun FieldPage(scroll: ScrollState, onBack: () -> Unit, onField: (FieldView) -> Unit) {
    val navigationBars = WindowInsets.navigationBars
    Layout(content = { Top(onBack) }, Modifier.fillMaxSize().verticalScroll(scroll, overscrollEffect = null)) { (top), constraints ->
        val width = constraints.maxWidth
        val title = top.measure(Constraints.fixedWidth(width))
        val below = navigationBars.getBottom(this) + (TabBarHeight + Space.x8).roundToPx()
        // Inside the scrolling, the least height is the height of the screen.
        val room = title.height.toFloat()..(constraints.minHeight - below).toFloat()
        val field = FieldViews.whole(width.toFloat(), Space.x8.toPx(), room, LEAST_METRE * density * fontScale)
        onField(field)
        val end = field.top + FAR_GOAL * field.metre
        layout(width, maxOf(constraints.minHeight, ceil(end).toInt() + below)) { title.place(0, 0) }
    }
}

/** The shortest a metre is drawn, in dp, for text of normal size. Names stand on the field, so it grows with them. */
private const val LEAST_METRE = 3f

/** From the attacked goal line to the back of the goal at the other end, in metres. */
private const val FAR_GOAL = 107f

@Composable
private fun Top(onBack: () -> Unit) {
    Column(Modifier.fillMaxWidth().statusBarsPadding().padding(start = Space.x16, top = Space.x8, end = Space.x16, bottom = Space.x16)) {
        Row(horizontalArrangement = Arrangement.spacedBy(Space.x16), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Train by position",
                Modifier.weight(1f).semantics { heading() },
                style = MaterialTheme.typography.headlineLarge,
                color = LocalFootyColors.current.ink,
            )
            IconChip(Icons.Outlined.ExpandLess, "Back to today", onBack, plain = true)
        }
        // Room for one row of choices between the title and the field.
        Spacer(Modifier.height(Space.x8 + Space.x48))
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

    suspend fun to(page: Int) = if (animated) pager.animateScrollToPage(page, animationSpec = spec) else pager.scrollToPage(page)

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
            to(pageAfter(-available.y))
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
