package app.footyos.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Makes a button of what follows in the chain: it shrinks a little while a finger is on it and
 * acts when the finger lifts. Set the size before this and the fill after it. A keyboard's focus
 * shows as a ring. With the phone's animations off the pressed size is set at once.
 *
 * With [repeats], a finger that stays on the button acts again and again: first after as long
 * as the phone takes a long press to be, then every [ControlRules.REPEAT_MS]. Lifting the
 * finger after that ends it and doesn't act once more. A short tap acts once, as without it.
 */
@Composable
internal fun Modifier.pressable(shape: Shape, enabled: Boolean = true, repeats: Boolean = false, onClick: () -> Unit): Modifier {
    val touches = remember { MutableInteractionSource() }
    val pressed by touches.collectIsPressedAsState()
    val focused by touches.collectIsFocusedAsState()
    val scale = moved(if (pressed) ControlRules.PRESSED_SCALE else 1f, Motion.Press)
    val ring = LocalFootyColors.current.ink
    val act by rememberUpdatedState(onClick)
    val scope = rememberCoroutineScope()
    // True from the first repeat of a hold until the tap that ends the hold has been passed over.
    val held = remember { booleanArrayOf(false) }
    return this
        .graphicsLayer {
            scaleX = scale.value
            scaleY = scale.value
        }
        .clip(shape)
        .then(if (focused) Modifier.border(Space.x4, ring, shape) else Modifier)
        .then(
            if (!repeats) Modifier else Modifier.pointerInput(enabled) {
                // A button that went dim under the finger ends the hold with no tap to pass over.
                held[0] = false
                if (!enabled) return@pointerInput
                // Only watches the finger, ahead of the button itself, and takes nothing from it.
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    held[0] = false
                    val repeat = scope.launch {
                        delay(viewConfiguration.longPressTimeoutMillis)
                        while (true) {
                            held[0] = true
                            act()
                            delay(ControlRules.REPEAT_MS.toLong())
                        }
                    }
                    try {
                        // A finger that slid away, or a page that began to scroll under it, brings no tap.
                        if (waitForUpOrCancellation(PointerEventPass.Initial) == null) held[0] = false
                    } finally {
                        repeat.cancel()
                    }
                }
            },
        )
        // The change of size is the answer to a touch, so there is no ripple on top of it.
        .clickable(interactionSource = touches, indication = null, enabled = enabled, role = Role.Button) {
            if (held[0]) held[0] = false else onClick()
        }
}

/**
 * Lets a row arrive: it fades in while moving up its last few dp, the first rows of a list one
 * after another. With the phone's animations off the row is simply there.
 */
@Composable
fun Modifier.rise(index: Int = 0): Modifier {
    if (LocalMotion.current.reduced) return this
    val arrived = remember { Animatable(0f) }
    LaunchedEffect(arrived) {
        arrived.animateTo(1f, tween(Motion.Move.ms, delayMillis = ControlRules.staggerDelayMs(index)))
    }
    return graphicsLayer {
        alpha = arrived.value
        translationY = (1f - arrived.value) * Space.x8.toPx()
    }
}

/** [target], reached over [motion], or at once with the phone's animations off. */
@Composable
internal fun moved(target: Float, motion: Motion = Motion.Move): State<Float> =
    if (LocalMotion.current.reduced) rememberUpdatedState(target) else animateFloatAsState(target, tween(motion.ms), label = "moved")

@Composable
internal fun moved(target: Color, motion: Motion = Motion.Move): State<Color> =
    if (LocalMotion.current.reduced) rememberUpdatedState(target) else animateColorAsState(target, tween(motion.ms), label = "moved")
