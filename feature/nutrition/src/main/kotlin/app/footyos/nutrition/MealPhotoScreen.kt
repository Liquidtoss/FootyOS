package app.footyos.nutrition

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.footyos.domain.DayFood
import app.footyos.domain.MealEstimate
import app.footyos.domain.MealFlow
import app.footyos.photos.MealPhotos
import app.footyos.ui.theme.IconChip
import app.footyos.ui.theme.LeaveDialog
import app.footyos.ui.theme.LocalFootyColors
import app.footyos.ui.theme.LocalMotion
import app.footyos.ui.theme.MainButton
import app.footyos.ui.theme.QuietButton
import app.footyos.ui.theme.Space
import app.footyos.ui.theme.rise
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * A meal from a photo, over the whole screen: the photo across the top and a panel below it
 * that follows [flow]. First the panel offers to estimate the meal, and that button is the
 * only thing here that sends the photo anywhere. Then it waits, and then it shows the
 * estimate, which is saved by [onSave] and by nothing else. [onSave] gets the estimate as it
 * came, or with the name and the numbers that were typed over it under "Edit numbers".
 *
 * [flow] is the draft's flow as it shows with or without a key. [day] is today's eating, for
 * the line that says what the meal leaves, and null until that is read. [onBack] gives the
 * photo up, [onType] goes on to typing the meal in, [onSetup] to the setup of photo estimates.
 */
@Composable
internal fun MealPhotoScreen(
    flow: MealFlow,
    draft: MealDraft,
    day: DayFood?,
    saving: Boolean,
    onBack: () -> Unit,
    onType: () -> Unit,
    onSetup: () -> Unit,
    onSave: (MealEstimate) -> Unit,
) {
    val photo = flow.photo ?: return
    val colors = LocalFootyColors.current
    val estimate = flow.estimate.takeIf { flow.stage == MealFlow.Stage.Result }
    // True while the foods of a result are being corrected.
    var fixing by rememberSaveable(photo) { mutableStateOf(false) }
    // True while the name and the numbers of a result are typed over. That sends nothing.
    var editing by rememberSaveable(photo) { mutableStateOf(false) }
    var asking by rememberSaveable(photo) { mutableStateOf(false) }

    fun back() {
        when {
            fixing && estimate != null -> fixing = false
            editing && estimate != null -> editing = false
            // An estimate that isn't saved is the one thing here that a slip would lose.
            estimate != null -> asking = true
            else -> onBack()
        }
    }
    BackHandler(onBack = ::back)

    // The keyboard of a field in the panel pushes the panel up and takes the room from the photo.
    BoxWithConstraints(Modifier.fillMaxSize().imePadding()) {
        val panelMost = (maxHeight - PhotoLeast).coerceAtLeast(PhotoLeast)
        // The panel's round top lies over the lower edge of the photo.
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(-Space.x24)) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                MealPicture(photo)
                // The page lies behind the app's glass, so the chip takes the plain tint and lets the photo through.
                IconChip(Icons.AutoMirrored.Filled.ArrowBack, if (estimate != null && (fixing || editing)) "Back to the estimate" else "Back to Food", ::back, Modifier.padding(Space.x8), plain = true)
            }
            Column(
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = panelMost)
                    .clip(PanelShape)
                    .background(colors.surface)
                    .padding(horizontal = Space.x16, vertical = Space.x24),
            ) {
                when {
                    estimate != null && fixing -> FixFoodsPanel(
                        foods = draft.foundFoods,
                        cooking = draft.foundDetails,
                        onCancel = { fixing = false },
                        onAgain = { foods, cooking ->
                            fixing = false
                            draft.estimateAgain(foods, cooking)
                        },
                    )
                    estimate != null && editing -> EditNumbersPanel(estimate, saving, onCancel = { editing = false }, onSave = onSave)
                    estimate != null -> EstimatePanel(
                        estimate, day, draft.notice, saving,
                        onFix = { fixing = true },
                        onEdit = { editing = true },
                        onSave = { onSave(estimate) },
                    )
                    flow.stage == MealFlow.Stage.Loading -> WaitingPanel()
                    flow.stage == MealFlow.Stage.Failed -> FailedPanel(flow.error, onType, onSetup, onRetry = draft::retry)
                    else -> ReadyPanel(draft.details, { draft.details = it.take(DETAILS_MOST) }, onType, onEstimate = draft::estimate)
                }
            }
        }
    }

    if (asking) {
        LeaveDialog(
            onStay = { asking = false },
            onLeave = {
                asking = false
                onBack()
            },
            title = "Leave without saving?",
            detail = "The estimate isn't saved as a meal yet. Leaving drops it and the photo.",
        )
    }
}

