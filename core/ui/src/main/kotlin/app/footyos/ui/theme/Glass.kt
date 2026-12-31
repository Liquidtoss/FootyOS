package app.footyos.ui.theme

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot

// How much of the ground color lies over the blur. Text on glass stays readable over
// anything, from a white picture to a black one.
private const val TINT = 0.72f

/** The see-through color of glass, also used alone where there is no blur. */
internal val FootyColors.glassTint: Color get() = ground.copy(alpha = TINT)

/** The picture a [GlassHost] keeps of what is behind its glass, and where that picture starts. */
private class Backdrop(val picture: GraphicsLayer) {
    var origin by mutableStateOf(Offset.Zero)
}

private val LocalBackdrop = staticCompositionLocalOf<Backdrop?> { null }

/**
 * Puts [front] over [behind] and keeps a picture of [behind], so every [Glass] in [front] can
 * blur the part of it that lies under it. The glass belongs in [front]: glass inside [behind]
 * would have to blur itself.
 */
@Composable
fun GlassHost(modifier: Modifier = Modifier, behind: @Composable BoxScope.() -> Unit, front: @Composable BoxScope.() -> Unit) {
    val picture = rememberGraphicsLayer()
    val backdrop = remember(picture) { Backdrop(picture) }
    Box(modifier.onGloballyPositioned { backdrop.origin = it.positionInRoot() }) {
        Box(
            Modifier.drawWithContent {
                picture.record { this@drawWithContent.drawContent() }
                drawLayer(picture)
            },
            content = behind,
        )
        CompositionLocalProvider(LocalBackdrop provides backdrop) { front() }
    }
}

/**
 * A pane that shows what is behind it, blurred and tinted. Only the tab bar and [IconChip]
 * are glass. Blur needs Android 12. Below that, with [blur] false, or outside a [GlassHost],
 * the pane is a solid surface instead.
 */
@Composable
fun Glass(
    modifier: Modifier = Modifier,
    shape: Shape = RectangleShape,
    blur: Boolean = Build.VERSION.SDK_INT >= 31,
    contentAlignment: Alignment = Alignment.TopStart,
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = LocalFootyColors.current
    val backdrop = LocalBackdrop.current
    if (!blur || backdrop == null) {
        Box(modifier.clip(shape).background(colors.surface), contentAlignment, content = content)
        return
    }
    var place by remember { mutableStateOf(Offset.Zero) }
    Box(modifier.onGloballyPositioned { place = it.positionInRoot() }.clip(shape), contentAlignment) {
        Box(
            Modifier
                .matchParentSize()
                .graphicsLayer {
                    val radius = Space.x24.toPx()
                    // Clamped at the edge, so the rim of the pane doesn't fade out.
                    renderEffect = BlurEffect(radius, radius, TileMode.Clamp)
                    clip = true
                }
                .drawBehind {
                    val shift = backdrop.origin - place
                    translate(shift.x, shift.y) { drawLayer(backdrop.picture) }
                },
        )
        Box(Modifier.matchParentSize().background(colors.glassTint))
        content()
    }
}
