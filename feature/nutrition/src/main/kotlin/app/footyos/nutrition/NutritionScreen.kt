package app.footyos.nutrition

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.footyos.data.FoodToday
import app.footyos.data.local.MealEntryEntity
import app.footyos.data.local.MealEstimateEntity
import app.footyos.data.macros
import app.footyos.domain.DayFood
import app.footyos.photos.MealPhotos
import app.footyos.ui.components.Load
import app.footyos.ui.components.Messages
import app.footyos.ui.theme.AmountBar
import app.footyos.ui.theme.EmptyState
import app.footyos.ui.theme.IconChip
import app.footyos.ui.theme.Loaded
import app.footyos.ui.theme.LocalFootyColors
import app.footyos.ui.theme.MainButton
import app.footyos.ui.theme.QuietButton
import app.footyos.ui.theme.Space
import java.time.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The Food tab. It opens on what is left to eat today, with the day's meals under it. From
 * there a meal is added with the camera, from the phone's pictures or by typing, and the icon
 * at the top leads to the goals and the setup of photo estimates.
 *
 * A meal from a photo takes the whole screen. [onFullScreen] hears when it does, so the bar at
 * the bottom makes room, and [onUnsaved] that leaving the tab then would lose something.
 */
@Composable
fun NutritionScreen(
    dependencies: NutritionDependencies,
    messages: Messages,
    onFullScreen: (Boolean) -> Unit = {},
    onUnsaved: (Boolean) -> Unit = {},
) {
    val viewModel = viewModel { NutritionViewModel(dependencies.repository, dependencies.settings) }
    val day by viewModel.day.collectAsStateWithLifecycle()
    val configured by dependencies.geminiKeys.configured.collectAsStateWithLifecycle()
    var page by rememberSaveable { mutableStateOf(FoodPage.Overview) }
    // A meal that is half typed waits here while another page is looked at, and is there again on the way back.
    val kept = rememberSaveableStateHolder()
    val scope = rememberCoroutineScope()
    var saving by remember { mutableStateOf(false) }

    // The photo draft, the camera and the picture chooser are held here, above the pages. They
    // stay composed whichever page shows and while the camera is open, so a photo that comes
    // back always has someone to take it. Taking or choosing a photo sends nothing.
    val draft = rememberMealDraft(dependencies.geminiAnalysis)
    val camera = rememberMealCamera(draft, onPhoto = { page = FoodPage.Meal }, onProblem = { messages.show(it) })
    val flow = draft.flow.withKey(configured)
    val today = (day as? Load.Ready)?.value

    // The pages that belong to a photo show only while there is one. Without it they fall back to the overview.
    val showing = if (flow.photo == null && page == FoodPage.Meal) FoodPage.Overview else page
    val whole = showing == FoodPage.Meal
    val tellWhole by rememberUpdatedState(onFullScreen)
    val tellUnsaved by rememberUpdatedState(onUnsaved)
    DisposableEffect(whole) {
        tellWhole(whole)
        tellUnsaved(whole)
        onDispose {
            if (whole) {
                tellWhole(false)
                tellUnsaved(false)
            }
        }
    }

    /** Saves [meal], says so and returns to the overview. A meal that can't be saved stays where it is. */
    fun save(meal: MealEntryEntity, fromLabels: MealEstimateEntity?, onSaved: () -> Unit) {
        if (saving) return
        saving = true
        scope.launch {
            try {
                viewModel.saveMeal(meal, fromLabels)
                onSaved()
                page = FoodPage.Overview
                messages.show("Meal saved: ${FoodText.grouped(meal.calories)} kcal")
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                messages.show("The meal wasn't saved. It is still here, so try again.")
            } finally {
                saving = false
            }
        }
    }

    when (showing) {
        FoodPage.Overview -> FoodOverview(
            day = day,
            adding = draft.busy,
            onGoals = { page = FoodPage.Goals },
            onPhoto = camera.take,
            onChoose = camera.choose,
            onType = { page = FoodPage.Type },
            onDelete = { meal ->
                messages.confirm("${meal.name} deleted", undo = { deleted -> deleted?.let { viewModel.restoreMeal(it) } }) { viewModel.deleteMeal(meal.id) }
            },
        )
        FoodPage.Meal -> MealPhotoScreen(
            flow = flow,
            draft = draft,
            day = today?.food,
            saving = saving,
            // Back gives the photo up and returns to the numbers. Only from there does Back leave the tab.
            onBack = {
                draft.discard()
                page = FoodPage.Overview
            },
            onType = { page = FoodPage.Type },
            onSetup = { page = FoodPage.Goals },
            onSave = { estimate ->
                val photo = flow.photo
                val meal = MealEntryEntity(
                    draft.id, (today?.date ?: LocalDate.now()).toString(), estimate.name.trim(), photo,
                    estimate.macros.calories, estimate.macros.protein, estimate.macros.carbs, estimate.macros.fat,
                    // Numbers typed over the estimate are marked as the person's own.
                    source = flow.estimate?.let { MealText.source(it, estimate) } ?: "gemini (user confirmed)",
                )
                save(meal, null, onSaved = draft::saved)
            },
        )
        FoodPage.Type -> kept.SaveableStateProvider(TYPED_MEAL) {
            TypedMeal(
                photo = flow.photo,
                estimateSeen = flow.estimate != null,
                date = today?.date ?: LocalDate.now(),
                saving = saving,
                // With a photo, typing was the way on from it, and Back leads to it again.
                onBack = { page = if (flow.photo == null) FoodPage.Overview else FoodPage.Meal },
                onSave = { meal, fromLabels ->
                    save(meal, fromLabels) {
                        // The photo now belongs to the meal, and the fields start empty the next time.
                        draft.saved()
                        kept.removeState(TYPED_MEAL)
                    }
                },
            )
        }
        FoodPage.Goals -> FoodGoals(
            day = day,
            keys = dependencies.geminiKeys,
            onSave = { protein, carbs, fat ->
                messages.confirm("Daily goals saved") {
                    viewModel.saveMacroGoals(protein, carbs, fat)
                    page = if (flow.photo == null) FoodPage.Overview else FoodPage.Meal
                }
            },
            onClear = { old ->
                messages.confirm("Previous daily totals cleared", undo = { _: Unit -> viewModel.restoreDayTotals(old) }) { viewModel.clearDayTotals(old) }
            },
            // Opened from a photo to set a key up, it leads back to that photo.
            onBack = { page = if (flow.photo == null) FoodPage.Overview else FoodPage.Meal },
        )
    }
}