/** A photo that hasn't gone anywhere: what sending it means, room for a few words about the meal, and the two ways on. */
@Composable
private fun ColumnScope.ReadyPanel(details: String, onDetails: (String) -> Unit, onType: () -> Unit, onEstimate: () -> Unit) {
    Scrolling {
        Title("Meal photo")
        Words("This photo is only on your phone. Estimate meal sends it to Google, with the details you add here.")
        FoodField("Meal details (optional)", details, onDetails, example = "Chicken curry with rice, cooked in oil", lines = 2, mostLines = 4)
    }
    Actions("Estimate meal", onEstimate, "Type it in" to onType)
}

/** The photo is with the estimator. There is nothing to press: Back gives the photo up. */
@Composable
private fun ColumnScope.WaitingPanel() {
    val colors = LocalFootyColors.current
    Scrolling {
        // Announced as it appears, since the button that was pressed has gone.
        Title("Estimating your meal", Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        Words("The photo is with Google now. The answer can take up to a minute.")
        // The one thing that moves here, and only while the answer is waited for. With the phone's animations off the words above stand alone.
        if (!LocalMotion.current.reduced) CircularProgressIndicator(color = colors.ink, trackColor = colors.track)
    }
}

/**
 * The estimate: the name, the calories as the largest text with their likely range, the three
 * macros, and the foods found. What the meal leaves of the day stands by the buttons.
 */
@Composable
private fun ColumnScope.EstimatePanel(
    estimate: MealEstimate,
    day: DayFood?,
    notice: String?,
    saving: Boolean,
    onFix: () -> Unit,
    onEdit: () -> Unit,
    onSave: () -> Unit,
) {
    val colors = LocalFootyColors.current
    Scrolling {
        // Read out as one sentence: "Chicken rice bowl, 690 kcal. Photo estimate, likely 590 to 800 kcal."
        Column(
            Modifier.fillMaxWidth().rise(0).clearAndSetSemantics {
                contentDescription = MealText.spoken(estimate)
                heading()
                liveRegion = LiveRegionMode.Polite
            },
            verticalArrangement = Arrangement.spacedBy(Space.x4),
        ) {
            // title: the name heads the panel at 20 sp and the calories under it are larger, because the number is the answer that was asked for.
            Text(estimate.name, style = MaterialTheme.typography.titleLarge, color = colors.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(MealText.calories(estimate), style = MaterialTheme.typography.displayMedium, color = colors.ink, maxLines = 1, softWrap = false)
            Text(MealText.range(estimate), style = MaterialTheme.typography.bodyLarge, color = colors.mute)
        }
        Row(Modifier.fillMaxWidth().rise(1), horizontalArrangement = Arrangement.spacedBy(Space.x16)) {
            Macro(estimate.macros.protein, "protein", Modifier.weight(1f))
            Macro(estimate.macros.carbs, "carbs", Modifier.weight(1f))
            Macro(estimate.macros.fat, "fat", Modifier.weight(1f))
        }
        Column(Modifier.fillMaxWidth().rise(2)) {
            estimate.foods.forEachIndexed { index, (food, amount) ->
                if (index > 0) HorizontalDivider(thickness = 1.dp, color = colors.line)
                Row(Modifier.fillMaxWidth().padding(vertical = Space.x8), horizontalArrangement = Arrangement.spacedBy(Space.x16)) {
                    Text(food, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, color = colors.ink)
                    Text(amount, style = MaterialTheme.typography.bodyLarge, color = colors.mute, maxLines = 1)
                }
            }
        }
    }
    if (notice != null || day != null) Column(Modifier.padding(top = Space.x16), verticalArrangement = Arrangement.spacedBy(Space.x8)) {
        notice?.let { Text(it, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.bodyLarge, color = colors.ink) }
        day?.let { Text(MealFlow.leaves(it, estimate.macros), style = MaterialTheme.typography.titleMedium, color = colors.ink) }
    }
    // Two ways to put an estimate right: in words, which asks again, or by typing over its numbers, which asks nobody.
    Actions(if (saving) "Saving" else "Save meal", onSave, "Fix foods" to onFix, "Edit numbers" to onEdit, enabled = !saving)
}

/**
 * The name and the four numbers of [estimate], to be typed over. Nothing here is sent
 * anywhere: [onSave] gets the estimate with what the fields hold, and the main button is live
 * while that can be saved.
 */
@Composable
private fun ColumnScope.EditNumbersPanel(estimate: MealEstimate, saving: Boolean, onCancel: () -> Unit, onSave: (MealEstimate) -> Unit) {
    var name by rememberSaveable(estimate) { mutableStateOf(estimate.name.take(MealText.NAME_MOST)) }
    var kcal by rememberSaveable(estimate) { mutableStateOf(estimate.macros.calories.toString()) }
    var protein by rememberSaveable(estimate) { mutableStateOf(estimate.macros.protein.toString()) }
    var carbs by rememberSaveable(estimate) { mutableStateOf(estimate.macros.carbs.toString()) }
    var fat by rememberSaveable(estimate) { mutableStateOf(estimate.macros.fat.toString()) }
    val edited = MealText.edited(estimate, name, kcal, protein, carbs, fat)
    Scrolling {
        Title("Edit numbers")
        Words("Type over what the photo got wrong. Nothing is sent anywhere, and the meal is saved with the numbers you enter.")
        FoodField("Meal name", name, { name = it.take(MealText.NAME_MOST) }, enabled = !saving)
        Row(horizontalArrangement = Arrangement.spacedBy(Space.x8)) {
            FoodField("kcal", kcal, { kcal = MealText.digits(it) }, Modifier.weight(1f), enabled = !saving, number = true)
            FoodField("Protein, g", protein, { protein = MealText.digits(it) }, Modifier.weight(1f), enabled = !saving, number = true)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Space.x8)) {
            FoodField("Carbs, g", carbs, { carbs = MealText.digits(it) }, Modifier.weight(1f), enabled = !saving, number = true)
            FoodField("Fat, g", fat, { fat = MealText.digits(it) }, Modifier.weight(1f), enabled = !saving, number = true)
        }
    }
    Actions(if (saving) "Saving" else "Save meal", { edited?.let(onSave) }, "Cancel" to onCancel, enabled = edited != null && !saving)
}

@Composable
private fun Macro(grams: Int, name: String, modifier: Modifier) {
    val colors = LocalFootyColors.current
    Column(modifier.clearAndSetSemantics { contentDescription = "$grams grams of $name" }) {
        Text("${FoodText.grouped(grams)} g", style = MaterialTheme.typography.headlineMedium, color = colors.ink, maxLines = 1, softWrap = false)
        Text(name, style = MaterialTheme.typography.bodyMedium, color = colors.mute)
    }
}

/**
 * The foods and the cooking details of a result, to be put right in words. [onAgain] gets
 * both texts. Its button says that it sends the photo again, and is live once something changed.
 */
@Composable
private fun ColumnScope.FixFoodsPanel(foods: String, cooking: String, onCancel: () -> Unit, onAgain: (foods: String, cooking: String) -> Unit) {
    var newFoods by rememberSaveable(foods) { mutableStateOf(foods) }
    var newCooking by rememberSaveable(cooking) { mutableStateOf(cooking) }
    Scrolling {
        Title("Fix foods")
        Words("Put right what the photo got wrong: a food, an amount, how it was cooked. Estimate again sends the photo and your changes to Google.")
        FoodField("Foods and amounts", newFoods, { newFoods = it.take(FOODS_MOST) }, lines = 3, mostLines = 6)
        FoodField("Cooking details", newCooking, { newCooking = it.take(COOKING_MOST) }, lines = 2, mostLines = 4)
    }
    Actions(
        "Estimate again",
        { onAgain(newFoods, newCooking) },
        "Cancel" to onCancel,
        enabled = newFoods.isNotBlank() && (newFoods != foods || newCooking != cooking),
    )
}

/**
 * No estimate came. The panel says what happened and what to do. Without a key the way on is
 * to type the meal in or to set a key up. After any other failure the photo can be sent again.
 */
@Composable
private fun ColumnScope.FailedPanel(error: String?, onType: () -> Unit, onSetup: () -> Unit, onRetry: () -> Unit) {
    val colors = LocalFootyColors.current
    Scrolling {
        Title(MealText.failureTitle(error), Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        Words(MealText.failure(error), colors.ink)
        // A fixed code, for telling one failure from another. Never Google's own message.
        if (error != MealFlow.NO_KEY) Text("Code: $error", style = MaterialTheme.typography.bodyMedium, color = colors.mute)
    }
    when (error) {
        MealFlow.NO_KEY -> Actions("Type it in", onType, "Photo setup" to onSetup)
        // The key is what failed here, so the way to replace it is offered too.
        in KEY_FAILURES -> Actions("Try again", onRetry, "Type it in" to onType, "Photo setup" to onSetup)
        else -> Actions("Try again", onRetry, "Type it in" to onType)
    }
}

/** The upper part of the panel. It scrolls by itself when it is taller than its room, and the buttons under it stay where they are. */
@Composable
private fun ColumnScope.Scrolling(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.weight(1f, fill = false).fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(Space.x16),
        content = content,
    )
}

@Composable
private fun Title(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge, color = LocalFootyColors.current.ink)
}

