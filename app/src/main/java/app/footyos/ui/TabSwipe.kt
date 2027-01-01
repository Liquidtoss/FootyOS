package app.footyos.ui

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import app.footyos.ui.theme.LocalMotion
import app.footyos.ui.theme.Motion
import kotlin.math.abs
import kotlin.math.sign
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** A page beside the one on show: the tab [nav] leads to, on the right with a [side] of 1 and on the left with -1. */
internal class Beside(val nav: NavState, val side: Int)

/**
 * A finger that pulls the pages of the tabs sideways. The page on show follows it with the one
 * of the next tab [beside] it, and a page that is let go of comes to rest on the nearer tab, or
 * after a flick on the one that way. There is only ever a second page while they move.
 */
internal class TabSwipe(private val scope: CoroutineScope, private val animated: Boolean, private val flick: Float) {
    var beside by mutableStateOf<Beside?>(null)
        private set

    /** How far the page on show stands to the right of its place, in pixels. Read it only while placing. */
    var offset by mutableFloatStateOf(0f)
        private set

    var width by mutableIntStateOf(0)

    private var settling: Job? = null

    /** True while there is a second page, under a finger or on the way to rest. */
    val moving: Boolean get() = beside != null

    /** Ends any movement at once, with only the page on show left. */
    fun clear() {
        settling?.cancel()
        beside = null
        offset = 0f
    }

    /** A finger took hold of the pages on their way to rest. */
    fun hold() {
        settling?.cancel()
    }

    /** The finger went on by [by]. [next] gives the tab on a side, or null past the first and the last one. */
    fun pull(by: Float, next: (side: Int) -> NavState?) {
        val to = (offset + by).coerceIn(-width.toFloat(), width.toFloat())
        val side = -to.sign.toInt()
        if (side == 0) {
            clear()
            return
        }
        if (beside?.side != side) beside = next(side)?.let { Beside(it, side) }
        offset = if (beside == null) 0f else to
    }

    /** The finger let go at [velocity], with [from] on show. [onTurn] is called at once when the page beside is the one to show from now on, which [mayTurn] can rule out. */
    fun release(velocity: Float, from: NavState, mayTurn: Boolean, onTurn: (NavState) -> Unit) {
        val to = beside ?: return clear()
        if (mayTurn && turns(offset, velocity, to.side, width, flick)) {
            val at = offset + to.side * width
            // This may clear everything, as going to a tab any other way does.
            onTurn(to.nav)
            beside = Beside(from, -to.side)
            offset = at
        }
        settling?.cancel()
        settling = scope.launch {
            if (animated) animate(offset, 0f, animationSpec = tween(Motion.Land.ms)) { value, _ -> offset = value }
            beside = null
            offset = 0f
        }
    }
}

/** Whether pages let go of at [offset] and [velocity] go on to the one on [side]: after a flick that way, or from past the middle without one. */
internal fun turns(offset: Float, velocity: Float, side: Int, width: Int, flick: Float): Boolean {
    val towards = -side * velocity
    return when {
        towards > flick -> true
        towards < -flick -> false
        else -> abs(offset) > width / 2f
    }
}

@Composable
internal fun rememberTabSwipe(): TabSwipe {
    val scope = rememberCoroutineScope()
    val animated = !LocalMotion.current.reduced
    val flick = with(LocalDensity.current) { 400.dp.toPx() }
    return remember(scope, animated, flick) { TabSwipe(scope, animated, flick) }
}

/**
 * Lets a finger pull the pages in here sideways, unless something in them took it first: a row
 * that scrolls sideways or a slider keeps its own movement, and so does a page that is already
 * scrolling up or down.
 */
@Composable
internal fun Modifier.swipesTabs(swipe: TabSwipe, nav: () -> NavState, enabled: Boolean, next: (side: Int) -> NavState?, onTurn: (NavState) -> Unit): Modifier {
    val focus = LocalFocusManager.current
    val nextNow by rememberUpdatedState(next)
    // It can turn false under a finger, and that ends the swipe like letting go.
    val enabledNow by rememberUpdatedState(enabled)
    return onSizeChanged {
        // Turning the phone leaves nothing for a finger to hold on to.
        if (swipe.width != 0 && swipe.width != it.width) swipe.clear()
        swipe.width = it.width
    }.draggable(
        rememberDraggableState { swipe.pull(it, nextNow) },
        Orientation.Horizontal,
        enabled = enabled,
        startDragImmediately = swipe.moving,
        onDragStarted = {
            swipe.hold()
            // The keyboard belongs to the page that is leaving.
            focus.clearFocus()
        },
        onDragStopped = { velocity -> swipe.release(velocity, nav(), enabledNow, onTurn) },
    )
}