/** The Food tab's own pages. It opens on the overview, and Back leads there in the end from every other one. */
private enum class FoodPage { Overview, Meal, Type, Goals }

private const val TYPED_MEAL = "typed"

private const val KEPT_DAYS = MealPhotos.RETENTION_MS / (24L * 60 * 60 * 1000)

/** What is left today, the day's meals, and the three ways to add one. [adding] is true while a photo is on its way in. */
@Composable
private fun FoodOverview(
    day: Load<FoodToday>,
    adding: Boolean,
    onGoals: () -> Unit,
    onPhoto: () -> Unit,
    onChoose: () -> Unit,
    onType: () -> Unit,
    onDelete: (MealEntryEntity) -> Unit,
) {
    val colors = LocalFootyColors.current
    // The date the numbers are for. Until they are read, the phone's own date stands in for the line at the top.
    val date = (day as? Load.Ready)?.value?.date ?: remember { LocalDate.now() }
    // One meal at a time shows its photo and its delete button.
    var openId by rememberSaveable { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = Space.x16)) {
            Row(
                Modifier.fillMaxWidth().padding(top = Space.x8),
                horizontalArrangement = Arrangement.spacedBy(Space.x16),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(FoodText.dayLine(date), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, color = colors.ink)
                IconChip(Icons.Rounded.Tune, "Food goals and photo setup", onGoals)
            }
            Spacer(Modifier.height(Space.x16))
            Loaded(day) { today ->
                Column {
                    LeftToday(today.food)
                    Spacer(Modifier.height(Space.x32))
                    if (today.meals.isEmpty()) {
                        EmptyState("No meals yet today", "Add your first meal with a photo, or type it in.")
                    } else {
                        MealList(today.meals, openId, onOpen = { openId = if (openId == it) null else it }, onDelete = onDelete)
                    }
                    Spacer(Modifier.height(Space.x16))
                }
            }
        }
        // Below the list and outside its scrolling, where a thumb reaches them at any scroll position.
        Column(Modifier.padding(Space.x16), verticalArrangement = Arrangement.spacedBy(Space.x8)) {
            // While one photo is on its way in, a second one can't be started.
            MainButton("Photograph a meal", onPhoto, enabled = !adding)
            Row(horizontalArrangement = Arrangement.spacedBy(Space.x8)) {
                QuietButton("Choose photo", onChoose, Modifier.weight(1f), enabled = !adding)
                QuietButton("Type it in", onType, Modifier.weight(1f))
            }
        }
    }
}

