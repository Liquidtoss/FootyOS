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

@Composable
fun ExerciseReferenceDialog(
    exercise: Exercise,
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
                Exercise3DViewer(exercise)
                Text(exercise.prescription, color = MaterialTheme.colorScheme.primary)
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
                    "Rotate the 3D demonstration to inspect form. Use the reference video for full setup and technique.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
    )
}
