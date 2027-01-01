package app.footyos.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import app.footyos.domain.Exercise
import app.footyos.ui.theme.LocalFootyColors
import app.footyos.ui.theme.QuietButton
import app.footyos.ui.theme.Space

/**
 * How [exercise] is done: its clip, what to watch for and a longer video elsewhere.
 * With [onRecords] it also has a button that leads to the exercise's personal bests.
 */
@Composable
fun ExerciseReferenceDialog(
    exercise: Exercise,
    onRecords: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val uriHandler = LocalUriHandler.current
    val colors = LocalFootyColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { QuietButton("Close", onDismiss, Modifier.fillMaxWidth()) },
        title = { Text(exercise.name) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Space.x16),
            ) {
                ExerciseDemo(exercise)
                // "3 × 8–12 a side" reads better in a line of text than the catalogue's "/ side".
                Text(exercise.prescription.replace(" / ", " a "), style = MaterialTheme.typography.titleMedium, color = colors.ink)
                Points("Form cues", exercise.cues)
                Points("Avoid", exercise.mistakes)
                // One under the other and as wide as the dialog, so that their words fit on a line.
                Column(verticalArrangement = Arrangement.spacedBy(Space.x8)) {
                    if (onRecords != null) QuietButton("Personal bests and history", onRecords, Modifier.fillMaxWidth())
                    QuietButton("Watch the full video, ${exercise.reference.source}", { uriHandler.openUri(exercise.reference.url) }, Modifier.fillMaxWidth())
                }
                FigureCredit()
            }
        },
        // The surface color, so the quiet fill of the buttons shows on it.
        containerColor = colors.surface,
        titleContentColor = colors.ink,
        textContentColor = colors.mute,
    )
}

/** A short list under its own heading, one point to a line. */
@Composable
private fun Points(title: String, points: List<String>) {
    val colors = LocalFootyColors.current
    Column(verticalArrangement = Arrangement.spacedBy(Space.x8)) {
        Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium, color = colors.ink)
        points.forEach { Text(it, style = MaterialTheme.typography.bodyLarge, color = colors.ink) }
    }
}
