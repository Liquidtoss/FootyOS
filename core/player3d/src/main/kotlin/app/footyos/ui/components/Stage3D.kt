package app.footyos.ui.components

import android.content.Context
import android.opengl.EGLContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import com.google.android.filament.Engine
import com.google.android.filament.Fence
import com.google.android.filament.Material
import io.github.sceneview.SceneView
import io.github.sceneview.environment.Environment
import io.github.sceneview.loaders.EnvironmentLoader
import io.github.sceneview.loaders.MaterialLoader
import io.github.sceneview.loaders.ModelLoader
import io.github.sceneview.model.Model
import io.github.sceneview.model.ModelInstance
import io.github.sceneview.node.ModelNode
import io.github.sceneview.safeDestroy
import io.github.sceneview.safeDestroyEnvironment
import io.github.sceneview.safeDestroyMaterialLoader
import io.github.sceneview.safeDestroyModelLoader
import io.github.sceneview.utils.OpenGL
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The 3D engine and everything exercises share. Starting it is slow and must happen on the main
 * thread, so it opens in short pieces with room for frames in between, and stays open for a while
 * after the last exercise leaves the screen. Main thread only.
 */
internal class Stage3D private constructor(private val eglContext: EGLContext, val engine: Engine) {
    lateinit var models: ModelLoader private set
    lateinit var materials: MaterialLoader private set
    lateinit var environments: EnvironmentLoader private set
    lateinit var environment: Environment private set

    /** Waits until the graphics driver has done all work so far, without blocking the main thread. */
    suspend fun driverIdle() {
        val fence = engine.createFence()
        try {
            engine.flush()
            repeat(DRIVER_WAIT_MS / POLL_MS) {
                if (fence.wait(Fence.Mode.DONT_FLUSH, 0) != Fence.FenceStatus.TIMEOUT_EXPIRED) return
                delay(POLL_MS.toLong())
            }
        } finally {
            engine.destroyFence(fence)
        }
    }

    private fun close() {
        if (::environment.isInitialized) engine.safeDestroyEnvironment(environment)
        if (::environments.isInitialized) environments.destroy()
        if (::materials.isInitialized) engine.safeDestroyMaterialLoader(materials)
        if (::models.isInitialized) engine.safeDestroyModelLoader(models)
        engine.safeDestroy()
        OpenGL.destroyEglContext(eglContext)
    }

    companion object {
        private const val POLL_MS = 8
        private const val DRIVER_WAIT_MS = 5_000
        private const val KEEP_WARM_MS = 30_000L

        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
        private var stage: Deferred<Stage3D>? = null
        private var users = 0
        private var closing: Job? = null

        /** Every successful call needs one [release]. */
        suspend fun acquire(context: Context): Stage3D {
            closing?.cancel()
            users++
            val opening = stage ?: scope.async { open(context.applicationContext) }.also { stage = it }
            try {
                return opening.await()
            } catch (failure: Throwable) {
                if (opening.isCancelled && stage === opening) stage = null
                release()
                throw failure
            }
        }

        fun release() {
            if (--users > 0) return
            closing = scope.launch {
                delay(KEEP_WARM_MS)
                // Opening may have failed after the last user left. There is nothing to close then.
                val open = try { stage?.await() } catch (cancel: CancellationException) { throw cancel } catch (_: Exception) { null }
                stage = null
                open?.close()
            }
        }

        private suspend fun open(context: Context): Stage3D {
            // Loads the native libraries, which SceneView does when its class is first used.
            withContext(Dispatchers.IO) { Class.forName(SceneView::class.java.name) }
            val eglContext = SceneView.createEglContext()
            try { letFramesThrough() } catch (cancel: CancellationException) { OpenGL.destroyEglContext(eglContext); throw cancel }
            val stage = Stage3D(eglContext, SceneView.createEngine(eglContext))
            try {
                letFramesThrough()
                stage.models = SceneView.createModelLoader(stage.engine, context)
                letFramesThrough()
                stage.materials = SceneView.createMaterialLoader(stage.engine, context)
                stage.environments = SceneView.createEnvironmentLoader(stage.engine, context)
                letFramesThrough()
                stage.environment = SceneView.createEnvironment(stage.environments)
                stage.driverIdle()
                return stage
            } catch (failure: Throwable) {
                stage.close()
                throw failure
            }
        }
    }
}

