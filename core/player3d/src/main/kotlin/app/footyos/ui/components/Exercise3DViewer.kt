package app.footyos.ui.components

import android.app.ActivityManager
import android.content.Context
import android.content.ContextWrapper
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import app.footyos.domain.Exercise
import io.github.sceneview.Scene
import io.github.sceneview.math.Position
import io.github.sceneview.rememberCameraManipulator
import io.github.sceneview.rememberCameraNode
import io.github.sceneview.rememberView
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.awaitCancellation
import kotlin.math.abs

/** Offline form demonstration. Playback never advances the workout timer or counts reps. */
@Composable
fun Exercise3DViewer(exercise: Exercise, playing: Boolean = true) =
    DemoViewer(remember(exercise.id) { Demo.of(exercise) }, playing)

@Composable
fun DemoViewer(demo: Demo, playing: Boolean = true) = key(demo.id) { DemoScene(demo, playing) }

private sealed interface Loading3D {
    data object Working : Loading3D
    data object Failed : Loading3D
    class Ready(val figure: Figure3D) : Loading3D
}

@Composable
private fun DemoScene(firstSide: Demo, playing: Boolean) {
    var mirrored by remember { mutableStateOf(false) }
    val demo = firstSide.otherSide?.takeIf { mirrored } ?: firstSide
    var paused by remember { mutableStateOf(false) }
    var slow by remember { mutableStateOf(false) }
    var cameraPreset by remember { mutableIntStateOf(0) }
    var cameraRevision by remember { mutableIntStateOf(0) }
    var retry by remember { mutableIntStateOf(0) }
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val running = playing && !paused && lifecycleState.isAtLeast(Lifecycle.State.RESUMED)
    val context = LocalContext.current
    var loading by remember { mutableStateOf<Loading3D>(Loading3D.Working) }
    LaunchedEffect(retry) {
        var figure: Figure3D? = null
        try {
            Figure3D.load(context, firstSide) {
                figure = it
                loading = Loading3D.Ready(it)
            }
            awaitCancellation()
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: Exception) {
            loading = Loading3D.Failed
        } finally {
            // After the scene has let go of it.
            figure?.let { Handler(Looper.getMainLooper()).post(it::close) }
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        when (val state = loading) {
            Loading3D.Failed -> {
                Text("3D preview couldn’t load. The form cues and reference video are still available.")
                TextButton(onClick = { loading = Loading3D.Working; retry++ }) { Text("Retry 3D preview") }
            }
            else -> {
                Box(Modifier.fillMaxWidth().height(300.dp)) {
                    var drawn by remember { mutableStateOf(false) }
                    if (state is Loading3D.Ready) {
                        FigureScene(demo, state.figure, running, if (slow) 0.5f else 1f, cameraPreset, cameraRevision) { drawn = true }
                    }
                    if (!drawn) Text("Loading 3D…", Modifier.align(Alignment.Center))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(enabled = playing, onClick = { paused = !paused }) {
                        Text(if (!playing) "Demo paused" else if (paused) "Play demo" else "Pause demo")
                    }
                    TextButton(onClick = { slow = !slow }) { Text(if (slow) "0.5×" else "1×") }
                    TextButton(onClick = { cameraPreset = 0; cameraRevision++ }) { Text("Reset view") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = { cameraPreset = 1; cameraRevision++ }) { Text("Side") }
                    TextButton(onClick = { cameraPreset = 2; cameraRevision++ }) { Text("Front") }
                    TextButton(onClick = { cameraPreset = 4; cameraRevision++ }) { Text("Back") }
                    TextButton(onClick = { cameraPreset = 3; cameraRevision++ }) { Text("Top") }
                }
                demo.sides?.let { (first, second) ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = !mirrored, onClick = { mirrored = false }, label = { Text(first) })
                        FilterChip(selected = mirrored, onClick = { mirrored = true }, label = { Text(second) })
                    }
                }
            }
        }
        Text("Drag sideways to rotate • pinch to zoom", style = MaterialTheme.typography.labelSmall)
        if (demo.muscles.isNotEmpty()) {
            Text("Works: ${demo.muscles.joinToString().replace('_', ' ')}", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall)
        }
        Text(demo.note, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun FigureScene(
    demo: Demo,
    figure: Figure3D,
    running: Boolean,
    speed: Float,
    cameraPreset: Int,
    cameraRevision: Int,
    onDrawn: () -> Unit,
) {
    val stage = figure.stage
    val isRunning by rememberUpdatedState(running)
    val currentSpeed by rememberUpdatedState(speed)
    // The first frame ever drawn waits for the driver to build its shaders, which can take seconds.
    var firstFrame by remember { mutableStateOf(false) }
    if (firstFrame) LaunchedEffect(figure) { stage.driverIdle(); onDrawn() }
    // Outside the camera key: changing views never restarts a rep.
    val clock = remember(figure, demo) { PlaybackClock() }
    LaunchedEffect(figure, demo) { figure.show(demo) }
    // A drill that travels can't loop, so it fades out at the finish and back in at the start.
    // A paused one is always shown in full.
    var cover by remember { mutableFloatStateOf(0f) }
    val coverColor = MaterialTheme.colorScheme.surface
    // Assets use metres with the mat at y=0. Aim at the athlete,
    // not the ground; bind-pose bounds include oversized equipment.
    val target = Position(0f, if (demo.onFloor) .45f else if (demo.clip != null) .88f else 1f, 0f)
    val distance = demo.distance
    val home = when (cameraPreset) {
        1 -> Position(distance, target.y + .25f, 0f)
        2 -> Position(0f, target.y + .25f, distance)
        4 -> Position(-distance * .35f, target.y + .35f, -distance * .93f)
        // Not straight down, where the camera would lose its sense of up.
        3 -> Position(0f, target.y + distance, .3f)
        else -> Position(distance * .7f, target.y + if (demo.onFloor) 1.8f else .8f, distance * .7f)
    }
    val camera = rememberCameraNode(stage.engine) {
        position = home
        lookAt(target)
    }
    LaunchedEffect(cameraRevision) {
        camera.position = home
        camera.lookAt(target)
    }
    val manipulator = key(cameraRevision) { rememberCameraManipulator(home, target) }
    val context = LocalContext.current
    val softShading = remember(context) { hasMemoryForSoftShading(context) }
    val renderView = rememberView(stage.engine).apply {
        setShadowingEnabled(true)
        ambientOcclusionOptions = ambientOcclusionOptions.apply { enabled = softShading }
    }
    // The library keeps the screen on for good once it finds the activity in its context.
    // Hide it: the guided timer decides when the screen stays on.
    CompositionLocalProvider(LocalContext provides ContextWrapper(context)) {
        Scene(
            modifier = Modifier.fillMaxSize(),
            engine = stage.engine,
            modelLoader = stage.models,
            materialLoader = stage.materials,
            environmentLoader = stage.environments,
            environment = stage.environment,
            view = renderView,
            cameraNode = camera,
            cameraManipulator = manipulator,
            childNodes = listOf(figure.node),
            onViewUpdated = {
                if (width > 0 && height > 0) manipulator.setViewport(width, height)
            },
            onViewCreated = {
                figure.view = this
                setOnTouchListener(TurnOrScroll())
            },
            onFrame = { nanos ->
                firstFrame = true
                val delta = if (clock.last == 0L) 0f else ((nanos - clock.last) / 1_000_000_000f).coerceIn(0f, .1f)
                clock.last = nanos
                val duration = figure.durationSeconds
                // A paused demo keeps its pose without recomputing the skeleton.
                if (isRunning && duration > 0f) {
                    clock.seconds = (clock.seconds + delta * currentSpeed) % duration
                    figure.pose(clock.seconds)
                    cover = if (demo.loops) 0f else 1f - (minOf(clock.seconds, duration - clock.seconds) / FADE_SECONDS).coerceIn(0f, 1f)
                }
            },
        )
    }
    if (!demo.loops) Box(Modifier.fillMaxSize().drawBehind { if (running && cover > 0f) drawRect(coverColor, alpha = cover) })
}

/** Dragging sideways or pinching moves the camera. Swiping up or down scrolls the page as usual. */
private class TurnOrScroll : View.OnTouchListener {
    private var startX = 0f
    private var startY = 0f

    override fun onTouch(view: View, event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> { startX = event.x; startY = event.y }
            MotionEvent.ACTION_POINTER_DOWN -> view.parent?.requestDisallowInterceptTouchEvent(true)
            MotionEvent.ACTION_MOVE -> {
                val across = abs(event.x - startX)
                if (across > abs(event.y - startY) && across > ViewConfiguration.get(view.context).scaledTouchSlop / 2) {
                    view.parent?.requestDisallowInterceptTouchEvent(true)
                }
            }
        }
        return false
    }
}

/** Soft contact shading is the costliest effect, so phones with 4 GB or less go without it. */
private fun hasMemoryForSoftShading(context: Context): Boolean {
    val memory = ActivityManager.MemoryInfo()
    context.getSystemService(ActivityManager::class.java).getMemoryInfo(memory)
    return memory.totalMem > 5_000_000_000L
}

private const val FADE_SECONDS = .25f

private class PlaybackClock(var last: Long = 0L, var seconds: Float = 0f)
