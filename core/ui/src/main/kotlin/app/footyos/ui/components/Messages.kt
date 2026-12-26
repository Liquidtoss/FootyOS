package app.footyos.ui.components

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * The one place that tells the user what just happened. It lives as long as the activity,
 * so a message and its Undo survive changing screens and rotating the phone.
 */
class Messages : ViewModel() {
    val host = SnackbarHostState()
    private var showing: Job? = null

    /** Runs [action], then shows [done]. With [undo], the message offers to reverse it. */
    fun <T> confirm(done: String, undo: (suspend (T) -> Unit)? = null, action: suspend () -> T) {
        viewModelScope.launch {
            attempt {
                val result = action()
                // A second tap found nothing left to do. Keep the first message and its Undo.
                if (undo != null && result == null) return@attempt
                if (undo == null) show(done) else show(done) { undo(result) }
            }
        }
    }

    /** Replaces any message on screen, so the newest is never stuck in a queue. */
    fun show(text: String, undo: (suspend () -> Unit)? = null) {
        showing?.cancel()
        showing = viewModelScope.launch {
            val answer = host.showSnackbar(
                text,
                actionLabel = if (undo == null) null else "Undo",
                duration = if (undo == null) SnackbarDuration.Short else SnackbarDuration.Long,
            )
            if (undo != null && answer == SnackbarResult.ActionPerformed) {
                viewModelScope.launch { attempt { undo() } }
            }
        }
    }

    private suspend fun attempt(work: suspend () -> Unit) {
        try {
            work()
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: Exception) {
            show("That didn't work. Please try again.")
        }
    }
}
