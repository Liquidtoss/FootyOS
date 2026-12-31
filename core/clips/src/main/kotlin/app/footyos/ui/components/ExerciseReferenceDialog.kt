package app.footyos.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import app.footyos.domain.Exercise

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
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
        title = { Text(exercise.name) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                ExerciseDemo(exercise)
                Text(exercise.prescription, color = MaterialTheme.colorScheme.primary)
                if (onRecords != null) {
                    OutlinedButton(onClick = onRecords, modifier = Modifier.fillMaxWidth()) { Text("Personal bests and history") }
                }
                Text("Form cues", style = MaterialTheme.typography.titleSmall)
                exercise.cues.forEach { Text("• $it") }
                Text("Avoid", style = MaterialTheme.typography.titleSmall)
                exercise.mistakes.forEach { Text("• $it") }
                OutlinedButton(
                    onClick = { uriHandler.openUri(exercise.reference.url) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Watch reference • ${exercise.reference.source}")
                }
                Text(
                    "Use the reference video for full setup and technique.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FigureCredit()
            }
        },
    )
}
