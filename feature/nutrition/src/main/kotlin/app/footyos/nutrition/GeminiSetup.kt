package app.footyos.nutrition

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.footyos.ui.theme.LocalFootyColors
import app.footyos.ui.theme.QuietButton
import app.footyos.ui.theme.Space
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Whether photo estimates are on, and the steps to switch them on with the user's own Gemini key, or off again. */
@Composable
internal fun GeminiSetup(keys: GeminiKeyStore) {
    val context = LocalContext.current
    val colors = LocalFootyColors.current
    val configured by keys.configured.collectAsStateWithLifecycle()
    var expanded by remember { mutableStateOf(false) }
    // Never save the plaintext key in saved-instance state.
    var key by remember { mutableStateOf("") }
    var agreed by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val body = MaterialTheme.typography.bodyLarge
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.x8)) {
        Text("Gemini photo estimates", Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge, color = colors.ink)
        Text(
            if (configured) "Photo estimates enabled. Add meal details, then tap Estimate meal." else "Offline mode · add your own Gemini key to enable photo estimates.",
            style = body,
            color = colors.ink,
        )
        QuietButton(if (expanded) "Close setup" else "Gemini setup", { expanded = !expanded; key = "" }, enabled = !busy)
        if (expanded) {
            Text("Private installation only. Create a key in Google AI Studio using a project without billing enabled. The app cannot verify your billing tier.", style = body, color = colors.ink)
            QuietButton("Open Google AI Studio", { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://aistudio.google.com/apikey"))) })
            Text("Tapping Estimate meal sends your photo and meal details to Google. Free-tier content may be used to improve Google products and reviewed by humans. Local photo deletion does not delete Google's copies.", style = body, color = colors.ink)
            OutlinedTextField(key, { key = it }, Modifier.fillMaxWidth(), label = { Text("Gemini API key") }, visualTransformation = PasswordVisualTransformation(), singleLine = true, enabled = !busy)
            Row(verticalAlignment = Alignment.CenterVertically) {
                // Material's own colors: the theme gives its checkboxes ink, never orange.
                Checkbox(agreed, { agreed = it }, enabled = !busy)
                Text("My project has no billing enabled, and I agree to send meal photos for analysis.", Modifier.weight(1f), style = body, color = colors.ink)
            }
            QuietButton("Save key and enable", enabled = !busy && agreed && key.trim().length in 20..300, onClick = {
                busy = true
                scope.launch {
                    try {
                        withContext(Dispatchers.IO) { keys.save(key) }
                        key = ""; expanded = false; agreed = false; error = null
                    } catch (_: Exception) { error = "Could not securely save the key. Try again." }
                    finally { busy = false }
                }
            })
            if (configured) QuietButton("Remove key and disable", enabled = !busy, onClick = {
                busy = true
                scope.launch {
                    try { withContext(Dispatchers.IO) { keys.clear() }; key = ""; error = null }
                    catch (_: Exception) { error = "Could not remove the key. Try again." }
                    finally { busy = false }
                }
            })
            error?.let { Text(it, style = body, color = MaterialTheme.colorScheme.error) }
        }
    }
}
