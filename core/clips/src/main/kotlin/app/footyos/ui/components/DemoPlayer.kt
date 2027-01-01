package app.footyos.ui.components

import android.view.TextureView
import androidx.annotation.OptIn
import androidx.annotation.RawRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import app.footyos.domain.Exercise
import app.footyos.ui.theme.LocalFootyColors
import app.footyos.ui.theme.QuietButton
import app.footyos.ui.theme.Space

/** Offline form demonstration. Playback never advances the workout timer or counts reps. */
@Composable
fun ExerciseDemo(exercise: Exercise, playing: Boolean = true) =
    DemoPlayer(remember(exercise.id) { Demo.of(exercise) }, playing)

/** Plays [demo] with its controls. One with wings starts on the left wing, or on the right one with [startRight]. */
@Composable
fun DemoPlayer(demo: Demo, playing: Boolean = true, startRight: Boolean = false) = key(demo.clip) {
    var paused by remember { mutableStateOf(false) }
    var slow by remember { mutableStateOf(false) }
    var rightWing by rememberSaveable { mutableStateOf(startRight) }
    var failed by remember { mutableStateOf(false) }
    var clip by remember { mutableIntStateOf(demo.clip) }
    Column(verticalArrangement = Arrangement.spacedBy(Space.x8)) {
        if (failed) {
            Text("The demo couldn’t play. The written cues are still available.", Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            QuietButton("Retry demo", { failed = false })
        } else {
            key(clip) {
                Clip(
                    demo.name,
                    clip,
                    running = playing && !paused,
                    speed = if (slow) 0.5f else 1f,
                    mirrored = demo.hasWings && rightWing == demo.filmedLeft,
                    onFailed = { failed = true },
                    modifier = Modifier.align(Alignment.CenterHorizontally).widthIn(max = 360.dp).fillMaxWidth().aspectRatio(1f)
                        .clip(MaterialTheme.shapes.medium),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(Space.x8)) {
                QuietButton(if (!playing) "Demo paused" else if (paused) "Play demo" else "Pause demo", { paused = !paused }, enabled = playing)
                QuietButton(if (slow) "0.5×" else "1×", { slow = !slow }, Modifier.semantics { contentDescription = if (slow) "Half speed" else "Normal speed" })
            }
            // The wing and the angle are choices: the one in ink is the one that plays.
            if (demo.hasWings) Row(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(Space.x8)) {
                QuietButton("Left wing", { rightWing = false }, selected = !rightWing)
                QuietButton("Right wing", { rightWing = true }, selected = rightWing)
            }
            if (demo.angles.isNotEmpty()) {
                FlowRow(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(Space.x8), verticalArrangement = Arrangement.spacedBy(Space.x8)) {
                    demo.angles.forEach { angle -> QuietButton(angle.label, { clip = angle.clip }, selected = clip == angle.clip) }
                }
            }
        }
        demo.muscles?.let {
            Text("Works: $it", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall)
        }
        // A paragraph to read, so it has the size and the ink of the points around it.
        Text(demo.note, style = MaterialTheme.typography.bodyLarge, color = LocalFootyColors.current.ink)
    }
}

/**
 * Only the moving picture of how [exercise] is done, for a screen that lays its own controls
 * over it. It fills the space it is given: the clip is square and stands on the bottom edge,
 * and what is left around it has the clip's own backdrop color, so no edge shows. It runs
 * while [playing], at half speed when [slow]. A clip that can't play says so and can be tried
 * again. Whoever shows this also keeps [FigureCredit] within reach.
 */
@Composable
fun ExerciseClip(exercise: Exercise, modifier: Modifier = Modifier, playing: Boolean = true, slow: Boolean = false) {
    val demo = remember(exercise.id) { Demo.of(exercise) }
    key(demo.clip) {
        var failed by remember { mutableStateOf(false) }
        if (failed) {
            Column(
                modifier.background(BACKDROP).padding(Space.x16).semantics { liveRegion = LiveRegionMode.Polite },
                verticalArrangement = Arrangement.spacedBy(Space.x16, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Black, because the backdrop is the same light gray in the dark scheme too.
                Text("The demo couldn’t play. The cue below still applies.", color = Color.Black, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
                QuietButton("Retry demo", { failed = false })
            }
        } else {
            Clip(demo.name, demo.clip, running = playing, speed = if (slow) 0.5f else 1f, mirrored = false, onFailed = { failed = true }, modifier = modifier, loadingNote = false)
        }
    }
}

/**
 * Holds a video decoder only while the app is on screen. [modifier] gives the size. The clip
 * is the largest square that fits in it, on its bottom edge.
 */
@OptIn(UnstableApi::class)
@Composable
private fun Clip(
    name: String, @RawRes clip: Int, running: Boolean, speed: Float, mirrored: Boolean, onFailed: () -> Unit, modifier: Modifier,
    loadingNote: Boolean = true,
) {
    val context = LocalContext.current
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val view = remember { TextureView(context) }
    var player by remember { mutableStateOf<ExoPlayer?>(null) }
    var position by remember { mutableLongStateOf(0L) }
    var drawn by remember { mutableStateOf(false) }
    LifecycleStartEffect(clip) {
        val listener = object : Player.Listener {
            override fun onRenderedFirstFrame() { drawn = true }
            override fun onPlayerError(error: PlaybackException) = onFailed()
        }
        // Some older phones' first choice of decoder fails, but another one works.
        val renderers = DefaultRenderersFactory(context).setEnableDecoderFallback(true)
        val opened = ExoPlayer.Builder(context, renderers).build().apply {
            repeatMode = Player.REPEAT_MODE_ONE
            addListener(listener)
            // Once per player: attaching again makes a paused clip jump ahead.
            setVideoTextureView(view)
            setMediaItem(MediaItem.fromUri("android.resource://${context.packageName}/$clip"), position)
            prepare()
        }
        player = opened
        onStopOrDispose {
            position = opened.currentPosition
            player = null
            // A slow release reports an error, which must not look like a broken clip.
            opened.removeListener(listener)
            opened.release()
        }
    }
    LaunchedEffect(player, running, lifecycle) {
        player?.playWhenReady = running && lifecycle.isAtLeast(Lifecycle.State.RESUMED)
    }
    LaunchedEffect(player, speed) { player?.setPlaybackSpeed(speed) }
    Box(modifier.background(BACKDROP).semantics { contentDescription = "Demonstration: $name" }) {
        AndroidView(factory = { view }, modifier = Modifier.align(Alignment.BottomCenter).aspectRatio(1f), update = { it.scaleX = if (mirrored) -1f else 1f })
        // Until the first frame is there, the backdrop hides the empty view.
        if (!drawn) Box(Modifier.matchParentSize().background(BACKDROP)) {
            if (loadingNote) Text("Loading demo…", Modifier.align(Alignment.Center), color = Color.Black)
        }
    }
}

/** The plain colour behind the figure in every clip. */
private val BACKDROP = Color(0xFFD7D7D7)
