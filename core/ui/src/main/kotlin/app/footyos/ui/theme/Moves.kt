package app.footyos.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role

/**
 * Makes a button of what follows in the chain: it shrinks a little while a finger is on it and
 * acts when the finger lifts. Set the size before this and the fill after it. A keyboard's focus
 * shows as a ring. With the phone's animations off the pressed size is set at once.
 */
@Composable
internal fun Modifier.pressable(shape: Shape, enabled: Boolean = true, onClick: () -> Unit): Modifier {
    val touches = remember { MutableInteractionSource() }
    val pressed by touches.collectIsPressedAsState()
    val focused by touches.collectIsFocusedAsState()
    val scale = moved(if (pressed) ControlRules.PRESSED_SCALE else 1f, Motion.Press)
    val ring = LocalFootyColors.current.ink
    return this
        .graphicsLayer {
            scaleX = scale.value
            scaleY = scale.value
        }
        .clip(shape)
        .then(if (focused) Modifier.border(Space.x4, ring, shape) else Modifier)
        // The change of size is the answer to a touch, so there is no ripple on top of it.
        .clickable(interactionSource = touches, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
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
