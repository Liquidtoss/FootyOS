package app.footyos.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/** A text color and what it is drawn on. Text only shown from 24 sp up sets [largeOnly]. */
class TextPair(val name: String, val text: Color, val background: Color, val largeOnly: Boolean = false)

/**
 * The app's own colors. Screens read these through [LocalFootyColors], or through Material's
 * names, which [materialScheme] fills from them.
 */
@Immutable
data class FootyColors(
    /** The page itself. */
    val ground: Color,
    /** Cards and sheets lying on the ground. */
    val surface: Color,
    /** Main text, and every control that is on, selected or current. */
    val ink: Color,
    /** Second-rank text. */
    val mute: Color,
    /** Hairlines and dividers. */
    val line: Color,
    /** The fill of a button that isn't the main one. */
    val quiet: Color,
    /** The empty part of a bar or slider. */
    val track: Color,
    /** The football pitch, in two alternating bands. */
    val pitch: Color,
    val pitchBand: Color,
    /** The one main button of a screen, and the run drawn on the pitch. */
    val orange: Color = Color(0xFFF27B45),
    val onOrange: Color = Color(0xFF12172B),
) {
    /** Every way text meets a background in these colors. A unit test measures each one. */
    val textPairs: List<TextPair>
        get() = listOf(
            TextPair("ink on ground", ink, ground),
            TextPair("ink on surface", ink, surface),
            TextPair("ink on quiet", ink, quiet),
            TextPair("ink on track", ink, track),
            TextPair("ink on pitch", ink, pitch),
            TextPair("ink on pitch band", ink, pitchBand),
            TextPair("mute on ground", mute, ground),
            TextPair("mute on surface", mute, surface),
            TextPair("mute on quiet", mute, quiet),
            TextPair("mute on track", mute, track),
            TextPair("mute on pitch", mute, pitch),
            TextPair("mute on pitch band", mute, pitchBand),
            TextPair("ground on ink", ground, ink),
            TextPair("text on orange", onOrange, orange),
        )

    companion object {
        val Dark = FootyColors(
            ground = Color(0xFF0B0C10),
            surface = Color(0xFF1A1B20),
            ink = Color(0xFFF5F5F7),
            mute = Color(0xFFA6A8B3),
            line = Color(0xFF2E3038),
            quiet = Color(0xFF24262E),
            track = Color(0xFF2A2C35),
            pitch = Color(0xFF16224A),
            pitchBand = Color(0xFF131E42),
        )
        val Light = FootyColors(
            ground = Color(0xFFF2F2F7),
            surface = Color(0xFFFFFFFF),
            ink = Color(0xFF111217),
            mute = Color(0xFF5C5E6A),
            line = Color(0xFFD1D1D6),
            quiet = Color(0xFFE5E5EA),
            track = Color(0xFFDADAE0),
            pitch = Color(0xFFDDE3ED),
            pitchBand = Color(0xFFD7DEEA),
        )
    }
}

val LocalFootyColors = staticCompositionLocalOf { FootyColors.Dark }

/**
 * Material's names for [colors]. Ink is the primary color, so switches, sliders and selected
 * things come out in ink. Orange is tertiary only, which Material's own controls never pick.
 * Error colors stay Material's.
 */
fun materialScheme(colors: FootyColors, dark: Boolean): ColorScheme = with(colors) {
    val base = if (dark) darkColorScheme() else lightColorScheme()
    base.copy(
        primary = ink,
        onPrimary = ground,
        primaryContainer = quiet,
        onPrimaryContainer = ink,
        inversePrimary = ground,
        secondary = mute,
        onSecondary = ground,
        secondaryContainer = quiet,
        onSecondaryContainer = ink,
        tertiary = orange,
        onTertiary = onOrange,
        tertiaryContainer = orange,
        onTertiaryContainer = onOrange,
        background = ground,
        onBackground = ink,
        surface = surface,
        onSurface = ink,
        surfaceVariant = quiet,
        onSurfaceVariant = mute,
        // Raised surfaces keep their own color instead of taking a tint of the primary.
        surfaceTint = surface,
        inverseSurface = ink,
        inverseOnSurface = ground,
        // A control's edge has to be seen, so it takes the mute color. Dividers take the hairline.
        outline = mute,
        outlineVariant = line,
        surfaceBright = surface,
        surfaceDim = ground,
        surfaceContainerLowest = surface,
        surfaceContainerLow = surface,
        surfaceContainer = surface,
        surfaceContainerHigh = quiet,
        surfaceContainerHighest = track,
    )
}
