package app.footyos.nutrition

import android.content.ContentResolver
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import app.footyos.data.local.PhotoAnalysisEntity
import app.footyos.domain.MealFlow
import app.footyos.photos.MealPhotos
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * A meal that is being added from a photo: the photo, where its estimate stands and what was
 * typed about it. It is held above the Food tab's pages, so it is there before the camera
 * opens and still there when the photo comes back.
 *
 * A photo goes to Google from [estimate], [retry] and [estimateAgain] only, each of them the
 * answer to a tap on a button that says so. Taking, choosing or showing a photo sends nothing.
 */
@Stable
internal class MealDraft(
    private val analysis: GeminiAnalysis,
    private val photos: MealPhotos,
    private val scope: CoroutineScope,
) {
    /** Where the flow stands, before the key is looked at. Screens draw it through [withKey]. */
    var flow by mutableStateOf(MealFlow())
        private set

    /** The id the meal is saved under. A save that is tried twice writes the same meal. */
    var id by mutableStateOf(newId())
        private set

    /** What the user wrote about the meal before it is estimated. It is sent with the photo. */
    var details by mutableStateOf("")

    /** The foods and the cooking details of the result, as the texts "Fix foods" starts from. */
    var foundFoods by mutableStateOf("")
        private set
    var foundDetails by mutableStateOf("")
        private set

    /** Said under a result that was kept because estimating it again failed. */
    var notice by mutableStateOf<String?>(null)
        private set

    // The file the camera writes to while it is open. Kept, so a photo taken while the app was put away still finds its name.
    private var pending: String? = null

    // True from opening the camera or the phone's pictures until either answers. Not kept: after a
    // restart nothing is open that this draft could wait for, and the buttons must work again.
    private var waiting by mutableStateOf(false)

    // True while a new photo is copied in and made smaller.
    private var importing by mutableStateOf(false)

    /** True while a photo is on its way in. Nothing else to add a meal should start then. */
    val busy: Boolean get() = waiting || importing

    /** Sends the photo for its first estimate. Does nothing unless a photo is ready and unsent. */
    fun estimate() = send(flow.estimate())

    /** Sends the same photo again after a failure. */
    fun retry() = send(flow.retry(), retry = true)

    /** Sends the photo again with the user's own [foods] and [cooking] details, from a result. */
    fun estimateAgain(foods: String, cooking: String) {
        val photo = flow.photo ?: return
        if (flow.stage != MealFlow.Stage.Result) return
        send(flow.pick(photo).estimate(), correction = MealText.correction(foods, cooking))
    }

    private fun send(next: MealFlow, retry: Boolean = false, correction: String? = null) {
        // A step that didn't apply, such as a second tap, starts no second request.
        if (next == flow || next.stage != MealFlow.Stage.Loading) return
        val photo = next.photo ?: return
        flow = next
        notice = null
        scope.launch {
            val outcome = try {
                analysis.analyze(photo, retry, correction ?: details.trim(), reestimate = correction != null)
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                null
            }
            settle(photo, outcome)
        }
    }

    /**
     * Picks up a request that was under way when the screen went away, as after the phone was
     * turned. It only reads what has been stored for the photo and never sends it again.
     */
    suspend fun resume() {
        val photo = flow.photo ?: return
        if (flow.stage != MealFlow.Stage.Loading) return
        val stored = try {
            analysis.cached(photo)
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: Exception) {
            null
        }
        if (stored != null) {
            settle(photo, stored)
        } else if (flow == MealFlow(photo, MealFlow.Stage.Loading)) {
            // Nothing was ever asked for this photo, so it waits for its button again.
            flow = flow.pick(photo)
        }
    }

    private fun settle(photo: String, outcome: PhotoAnalysisEntity?) {
        val status = outcome?.status ?: "failed"
        val json = outcome?.resultJson
        val result = json?.let { runCatching { GeminiMealResult.parse(it) to foodsIn(it) }.getOrNull() }
        if (result == null) {
            flow = flow.fail(photo, if (status == "complete") "invalid_output" else status)
            return
        }
        val before = flow
        flow = flow.answer(photo, result.first.toEstimate(result.second))
        // An answer nobody waits for any more changed nothing, and must not touch what belongs to another photo.
        if (flow == before) return
        foundFoods = result.first.foods
        foundDetails = result.first.assumptions
        // An estimate is still there after a failed second try: it is the earlier one.
        notice = if (status == "complete") null else MealText.kept(status)
    }

    /** Opens the camera through [launch] on a new file of the app's own. */
    fun openCamera(launch: (Uri) -> Unit, onProblem: (String) -> Unit) {
        if (busy) return
        try {
            // A file an earlier camera never answered for is of no use any more.
            photos.delete(pending)
            val file = photos.create()
            pending = file.name
            launch(photos.uri(file.name))
            waiting = true
        } catch (_: Exception) {
            runCatching { photos.delete(pending) }
            pending = null
            onProblem("The camera couldn't be opened. Check that the phone has a camera app, then try again.")
        }
    }

    /** Opens the phone's pictures through [launch]. */
    fun openPictures(launch: () -> Unit, onProblem: (String) -> Unit) {
        if (busy) return
        try {
            launch()
            waiting = true
        } catch (_: Exception) {
            onProblem("The phone's pictures couldn't be opened.")
        }
    }

    /** The camera has closed. A photo it saved becomes the draft's photo. Nothing is sent. */
    fun captured(saved: Boolean, onPhoto: () -> Unit, onProblem: (String) -> Unit) {
        waiting = false
        val name = pending ?: return
        pending = null
        if (!saved || photos.file(name).length() == 0L) {
            photos.delete(name)
            if (saved) onProblem("The camera didn't save a photo. Try again.")
            return
        }
        bringIn(onPhoto, onProblem, "This photo couldn't be read. Take it again.") {
            try {
                photos.compress(name)
            } catch (broken: Exception) {
                photos.delete(name)
                throw broken
            }
            name
        }
    }

    /** A picture was chosen from the phone. A copy of it becomes the draft's photo. Nothing is sent. */
    fun chosen(picture: Uri?, resolver: ContentResolver, onPhoto: () -> Unit, onProblem: (String) -> Unit) {
        waiting = false
        if (picture == null || importing) return
        bringIn(onPhoto, onProblem, "This picture couldn't be brought in. Choose a readable one smaller than 25 MB.") {
            val file = photos.create()
            try {
                resolver.openInputStream(picture).use { input ->
                    file.outputStream().use { output -> copyPhoto(requireNotNull(input), output) }
                }
                photos.compress(file.name)
            } catch (broken: Exception) {
                file.delete()
                throw broken
            }
            file.name
        }
    }

    /** Makes the file that [make] gives the draft's photo. [make] runs off the main thread and cleans up after itself when it fails. */
    private fun bringIn(onPhoto: () -> Unit, onProblem: (String) -> Unit, problem: String, make: () -> String) {
        importing = true
        scope.launch {
            try {
                val name = withContext(Dispatchers.IO) { make() }
                val old = flow.photo
                flow = flow.pick(name)
                id = newId()
                details = ""
                foundFoods = ""
                foundDetails = ""
                notice = null
                withContext(Dispatchers.IO) { runCatching { photos.delete(old) } }
                onPhoto()
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                onProblem(problem)
            } finally {
                importing = false
            }
        }
    }

    /** Gives the photo up: it is deleted, and an answer still under way for it will be ignored. */
    fun discard() {
        val photo = flow.photo
        reset()
        runCatching { photos.delete(photo) }
    }

    /** The meal is saved. Its photo now belongs to the meal and stays. */
    fun saved() = reset()

    private fun reset() {
        flow = flow.clear()
        id = newId()
        details = ""
        foundFoods = ""
        foundDetails = ""
        notice = null
    }

    fun save(): List<Any?> = listOf(ArrayList(flow.saved()), id, details, foundFoods, foundDetails, notice, pending)

    fun restore(kept: List<Any?>) {
        flow = flowOf((kept.getOrNull(0) as? List<*>).orEmpty().map { it as? String })
        id = kept.getOrNull(1) as? String ?: newId()
        details = kept.getOrNull(2) as? String ?: ""
        foundFoods = kept.getOrNull(3) as? String ?: ""
        foundDetails = kept.getOrNull(4) as? String ?: ""
        notice = kept.getOrNull(5) as? String
        pending = kept.getOrNull(6) as? String
    }

    private companion object {
        fun newId(): String = UUID.randomUUID().toString()
    }
}