@Composable
private fun Words(text: String, color: Color = LocalFootyColors.current.mute) {
    Text(text, style = MaterialTheme.typography.bodyLarge, color = color)
}

/**
 * The panel's buttons, at its lower edge where a thumb reaches them: the one main button, and
 * beside it one quiet button as tall as it. Two quiet buttons share a row above it instead.
 */
@Composable
private fun Actions(main: String, onMain: () -> Unit, vararg quiet: Pair<String, () -> Unit>, enabled: Boolean = true) {
    Spacer(Modifier.height(Space.x16))
    if (quiet.size == 1) {
        val (text, onClick) = quiet.single()
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(Space.x8)) {
            QuietButton(text, onClick, Modifier.fillMaxHeight())
            MainButton(main, onMain, Modifier.weight(1f), enabled = enabled)
        }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(Space.x8)) {
            Row(horizontalArrangement = Arrangement.spacedBy(Space.x8)) {
                quiet.forEach { (text, onClick) -> QuietButton(text, onClick, Modifier.weight(1f)) }
            }
            MainButton(main, onMain, enabled = enabled)
        }
    }
}

/** The photo, filling its room. While it is read its room stays empty, and a photo that can't be read says so. */
@Composable
private fun MealPicture(photo: String) {
    val colors = LocalFootyColors.current
    val context = LocalContext.current.applicationContext
    // Null while the file is read. After that, the picture or the lack of one.
    val read by produceState<Result<Bitmap?>?>(null, photo) {
        value = withContext(Dispatchers.IO) { runCatching { MealPhotos(context).preview(photo) } }
    }
    Box(Modifier.fillMaxSize().background(colors.quiet), contentAlignment = Alignment.Center) {
        val result = read ?: return@Box
        val picture = result.getOrNull()
        if (picture == null) {
            // Under the chip and above the panel's overlap, so neither covers the words.
            Text("This photo can't be shown.", Modifier.padding(Space.x48), style = MaterialTheme.typography.bodyLarge, color = colors.mute)
        } else {
            Image(
                remember(picture) { picture.asImageBitmap() },
                contentDescription = "Your meal photo",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        }
    }
}

// The top corners only: the panel runs off the lower edge of the screen.
private val PanelShape = RoundedCornerShape(topStart = Space.x24, topEnd = Space.x24)

// What stays of the photo however tall the panel grows: room for the Back chip and the panel's overlap.
private val PhotoLeast = Space.x48 * 2

// The key itself is what these failures are about.
private val KEY_FAILURES = setOf<String?>("setup", "auth", "permission")

private const val DETAILS_MOST = 1000
private const val FOODS_MOST = 3000
private const val COOKING_MOST = 2000
