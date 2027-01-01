package app.footyos.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.footyos.ui.theme.LocalFootyColors
import app.footyos.ui.theme.QuietButton
import app.footyos.ui.theme.Space

/** The clip of a move on the pitch, which opens on the left wing, or on the right one with [startRight]. */
@Composable
fun DemoDialog(demo: Demo, startRight: Boolean = false, onDismiss: () -> Unit) {
    val colors = LocalFootyColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        // As wide as the dialog, like the buttons of the other dialogs.
        confirmButton = { QuietButton("Close", onDismiss, Modifier.fillMaxWidth()) },
        title = { Text(demo.name) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Space.x8)) {
                DemoPlayer(demo, startRight = startRight)
                FigureCredit()
            }
        },
        // The surface color, so the quiet fill of the button shows on it.
        containerColor = colors.surface,
        titleContentColor = colors.ink,
        textContentColor = colors.ink,
    )
}
