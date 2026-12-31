package app.footyos.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/**
 * A whole number with a button to either side of it. It stays within [min] and [max], and a
 * button that can go no further is dimmed. [text] is how the number reads, such as "53 lb".
 * A press moves the number by [step].
 */
@Composable
fun Stepper(
    label: String,
    value: Int,
    min: Int,
    max: Int,
    onValue: (Int) -> Unit,
    modifier: Modifier = Modifier,
    step: Int = 1,
    stacked: Boolean = false,
    text: String = value.toString(),
) {
    Stepper(
        label = label,
        text = text,
        onStep = { direction -> onValue(ControlRules.step(value, direction * step, min, max)) },
        modifier = modifier,
        stacked = stacked,
        canLess = value > min,
        canMore = value < max,
    )
}

/**
 * The same control for a value kept somewhere else: [onStep] gets -1 or +1 and the owner
 * works out the new value. In a row the label stands left of the buttons. [stacked] puts
 * the label and a larger number above them, for a few steppers side by side.
 */
@Composable
fun Stepper(
    label: String,
    text: String,
    onStep: (Int) -> Unit,
    modifier: Modifier = Modifier,
    stacked: Boolean = false,
    canLess: Boolean = true,
    canMore: Boolean = true,
) {
    val name = label.lowercase()
    val less = @Composable { StepButton(Icons.Rounded.Remove, "Less $name", canLess) { onStep(-1) } }
    val more = @Composable { StepButton(Icons.Rounded.Add, "More $name", canMore) { onStep(+1) } }
    val spoken = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
    if (stacked) {
        Column(modifier, verticalArrangement = Arrangement.spacedBy(Space.x4), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Text(text, spoken, style = MaterialTheme.typography.displaySmall, maxLines = 1)
            Row(horizontalArrangement = Arrangement.spacedBy(Space.x4)) {
                less()
                more()
            }
        }
    } else {
        Row(modifier, horizontalArrangement = Arrangement.spacedBy(Space.x8), verticalAlignment = Alignment.CenterVertically) {
            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            less()
            // Wide enough for "120 lb", so the buttons stay put while the number changes.
            Text(text, spoken.widthIn(min = 80.dp), style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center, maxLines = 1)
            more()
        }
    }
}

@Composable
private fun StepButton(icon: ImageVector, says: String, enabled: Boolean, onClick: () -> Unit) {
    val colors = LocalFootyColors.current
    Box(
        Modifier
            .size(Target)
            .pressable(MaterialTheme.shapes.medium, enabled, onClick)
            .background(colors.quiet)
            .semantics { contentDescription = says },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(Space.x24), tint = if (enabled) colors.ink else colors.mute)
    }
}
