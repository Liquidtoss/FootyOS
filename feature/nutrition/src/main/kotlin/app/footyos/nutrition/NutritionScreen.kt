package app.footyos.nutrition

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The Food tab. It opens on what is left to eat today, with the day's meals under it. From
 * there a meal is added with the camera, from the phone's pictures or by typing, and the icon
 * at the top leads to the goals and the setup of photo estimates.
 */
@Composable
fun NutritionScreen(dependencies: NutritionDependencies, messages: Messages) {
    val viewModel = viewModel { NutritionViewModel(dependencies.repository, dependencies.settings) }
    val day by viewModel.day.collectAsStateWithLifecycle()
    var page by rememberSaveable { mutableStateOf(FoodPage.Overview) }
    // What the meal page has yet to do as it opens. Saved, so that turning the phone doesn't open the camera again.
    var start by rememberSaveable { mutableStateOf<MealStart?>(null) }
    // A meal that is half entered waits here while the numbers are looked at, and is there again on the way back.
    val kept = rememberSaveableStateHolder()

    when (page) {
        FoodPage.Overview -> FoodOverview(
            day = day,
            onGoals = { page = FoodPage.Goals },
            onAdd = {
                start = it
                page = FoodPage.Meal
            },
            onDelete = { meal ->
                messages.confirm("${meal.name} deleted", undo = { deleted -> deleted?.let { viewModel.restoreMeal(it) } }) { viewModel.deleteMeal(meal.id) }
            },
        )
        FoodPage.Meal -> {
            // Back returns to the numbers first. Only from there does it leave the tab.
            BackHandler { page = FoodPage.Overview }
            Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(horizontal = Space.x16)) {
                IconChip(Icons.AutoMirrored.Filled.ArrowBack, "Back to Food", { page = FoodPage.Overview }, Modifier.padding(vertical = Space.x8))
                Text("Add a meal", Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineLarge, color = LocalFootyColors.current.ink)
                Spacer(Modifier.height(Space.x16))
                kept.SaveableStateProvider(MEAL_DRAFT) {
                    MealPhotoCard(
                        geminiKeys = dependencies.geminiKeys,
                        geminiAnalysis = dependencies.geminiAnalysis,
                        start = start,
                        onStarted = { start = null },
                        onSave = { meal, offline ->
                            viewModel.saveMeal(meal, offline)
                            messages.show("Meal saved: ${FoodText.grouped(meal.calories)} kcal")
                            page = FoodPage.Overview
                        },
                    )
                }
                Spacer(Modifier.height(Space.x16))
            }
        }
        FoodPage.Goals -> FoodGoals(
            day = day,
            keys = dependencies.geminiKeys,
            onSave = { protein, carbs, fat ->
                messages.confirm("Daily goals saved") {
                    viewModel.saveMacroGoals(protein, carbs, fat)
                    page = FoodPage.Overview
                }
            },
            onClear = { old ->
                messages.confirm("Previous daily totals cleared", undo = { _: Unit -> viewModel.restoreDayTotals(old) }) { viewModel.clearDayTotals(old) }
            },
            onBack = { page = FoodPage.Overview },
        )
    }
}

/** The Food tab's own pages. It opens on the overview, and Back leads there from the other two. */
private enum class FoodPage { Overview, Meal, Goals }

private const val MEAL_DRAFT = "meal"

private const val KEPT_DAYS = MealPhotos.RETENTION_MS / (24L * 60 * 60 * 1000)

/** What is left today, the day's meals, and the three ways to add one. */
@Composable
private fun FoodOverview(day: Load<FoodToday>, onGoals: () -> Unit, onAdd: (MealStart) -> Unit, onDelete: (MealEntryEntity) -> Unit) {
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
            MainButton("Photograph a meal", { onAdd(MealStart.Camera) })
            Row(horizontalArrangement = Arrangement.spacedBy(Space.x8)) {
                QuietButton("Choose photo", { onAdd(MealStart.Gallery) }, Modifier.weight(1f))
                QuietButton("Type it in", { onAdd(MealStart.Type) }, Modifier.weight(1f))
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
            style = MaterialTheme.typography.bodyMedium,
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
