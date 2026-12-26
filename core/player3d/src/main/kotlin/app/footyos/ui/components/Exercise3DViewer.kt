package app.footyos.ui.components

import android.app.ActivityManager
import android.content.Context
import android.content.ContextWrapper
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import app.footyos.domain.Exercise
import app.footyos.domain.drillPlan
import io.github.sceneview.Scene
import io.github.sceneview.math.Position
import io.github.sceneview.rememberCameraManipulator
import io.github.sceneview.rememberCameraNode
import io.github.sceneview.rememberView
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.awaitCancellation

/** Offline, single-arm demonstration. Playback never advances the workout timer or counts reps. */
@Composable
fun Exercise3DViewer(exercise: Exercise, playing: Boolean = true) = key(exercise.id) {
    Exercise3DScene(exercise, playing)
}

private sealed interface Loading3D {
    data object Working : Loading3D
    data object Failed : Loading3D
    class Ready(val figure: Figure3D) : Loading3D
}

@Composable
private fun Exercise3DScene(exercise: Exercise, playing: Boolean) {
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
            Figure3D.load(context, exercise.id) {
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
                        FigureScene(exercise, state.figure, running, if (slow) 0.5f else 1f, cameraPreset, cameraRevision) { drawn = true }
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
                }
            }
        }
        Text("Drag to rotate • pinch to zoom", style = MaterialTheme.typography.labelSmall)
        val description = when (exercise.id) {
            "copenhagen" -> "Knee-supported hold • keep the hips lifted; repeat on the other side"
            "suitcase_carry" -> "One-sided carry • the walking path loops for demonstration"
            else -> if (exercise.drillPlan().sides == 2) "One-side demonstration • repeat on the other side"
                else "Continuous form demonstration • move at your own pace"
        }
        Text(description, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun FigureScene(
    exercise: Exercise,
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
    // Outside the camera key: changing views never restarts a rep.
    val clock = remember(figure) { PlaybackClock() }
    val floorExercise = exercise.id in setOf("floor_press", "hamstring_slider", "copenhagen")
    // Assets use metres with the mat at y=0. Aim at the athlete,
    // not the ground; bind-pose bounds include oversized equipment.
    val target = Position(0f, if (floorExercise) .45f else 1f, 0f)
    val distance = if (exercise.id == "suitcase_carry") 4.6f else 3.6f
    val home = when (cameraPreset) {
        1 -> Position(distance, target.y + .25f, 0f)
        2 -> Position(0f, target.y + .25f, distance)
        else -> Position(distance * .7f, target.y + if (floorExercise) 1.8f else .8f, distance * .7f)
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
                setOnTouchListener { view, event ->
                    view.parent?.requestDisallowInterceptTouchEvent(
                        event.actionMasked != MotionEvent.ACTION_UP &&
                            event.actionMasked != MotionEvent.ACTION_CANCEL)
                    false
                }
            },
            onFrame = { nanos ->
                onDrawn()
                val delta = if (clock.last == 0L) 0f else ((nanos - clock.last) / 1_000_000_000f).coerceIn(0f, .1f)
                clock.last = nanos
                val duration = figure.durationSeconds
                // A paused demo keeps its pose without recomputing the skeleton.
                if (isRunning && duration > 0f) {
                    clock.seconds = (clock.seconds + delta * currentSpeed) % duration
                    figure.pose(clock.seconds)
                }
            },
        )
    }
}

/** Soft contact shading is the costliest effect, so phones with 4 GB or less go without it. */
private fun hasMemoryForSoftShading(context: Context): Boolean {
    val memory = ActivityManager.MemoryInfo()
    context.getSystemService(ActivityManager::class.java).getMemoryInfo(memory)
    return memory.totalMem > 5_000_000_000L
}

private class PlaybackClock(var last: Long = 0L, var seconds: Float = 0f)
