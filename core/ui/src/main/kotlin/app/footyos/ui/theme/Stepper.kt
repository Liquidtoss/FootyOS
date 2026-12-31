package app.footyos.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.footyos.domain.decimalText
import kotlin.math.roundToInt

/**
 * What lets a stepper's number be typed in: the number as it stands, the least and the most it
 * may be, and whether it may have a [decimal] part, as a load of 44.5 has. [unit] is written
 * after the limits, as in "0 to 2000 lb". [onTyped] gets the number once it is within them.
 */
class TypedEntry(
    val value: Double,
    val min: Double,
    val max: Double,
    val decimal: Boolean = false,
    val unit: String = "",
    val onTyped: (Double) -> Unit,
)

/**
 * A whole number with a button to either side of it. It stays within [min] and [max], and a
 * button that can go no further is dimmed. [text] is how the number reads, such as "53 lb".
 * A press moves the number by [step], and a button that is held keeps moving it. A tap on the
 * number opens a field to type any whole number from [min] to [max] in, with [unit] named
 * beside the limits.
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
    unit: String = "",
) {
    Stepper(
        label = label,
        text = text,
        onStep = { direction -> onValue(ControlRules.step(value, direction * step, min, max)) },
        modifier = modifier,
        stacked = stacked,
        canLess = value > min,
        canMore = value < max,
        typed = TypedEntry(value.toDouble(), min.toDouble(), max.toDouble(), unit = unit) { onValue(it.roundToInt()) },
    )
}

/**
 * The same control for a value kept somewhere else: [onStep] gets -1 or +1 and the owner
 * works out the new value. In a row the label stands left of the buttons. [stacked] puts
 * the label and a larger number above them, for a few steppers side by side. With [typed]
 * a tap on the number opens a field to type it in exactly.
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
    typed: TypedEntry? = null,
) {
    val name = label.lowercase()
    val less = @Composable { StepButton(Icons.Rounded.Remove, "Less $name", canLess) { onStep(-1) } }
    val more = @Composable { StepButton(Icons.Rounded.Add, "More $name", canMore) { onStep(+1) } }
    var typing by rememberSaveable { mutableStateOf(false) }
    val spoken = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
    // Around the number, so a tap on it has the room of any other touch target.
    val number = if (typed == null) Modifier else Modifier.typeable("type $name in") { typing = true }
    if (stacked) {
        Column(modifier, verticalArrangement = Arrangement.spacedBy(Space.x4), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Box(number, contentAlignment = Alignment.Center) {
                Text(text, spoken, style = MaterialTheme.typography.displaySmall, maxLines = 1)
            }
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
            Box(number.widthIn(min = 80.dp), contentAlignment = Alignment.Center) {
                Text(text, spoken, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center, maxLines = 1)
            }
            more()
        }
    }
    if (typing && typed != null) TypedDialog(label, typed) { typing = false }
}

/**
 * Makes the number of a stepper something to tap, at least as large as any other touch target.
 * It is no button to look at: it takes the quiet fill while a finger is on it, and a ring
 * while a keyboard has it. A screen reader says "double tap to [does]".
 */
@Composable
private fun Modifier.typeable(does: String, onClick: () -> Unit): Modifier {
    val colors = LocalFootyColors.current
    val shape = MaterialTheme.shapes.medium
    val touches = remember { MutableInteractionSource() }
    val pressed by touches.collectIsPressedAsState()
    val focused by touches.collectIsFocusedAsState()
    return this
        .defaultMinSize(minWidth = Target, minHeight = Target)
        .clip(shape)
        .then(if (pressed) Modifier.background(colors.quiet) else Modifier)
        .then(if (focused) Modifier.border(Space.x4, colors.ink, shape) else Modifier)
        .clickable(interactionSource = touches, indication = null, onClickLabel = does, role = Role.Button, onClick = onClick)
}

/**
 * The small page a stepper's number is typed on: one field that opens with the number as it
 * stands, marked, so the first key replaces it. "Set" takes a number within the limits and
 * closes. Anything else leaves it dimmed, with the limits written under the field.
 */
@Composable
private fun TypedDialog(label: String, entry: TypedEntry, onClose: () -> Unit) {
    val colors = LocalFootyColors.current
    val shape = MaterialTheme.shapes.medium
    val style = MaterialTheme.typography.headlineMedium
    val start = remember { ControlRules.typedText(entry.value, entry.decimal) }
    var field by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue(start, TextRange(0, start.length))) }
    val number = ControlRules.typed(field.text, entry.min, entry.max, entry.decimal)
    val limits = listOf(ControlRules.typedText(entry.min, entry.decimal), "to", ControlRules.typedText(entry.max, entry.decimal), entry.unit)
        .filter(String::isNotEmpty).joinToString(" ")
    val focus = remember { FocusRequester() }

    fun set() {
        val wanted = number ?: return
        entry.onTyped(wanted)
        onClose()
    }

    AlertDialog(
        onDismissRequest = onClose,
        confirmButton = { QuietButton("Set", ::set, enabled = number != null) },
        dismissButton = { QuietButton("Cancel", onClose) },
        title = { Text(label) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Space.x8)) {
                // The field is what the page is for, so it has the cursor, and the keys, as it opens.
                LaunchedEffect(focus) {
                    // One frame on, when the page's own window is there to take the keys.
                    withFrameNanos { }
                    focus.requestFocus()
                }
                BasicTextField(
                    value = field,
                    onValueChange = { next ->
                        val kept = (if (entry.decimal) decimalText(next.text) else next.text.filter(Char::isDigit)).take(ControlRules.TYPED_MOST)
                        // Where a key was refused, the cursor goes to the end of what is left.
                        field = if (kept == next.text) next else TextFieldValue(kept, TextRange(kept.length))
                    },
                    modifier = Modifier.fillMaxWidth().focusRequester(focus).semantics {
                        contentDescription = label
                        if (number == null) error("Enter $limits.")
                    },
                    textStyle = style.copy(color = colors.ink),
                    keyboardOptions = KeyboardOptions(keyboardType = if (entry.decimal) KeyboardType.Decimal else KeyboardType.Number, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { set() }),
                    singleLine = true,
                    cursorBrush = SolidColor(colors.ink),
                    decorationBox = { inner ->
                        Box(
                            Modifier
                                .defaultMinSize(minHeight = Target)
                                .clip(shape)
                                .background(colors.quiet)
                                // A number that can't be set is marked by a heavier edge and by the words under it, not by a color alone.
                                .border(if (number == null) Space.x4 else 1.dp, colors.ink, shape)
                                .padding(horizontal = Space.x16, vertical = Space.x8),
                            contentAlignment = Alignment.CenterStart,
                        ) { inner() }
                    },
                )
                Text("From $limits.", style = MaterialTheme.typography.bodyLarge)
            }
        },
        // The surface color, so the quiet fill of the field and the two buttons shows on it.
        containerColor = colors.surface,
        titleContentColor = colors.ink,
        textContentColor = colors.mute,
    )
}

@Composable
private fun StepButton(icon: ImageVector, says: String, enabled: Boolean, onClick: () -> Unit) {
    val colors = LocalFootyColors.current
    Box(
        Modifier
            .size(Target)
            .pressable(MaterialTheme.shapes.medium, enabled, repeats = true, onClick = onClick)
            .background(colors.quiet)
            .semantics { contentDescription = says },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(Space.x24), tint = if (enabled) colors.ink else colors.mute)
    }
}
