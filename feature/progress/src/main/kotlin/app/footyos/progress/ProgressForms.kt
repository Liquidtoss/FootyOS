package app.footyos.progress

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.footyos.domain.Limits
import app.footyos.domain.decimalText
import app.footyos.ui.theme.IconChip
import app.footyos.ui.theme.LocalFootyColors
import app.footyos.ui.theme.MainButton
import app.footyos.ui.theme.Space

/** Today's weight. [onSave] gets it in kilograms once it is one a person can have. */
@Composable
internal fun WeighInPage(saving: Boolean, onBack: () -> Unit, onSave: (Double) -> Unit) {
    var typed by rememberSaveable { mutableStateOf("") }
    val kilograms = ProgressText.number(typed, Limits.weightKg)
    FormPage(
        title = "Add a weigh-in",
        detail = "One weigh-in counts for each day. A second one today takes the place of the first.",
        button = "Save weigh-in",
        saving = saving,
        ready = kilograms != null,
        onBack = onBack,
        onSave = { kilograms?.let(onSave) },
    ) {
        NumberField(
            label = "Weight, kg",
            text = typed,
            onText = { typed = it },
            enabled = !saving,
            // Two digits can still become a weight. From the third on, what stands there is judged.
            error = "Enter a weight from 30 to 300 kg.".takeIf { typed.length > 2 && kilograms == null },
        )
    }
}

/**
 * A sprint and jump test: up to three sprint times and one jump. [onSave] gets the 10, 20 and
 * 30 metre times in seconds and the jump in centimetres, each null when it was left empty.
 */
@Composable
internal fun TestPage(saving: Boolean, onBack: () -> Unit, onSave: (Double?, Double?, Double?, Double?) -> Unit) {
    var sprint10 by rememberSaveable { mutableStateOf("") }
    var sprint20 by rememberSaveable { mutableStateOf("") }
    var sprint30 by rememberSaveable { mutableStateOf("") }
    var jump by rememberSaveable { mutableStateOf("") }
    val sprints = listOf(sprint10, sprint20, sprint30)
    fun seconds(typed: String) = ProgressText.number(typed, Limits.sprintSeconds)
    fun sprintError(typed: String) = "Enter 0.5 to 30 seconds.".takeIf { typed.isNotBlank() && seconds(typed) == null }
    val jumpCm = ProgressText.number(jump, Limits.jumpCm)
    val jumpError = "Enter 20 to 400 cm.".takeIf { jump.isNotBlank() && jumpCm == null }
    // One result is enough for a test, and nothing that was typed may be out of range.
    val ready = (sprints + jump).any { it.isNotBlank() } && sprints.all { sprintError(it) == null } && jumpError == null
    FormPage(
        title = "Add a test",
        detail = "Fill in what you measured today. One result is enough.",
        button = "Save test",
        saving = saving,
        ready = ready,
        onBack = onBack,
        onSave = { onSave(seconds(sprint10), seconds(sprint20), seconds(sprint30), jumpCm) },
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(Space.x8)) {
            NumberField("10 m sprint, s", sprint10, { sprint10 = it }, Modifier.weight(1f), enabled = !saving, error = sprintError(sprint10))
            NumberField("20 m sprint, s", sprint20, { sprint20 = it }, Modifier.weight(1f), enabled = !saving, error = sprintError(sprint20))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Space.x8)) {
            NumberField("30 m sprint, s", sprint30, { sprint30 = it }, Modifier.weight(1f), enabled = !saving, error = sprintError(sprint30))
            NumberField("Broad jump, cm", jump, { jump = it }, Modifier.weight(1f), enabled = !saving, error = jumpError)
        }
    }
}

/**
 * The frame both forms share: the way back, a title, a line that says what to enter, the
 * [fields], and the page's one button under them. Back leaves without saving.
 */
@Composable
private fun FormPage(
    title: String,
    detail: String,
    button: String,
    saving: Boolean,
    ready: Boolean,
    onBack: () -> Unit,
    onSave: () -> Unit,
    fields: @Composable () -> Unit,
) {
    val colors = LocalFootyColors.current
    BackHandler(onBack = onBack)
    // The keyboard pushes the button up with it.
    Column(Modifier.fillMaxSize().imePadding()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = Space.x16)) {
            IconChip(Icons.AutoMirrored.Filled.ArrowBack, "Back to Progress", onBack, Modifier.padding(vertical = Space.x8))
            Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineLarge, color = colors.ink)
            Spacer(Modifier.height(Space.x8))
            Text(detail, style = MaterialTheme.typography.bodyLarge, color = colors.mute)
            Spacer(Modifier.height(Space.x24))
            Column(verticalArrangement = Arrangement.spacedBy(Space.x16)) { fields() }
            Spacer(Modifier.height(Space.x16))
        }
        MainButton(if (saving) "Saving" else button, onSave, Modifier.padding(Space.x16), enabled = ready && !saving)
    }
}

/**
 * A field for one number, with its [label] above it and the number keys under it. A comma
 * typed as the decimal mark becomes a point. [error] shows under the field and says what it takes.
 */
@Composable
private fun NumberField(
    label: String,
    text: String,
    onText: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    error: String? = null,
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
            onValueChange = { onText(decimalText(it).take(MOST_CHARACTERS)) },
            modifier = Modifier.fillMaxWidth().semantics {
                contentDescription = label
                if (error != null) error(error)
            },
            enabled = enabled,
            textStyle = style.copy(color = if (enabled) colors.ink else colors.mute),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            interactionSource = touches,
            cursorBrush = SolidColor(colors.ink),
            decorationBox = { field ->
                Box(
                    Modifier
                        .defaultMinSize(minHeight = Space.x48)
                        .clip(shape)
                        .background(colors.quiet)
                        // A wrong number is marked by a heavier edge and by the words under it, not by a color alone.
                        .border(if (error != null) Space.x4 else 1.dp, if (focused || error != null) colors.ink else colors.line, shape)
                        .padding(horizontal = Space.x16, vertical = Space.x8),
                    contentAlignment = Alignment.CenterStart,
                ) { field() }
            },
        )
        // The field has said it already, so a screen reader passes over the line.
        if (error != null) Text(error, Modifier.clearAndSetSemantics { }, style = MaterialTheme.typography.bodyMedium, color = colors.ink)
    }
}

// Room for a number such as 104.25, and no more.
private const val MOST_CHARACTERS = 6
