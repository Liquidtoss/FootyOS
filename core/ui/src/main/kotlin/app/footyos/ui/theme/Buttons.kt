package app.footyos.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

internal val Target = ControlRules.TARGET_DP.dp

/**
 * The one thing a screen is for. Use it once on a screen. It is the only control in orange,
 * and it fills the width it is given.
 */
@Composable
fun MainButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val scheme = MaterialTheme.colorScheme
    val colors = LocalFootyColors.current
    Box(
        modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = ControlRules.MAIN_BUTTON_DP.dp)
            .pressable(MaterialTheme.shapes.medium, enabled, onClick = onClick)
            .background(if (enabled) scheme.tertiary else colors.quiet)
            .padding(horizontal = Space.x24, vertical = Space.x8),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            style = MaterialTheme.typography.titleMedium,
            color = if (enabled) scheme.onTertiary else colors.mute,
            textAlign = TextAlign.Center,
        )
    }
}

/**
 * Any other button with words on it. It is as wide as its words unless told otherwise.
 * Give [selected] where it is one of a few choices side by side: the chosen one is in ink,
 * and a screen reader hears which one that is.
 */
@Composable
fun QuietButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, selected: Boolean? = null) {
    val colors = LocalFootyColors.current
    val chosen = selected == true
    Box(
        modifier
            .defaultMinSize(minWidth = Target, minHeight = Target)
            .pressable(MaterialTheme.shapes.medium, enabled, onClick = onClick)
            .then(if (selected == null) Modifier else Modifier.semantics { this.selected = chosen })
            .background(if (chosen) colors.ink else colors.quiet)
            .padding(horizontal = Space.x16, vertical = Space.x8),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelLarge,
            color = if (chosen) colors.ground else if (enabled) colors.ink else colors.mute,
            textAlign = TextAlign.Center,
        )
    }
}

/**
 * A small square button of glass that lies over a picture or the pitch. [label] is what a
 * screen reader says for it. Set [plain] where the blur has nothing to work on, such as over
 * a playing clip: the chip then gets a see-through tint without blur.
 */
@Composable
fun IconChip(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier, plain: Boolean = false) {
    IconChip(label, onClick, modifier, plain) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(Space.x24))
    }
}

/** An [IconChip] around anything short, such as "1×". */
@Composable
fun IconChip(label: String, onClick: () -> Unit, modifier: Modifier = Modifier, plain: Boolean = false, content: @Composable () -> Unit) {
    val colors = LocalFootyColors.current
    val shape = MaterialTheme.shapes.medium
    val chip = modifier
        .defaultMinSize(minWidth = Target, minHeight = Target)
        .pressable(shape, onClick = onClick)
        .semantics { contentDescription = label }
    val inside = @Composable {
        CompositionLocalProvider(LocalContentColor provides colors.ink) {
            ProvideTextStyle(MaterialTheme.typography.labelLarge, content)
        }
    }
    if (plain) {
        Box(chip.background(colors.glassTint), contentAlignment = Alignment.Center) { inside() }
    } else {
        Glass(chip, shape, contentAlignment = Alignment.Center) { inside() }
    }
}
