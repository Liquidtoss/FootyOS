package app.footyos.nutrition

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.footyos.ui.theme.LocalFootyColors
import app.footyos.ui.theme.Space

/**
 * A field to type in, with its [label] above it. [example] shows while it is empty. With
 * [number] it brings up the number keys. It grows from [lines] to [mostLines] lines.
 */
@Composable
internal fun FoodField(
    label: String,
    text: String,
    onText: (String) -> Unit,
    modifier: Modifier = Modifier,
    example: String = "",
    enabled: Boolean = true,
    number: Boolean = false,
    lines: Int = 1,
    mostLines: Int = lines,
) {
    val colors = LocalFootyColors.current
    val shape = MaterialTheme.shapes.medium
    val style = MaterialTheme.typography.bodyLarge
    val touches = remember { MutableInteractionSource() }
    val focused by touches.collectIsFocusedAsState()
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Space.x4)) {
        // For the eye. A screen reader gets the label with the field itself.
        Text(label, Modifier.clearAndSetSemantics { }, style = MaterialTheme.typography.bodyMedium, color = colors.mute)
        BasicTextField(
            value = text,
            onValueChange = onText,
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = label },
            enabled = enabled,
            textStyle = style.copy(color = if (enabled) colors.ink else colors.mute),
            keyboardOptions = if (number) {
                KeyboardOptions(keyboardType = KeyboardType.Number)
            } else {
                KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)
            },
            singleLine = mostLines == 1,
            minLines = lines,
            maxLines = mostLines,
            interactionSource = touches,
            cursorBrush = SolidColor(colors.ink),
            decorationBox = { field ->
                Box(
                    Modifier
                        .defaultMinSize(minHeight = Space.x48)
                        .clip(shape)
                        // The quiet fill reads on the page and on a panel alike.
                        .background(colors.quiet)
                        .border(1.dp, if (focused) colors.ink else colors.line, shape)
                        .padding(horizontal = Space.x16, vertical = Space.x8),
                    contentAlignment = if (mostLines == 1) Alignment.CenterStart else Alignment.TopStart,
                ) {
                    if (text.isEmpty() && example.isNotEmpty()) Text(example, style = style, color = colors.mute, maxLines = lines)
                    field()
                }
            },
        )
    }
}
