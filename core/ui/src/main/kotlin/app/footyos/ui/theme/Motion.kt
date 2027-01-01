package app.footyos.ui.theme

import androidx.compose.runtime.staticCompositionLocalOf

/** The three lengths an animation may have, in milliseconds. */
enum class Motion(val ms: Int) {
    /** A control answering a touch. */
    Press(100),

    /** Something changing place or size. */
    Move(200),

    /** Something arriving on screen. */
    Land(300),
}

/**
 * How the phone wants motion handled. When [reduced] is true, animate nothing: draw the end
 * state on the first frame by setting the end value, not by running an animation of no length.
 */
class MotionSetting(val reduced: Boolean)

val LocalMotion = staticCompositionLocalOf { MotionSetting(reduced = false) }