/** The calories left as the page's largest text, their bar with eaten and target, and the three macros side by side. */
@Composable
private fun LeftToday(food: DayFood) {
    val colors = LocalFootyColors.current
    val (number, words) = FoodText.leftParts(food.calories, "kcal")
    Row(
        // Read out as one sentence, and as the page's heading: "1,040 kcal left".
        Modifier.fillMaxWidth().clearAndSetSemantics {
            contentDescription = "$number $words"
            heading()
        },
        horizontalArrangement = Arrangement.spacedBy(Space.x8),
    ) {
        Text(number, Modifier.alignByBaseline(), style = MaterialTheme.typography.displayLarge, color = colors.ink, maxLines = 1, softWrap = false)
        Text(words, Modifier.alignByBaseline().weight(1f), style = MaterialTheme.typography.titleLarge, color = colors.ink)
    }
    Spacer(Modifier.height(Space.x16))
    // The heading has said what the bar shows, so a screen reader passes over the bar.
    AmountBar(food.calories, "kcal", Modifier.clearAndSetSemantics { }, thick = true)
    Spacer(Modifier.height(Space.x8))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(FoodText.eaten(food.calories), style = MaterialTheme.typography.bodyMedium, color = colors.ink)
        Text(FoodText.target(food.calories), style = MaterialTheme.typography.bodyMedium, color = colors.ink)
    }
    Spacer(Modifier.height(Space.x24))
    Row(horizontalArrangement = Arrangement.spacedBy(Space.x16)) {
        AmountBar(food.protein, "g", Modifier.weight(1f), label = "Protein")
        AmountBar(food.carbs, "g", Modifier.weight(1f), label = "Carbs")
        AmountBar(food.fat, "g", Modifier.weight(1f), label = "Fat")
    }
}

/** Today's meals, the newest first, each with its calories at the right under the one "kcal" that heads them. */
@Composable
private fun MealList(meals: List<MealEntryEntity>, openId: String?, onOpen: (String) -> Unit, onDelete: (MealEntryEntity) -> Unit) {
    val colors = LocalFootyColors.current
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
        Text("Today's meals", Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium, color = colors.ink)
        Text("kcal", style = MaterialTheme.typography.bodyMedium, color = colors.mute)
    }
    meals.forEachIndexed { index, meal ->
        if (index > 0) HorizontalDivider(thickness = 1.dp, color = colors.line)
        MealLine(meal, open = meal.id == openId, onOpen = { onOpen(meal.id) }, onDelete = { onDelete(meal) })
    }
}

/** One meal: its name over its macros, and its calories. A tap opens it to its photo and its delete button. */
@Composable
private fun MealLine(meal: MealEntryEntity, open: Boolean, onOpen: () -> Unit, onDelete: () -> Unit) {
    val colors = LocalFootyColors.current
    val shape = MaterialTheme.shapes.small
    val touches = remember { MutableInteractionSource() }
    val pressed by touches.collectIsPressedAsState()
    val focused by touches.collectIsFocusedAsState()
    Column {
        Row(
            Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = Space.x48)
                .clip(shape)
                // A row is too wide to sink like a button. It takes the quiet fill while a finger is on it, with no ripple.
                .then(if (pressed) Modifier.background(colors.quiet) else Modifier)
                .then(if (focused) Modifier.border(Space.x4, colors.ink, shape) else Modifier)
                .clickable(
                    interactionSource = touches,
                    indication = null,
                    onClickLabel = if (open) "close the meal" else "open the meal",
                    role = Role.Button,
                    onClick = onOpen,
                )
                .padding(vertical = Space.x8),
            horizontalArrangement = Arrangement.spacedBy(Space.x16),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(meal.name, style = MaterialTheme.typography.titleMedium, color = colors.ink)
                Text(FoodText.macros(meal.macros()), style = MaterialTheme.typography.bodyMedium, color = colors.mute)
            }
            Text(FoodText.grouped(meal.calories), style = MaterialTheme.typography.headlineMedium, color = colors.ink, maxLines = 1)
        }
        if (open) {
            Column(Modifier.padding(bottom = Space.x16), verticalArrangement = Arrangement.spacedBy(Space.x8)) {
                meal.photoName?.let { MealPhoto(it, meal.name) }
                QuietButton("Delete meal", onDelete)
            }
        }
    }
}

/** The photo a meal was saved with, or a line that says it is gone. Nothing shows while it is read. */
@Composable
private fun MealPhoto(file: String, meal: String) {
    val context = LocalContext.current.applicationContext
    // Null while the file is read. After that, the picture or the lack of one.
    val read by produceState<Result<Bitmap?>?>(null, file) {
        value = withContext(Dispatchers.IO) { runCatching { MealPhotos(context).preview(file) } }
    }
    val result = read ?: return
    val photo = result.getOrNull()
    if (photo == null) {
        Text(
            "Photos are kept for $KEPT_DAYS days, and this one is gone. The meal's numbers stay.",
            style = MaterialTheme.typography.bodyLarge,
            color = LocalFootyColors.current.mute,
        )
    } else {
        Image(
            remember(photo) { photo.asImageBitmap() },
            contentDescription = "Photo of $meal",
            modifier = Modifier.fillMaxWidth().aspectRatio(4f / 3f).clip(MaterialTheme.shapes.medium),
            contentScale = ContentScale.Crop,
        )
    }
}
