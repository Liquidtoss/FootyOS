package app.footyos.ui.theme

import android.content.ContentResolver
import android.provider.Settings
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect

private val FootyShapes = Shapes(
    extraSmall = RoundedCornerShape(Space.x4),
    small = RoundedCornerShape(Space.x8),
    medium = RoundedCornerShape(Space.x16),
    large = RoundedCornerShape(Space.x24),
    extraLarge = RoundedCornerShape(Space.x32),
)

/** The app's look. Light or dark follows the phone, and so does switching animations off. */
@Composable
fun FootyOsTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val colors = if (dark) FootyColors.Dark else FootyColors.Light
    CompositionLocalProvider(LocalFootyColors provides colors, LocalMotion provides motionSetting()) {
        MaterialTheme(
            colorScheme = remember(colors, dark) { materialScheme(colors, dark) },
            shapes = FootyShapes,
            typography = FootyTypography,
            content = content,
        )
    }
}

// Read again each time the app comes back to the front, because the setting lives outside it.
@Composable
private fun motionSetting(): MotionSetting {
    val resolver = LocalContext.current.contentResolver
    var reduced by remember(resolver) { mutableStateOf(animationsOff(resolver)) }
    LifecycleResumeEffect(resolver) {
        reduced = animationsOff(resolver)
        onPauseOrDispose { }
    }
    return remember(reduced) { MotionSetting(reduced) }
}

private fun animationsOff(resolver: ContentResolver): Boolean =
    Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