/** One exercise's animated model, uploaded and ready to draw. */
internal class Figure3D private constructor(val stage: Stage3D, private val model: Model, val node: ModelNode) {
    private var clip = 0

    /** Picks the clip, and shows only the equipment and muscles that belong to it. */
    fun show(demo: Demo) {
        clip = demo.clip?.let { name ->
            (0 until node.animator.animationCount).first { node.animator.getAnimationName(it) == name }
        } ?: 0
        node.renderableNodes.forEach { part ->
            // Its box is the resting pose, so a figure that moves would vanish from close or steep views.
            part.setCulling(false)
            // Optional parts are named group/part. Everything else is the figure itself.
            val name = part.name.orEmpty()
            val group = name.substringBefore('/', "")
            part.isVisible = when (group) {
                "" -> true
                "muscle" -> name.substringAfter('/') in demo.muscles
                else -> group in demo.props
            }
        }
        pose(0f)
    }

    fun pose(seconds: Float) {
        node.animator.applyAnimation(clip, seconds)
        node.animator.updateBoneMatrices()
    }

    val durationSeconds: Float get() = node.animator.getAnimationDuration(clip)

    /** The view drawing this figure, if it got that far. */
    var view: SceneView? = null

    /** Call once the view has left the screen, and not from inside a frame. */
    fun close() {
        view?.let(::stopDrawing)
        node.destroy()
        stage.models.destroyModel(model)
        Stage3D.release()
    }

    companion object {
        /** [onLoaded] takes over the figure and must close it. A returned one would be lost if the caller was cancelled just then. */
        suspend fun load(context: Context, demo: Demo, onLoaded: (Figure3D) -> Unit) = withContext(Dispatchers.Main) {
            val file = withContext(Dispatchers.IO) {
                val bytes = context.assets.open("training3d/${demo.file}.glb").use { it.readBytes() }
                ByteBuffer.allocateDirect(bytes.size).order(ByteOrder.nativeOrder()).put(bytes).apply { rewind() }
            }
            val stage = Stage3D.acquire(context)
            var model: Model? = null
            try {
                model = stage.models.createModel(file)
                letFramesThrough()
                val figure = Figure3D(stage, model, FigureNode(model.instance))
                figure.show(demo)
                // Otherwise the first frame blocks while the driver compiles these.
                val variants = Material.UserVariantFilterBit.DIRECTIONAL_LIGHTING or
                    Material.UserVariantFilterBit.SHADOW_RECEIVER or Material.UserVariantFilterBit.SKINNING
                model.instance.materialInstances.map { it.material }.distinct().forEach {
                    it.compile(Material.CompilerPriorityQueue.HIGH, variants, null, null)
                }
                stage.driverIdle()
                onLoaded(figure)
            } catch (failure: Throwable) {
                model?.let(stage.models::destroyModel)
                Stage3D.release()
                throw failure
            }
        }
    }
}

/** Posed only by [Figure3D.pose]. The base class recomputes the skeleton on every frame, even while paused. */
private class FigureNode(instance: ModelInstance) : ModelNode(instance, autoAnimate = false) {
    override fun onFrame(frameTimeNanos: Long) = Unit
}

/**
 * SceneView 2.3.0 can't stop its frame loop when it is destroyed in the middle of a frame, which
 * is when Compose removes it. The loop then runs forever and crashes on the freed model.
 * Only a lifecycle pause removes the loop, so give the view one that does nothing but pause.
 */
private fun stopDrawing(view: SceneView) {
    val owner = object : LifecycleOwner {
        override val lifecycle = LifecycleRegistry(this)
    }
    view.lifecycle = owner.lifecycle
    owner.lifecycle.currentState = Lifecycle.State.RESUMED
    owner.lifecycle.currentState = Lifecycle.State.CREATED
    view.lifecycle = null
}

private suspend fun letFramesThrough() = delay(8)