/**
 * The draft of the Food tab. It is kept while the app is in the background, and a request
 * that was under way then is picked up again from what was stored, without sending anything.
 */
@Composable
internal fun rememberMealDraft(analysis: GeminiAnalysis): MealDraft {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    fun fresh() = MealDraft(analysis, MealPhotos(context), scope)
    val draft = rememberSaveable(
        analysis,
        saver = listSaver<MealDraft, Any?>(save = { it.save() }, restore = { kept -> fresh().apply { restore(kept) } }),
    ) { fresh() }
    LaunchedEffect(draft) { draft.resume() }
    return draft
}

/** The two ways to bring a photo to a [MealDraft]: [take] opens the camera, [choose] the phone's pictures. */
internal class MealCamera(val take: () -> Unit, val choose: () -> Unit)

/**
 * Registers the camera and the picture chooser for [draft]. Call it where the draft is held,
 * above anything that comes and goes, so that whichever of them is open always has someone to
 * give its result to. [onPhoto] hears that the draft has a new photo, [onProblem] what went wrong.
 */
@Composable
internal fun rememberMealCamera(draft: MealDraft, onPhoto: () -> Unit, onProblem: (String) -> Unit): MealCamera {
    val resolver = LocalContext.current.applicationContext.contentResolver
    val photo by rememberUpdatedState(onPhoto)
    val problem by rememberUpdatedState(onProblem)
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { saved ->
        draft.captured(saved, { photo() }, { problem(it) })
    }
    val pictures = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { picture ->
        draft.chosen(picture, resolver, { photo() }, { problem(it) })
    }
    return remember(draft, camera, pictures) {
        MealCamera(
            take = { draft.openCamera({ camera.launch(it) }, { problem(it) }) },
            choose = { draft.openPictures({ pictures.launch("image/*") }, { problem(it) }) },
        )
    }
}

/**
 * Each food of a stored answer with its amount ("170 g"), in the answer's own order. Only
 * for an answer that [GeminiMealResult.parse] has accepted, which checks every name and amount.
 */
private fun foodsIn(json: String): List<Pair<String, String>> {
    val items = JSONObject(json).getJSONArray("foods")
    return (0 until items.length()).map {
        val food = items.getJSONObject(it)
        food.getString("name") to "${food.getDouble("grams").toInt()} g"
    }
}
