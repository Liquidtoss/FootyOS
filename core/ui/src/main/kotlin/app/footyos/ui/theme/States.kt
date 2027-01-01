package app.footyos.ui.theme

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import app.footyos.ui.components.Load

/**
 * What a list or chart shows before it has anything: what is missing, and how to get the
 * first one. [action] adds a button that does it.
 */
@Composable
fun EmptyState(title: String, detail: String, modifier: Modifier = Modifier, action: String? = null, onAction: () -> Unit = {}) {
    val colors = LocalFootyColors.current
    Column(
        modifier.fillMaxWidth().padding(horizontal = Space.x16, vertical = Space.x32),
        verticalArrangement = Arrangement.spacedBy(Space.x8),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(title, style = MaterialTheme.typography.titleLarge, color = colors.ink, textAlign = TextAlign.Center)
        Text(detail, style = MaterialTheme.typography.bodyLarge, color = colors.mute, textAlign = TextAlign.Center)
        if (action != null) {
            Spacer(Modifier.height(Space.x8))
            QuietButton(action, onAction)
        }
    }
}

/**
 * Draws [content] once [state] holds a value. Until then it shows that the read is running,
 * and after a failed read it says so. Give [onRetry] where the read can be started again.
 */
@Composable
fun <T> Loaded(state: Load<T>, modifier: Modifier = Modifier, onRetry: (() -> Unit)? = null, content: @Composable (T) -> Unit) {
    when (state) {
        is Load.Ready -> content(state.value)
        Load.Waiting -> Waiting(modifier)
        Load.Failed ->
            if (onRetry == null) {
                EmptyState("This didn't load", "Close the app and open it again.", modifier)
            } else {
                EmptyState("This didn't load", "If it keeps happening, close the app and open it again.", modifier, action = "Try again", onAction = onRetry)
            }
    }
}

@Composable
private fun Waiting(modifier: Modifier) {
    val colors = LocalFootyColors.current
    Box(modifier.fillMaxWidth().padding(Space.x32), contentAlignment = Alignment.Center) {
        if (LocalMotion.current.reduced) {
            Text("Loading", style = MaterialTheme.typography.bodyLarge, color = colors.mute)
        } else {
            CircularProgressIndicator(color = colors.ink, trackColor = colors.track)
        }
    }
}

/**
 * Asks before a screen with unsaved changes is left. Back and a tap beside the dialog both
 * mean stay.
 */
@Composable
fun LeaveDialog(
    onStay: () -> Unit,
    onLeave: () -> Unit,
    title: String = "Leave without saving?",
    detail: String = "What you entered here will be lost.",
) {
    val colors = LocalFootyColors.current
    AlertDialog(
        onDismissRequest = onStay,
        confirmButton = { QuietButton("Leave", onLeave) },
        dismissButton = { QuietButton("Stay", onStay) },
        title = { Text(title) },
        text = { Text(detail, style = MaterialTheme.typography.bodyLarge) },
        // The surface color, so the quiet fill of the two buttons shows on it.
        containerColor = colors.surface,
        titleContentColor = colors.ink,
        textContentColor = colors.mute,
    )
}
