package app.footyos.progress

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
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.footyos.data.MatchRepository
import app.footyos.data.SettingsRepository
import app.footyos.data.TrainingRepository
import app.footyos.data.WeightRepository
import app.footyos.data.local.MatchEntity
import app.footyos.domain.CalorieAdvice
import app.footyos.domain.TrendText
import app.footyos.ui.components.Load
import app.footyos.ui.components.Messages
import app.footyos.ui.theme.EmptyState
import app.footyos.ui.theme.Loaded
import app.footyos.ui.theme.LocalFootyColors
import app.footyos.ui.theme.MainButton
import app.footyos.ui.theme.QuietButton
import app.footyos.ui.theme.Space
import java.time.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The Progress tab. It opens on the weight trend in words, with the weight chart, the newest
 * sprint and jump results and the last matches under it. A weigh-in and a test are each added
 * on a page of their own inside the tab, and the weekly calorie suggestion is applied here.
 *
 * [onMatch] opens the review of a match: of the one with the id it is given, or of today's
 * match when it is given none. With [startOnWeighIn] the tab opens on the page where a weigh-in
 * is entered. That holds for one opening: [onStartUsed] is called as soon as the page shows,
 * for whoever asked to take the wish back.
 */
@Composable
fun ProgressScreen(
    settings: SettingsRepository,
    weights: WeightRepository,
    matches: MatchRepository,
    training: TrainingRepository,
    messages: Messages,
    onMatch: (Long?) -> Unit,
    startOnWeighIn: Boolean = false,
    onStartUsed: () -> Unit = {},
) {
    val viewModel = viewModel { ProgressViewModel(settings, weights, matches, training) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    var page by rememberSaveable { mutableStateOf(if (startOnWeighIn) ProgressPage.WeighIn else ProgressPage.Overview) }
    // Also where the tab was kept on another page, and then the wish is spent.
    LaunchedEffect(startOnWeighIn) {
        if (startOnWeighIn) {
            page = ProgressPage.WeighIn
            onStartUsed()
        }
    }
    val scope = rememberCoroutineScope()
    var saving by remember { mutableStateOf(false) }

    /** Runs [write], says [done] and returns to the overview. When it fails, the form stays as it is. */
    fun save(done: String, failed: String, write: suspend () -> Unit) {
        if (saving) return
        saving = true
        scope.launch {
            try {
                // Once it has started, the write finishes even if the tab is left meanwhile.
                withContext(NonCancellable) { write() }
                page = ProgressPage.Overview
                messages.show(done)
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                messages.show(failed)
            } finally {
                saving = false
            }
        }
    }

    when (page) {
        ProgressPage.Overview -> Overview(
            state = state,
            onApply = { change -> messages.confirm("Calorie target updated") { viewModel.adjustCalories(change) } },
            onWeighIn = { page = ProgressPage.WeighIn },
            onTest = { page = ProgressPage.Test },
            onMatch = onMatch,
        )
        ProgressPage.WeighIn -> WeighInPage(
            saving = saving,
            onBack = { page = ProgressPage.Overview },
            onSave = { kilograms ->
                save("Weigh-in saved: ${ProgressText.oneDecimal(kilograms)} kg", "The weigh-in wasn't saved. Please try again.") { viewModel.saveWeight(kilograms) }
            },
        )
        ProgressPage.Test -> TestPage(
            saving = saving,
            onBack = { page = ProgressPage.Overview },
            onSave = { sprint10, sprint20, sprint30, jumpCm ->
                save("Test saved", "The test wasn't saved. Please try again.") { viewModel.saveTest(sprint10, sprint20, sprint30, jumpCm) }
            },
        )
    }
}

/** The Progress tab's own pages. It opens on the overview, and Back leads there from the other two. */
private enum class ProgressPage { Overview, WeighIn, Test }

@Composable
private fun Overview(
    state: Load<ProgressState>,
    onApply: (Int) -> Unit,
    onWeighIn: () -> Unit,
    onTest: () -> Unit,
    onMatch: (Long?) -> Unit,
) {
    val today = remember { LocalDate.now() }
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = Space.x16)) {
            Spacer(Modifier.height(Space.x8))
            Loaded(state) { progress ->
                Column {
                    Trend(progress, today, onApply)
                    Spacer(Modifier.height(Space.x32))
                    Tests(progress, onTest)
                    Spacer(Modifier.height(Space.x32))
                    Matches(ProgressText.newestMatches(progress.matches), today, onMatch)
                    Spacer(Modifier.height(Space.x16))
                }
            }
        }
        // Below the page and outside its scrolling, where a thumb reaches it at any scroll position.
        MainButton("Add a weigh-in", onWeighIn, Modifier.padding(Space.x16))
    }
}

/** The trend as the page's title, the planned date with the calorie check under it, and the chart. */
@Composable
private fun Trend(progress: ProgressState, today: LocalDate, onApply: (Int) -> Unit) {
    val colors = LocalFootyColors.current
    val weight = progress.weight
    val weighIns = remember(weight.weights) { ProgressText.weighIns(weight.weights) }
    // Null while there are too few weigh-ins for a trend, or the newest one is old.
    val advice = remember(weighIns, weight.settings, today) {
        CalorieAdvice.from(weighIns, weight.settings.calorieOffset, weight.settings.lastCalorieChange, today)
    }
    Text(
        TrendText.title(advice?.weeklyLossKg, weight.currentKg, hasWeighIns = weighIns.isNotEmpty()),
        Modifier.semantics { heading() },
        style = MaterialTheme.typography.headlineLarge,
        color = colors.ink,
    )
    Spacer(Modifier.height(Space.x8))
    val planned = ProgressText.planned(weight.currentKg, weight.settings.targetWeightKg, weight.goalDate, today)
    Text(
        if (advice == null) planned else "$planned ${ProgressText.advice(advice, today)}",
        style = MaterialTheme.typography.bodyLarge,
        color = colors.ink,
    )
    if (advice != null && advice.change != 0) {
        Spacer(Modifier.height(Space.x8))
        QuietButton("Apply", { onApply(advice.change) })
    }
    Spacer(Modifier.height(Space.x24))
    if (weighIns.isEmpty()) {
        EmptyState("No weigh-ins yet", "Your weight chart starts with the first one.")
    } else {
        WeightChart(weighIns, today)
    }
}

/** The newest result of each sprint and of the jump, side by side, each with its change since the time before. */
@Composable
private fun Tests(progress: ProgressState, onTest: () -> Unit) {
    val colors = LocalFootyColors.current
    SectionHead("Sprint and jump tests", "Add a test", onTest)
    if (progress.tests.isEmpty()) {
        EmptyState("No tests yet", "Time your sprints and measure a jump every 4 to 6 weeks.")
        return
    }
    val columns = remember(progress.tests) { ProgressText.tests(progress.tests) }
    Spacer(Modifier.height(Space.x8))
    Row(horizontalArrangement = Arrangement.spacedBy(Space.x8)) {
        columns.forEach { column ->
            // Read out in one piece: "10 m, 1.84 s, 0.05 faster".
            Column(Modifier.weight(1f).semantics(mergeDescendants = true) { }) {
                Text(column.label, style = MaterialTheme.typography.bodyMedium, color = colors.mute)
                Text(column.value, style = MaterialTheme.typography.titleLarge, color = colors.ink)
                Text(column.change, style = MaterialTheme.typography.bodySmall, color = colors.ink)
            }
        }
    }
}

/** The newest matches with their overall rating. A tap on one opens its review to change it. */
@Composable
private fun Matches(matches: List<MatchEntity>, today: LocalDate, onMatch: (Long?) -> Unit) {
    val colors = LocalFootyColors.current
    SectionHead("Matches, out of 10", "Log a match") { onMatch(null) }
    if (matches.isEmpty()) {
        EmptyState("No matches yet", "Log one after your next match and rate how it went.")
        return
    }
    matches.forEachIndexed { index, match ->
        if (index > 0) HorizontalDivider(thickness = 1.dp, color = colors.line)
        MatchLine(match, today) { onMatch(match.id) }
    }
}

/** A section's name with the button that adds to it at the right. */
@Composable
private fun SectionHead(title: String, action: String, onAction: () -> Unit) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Space.x16),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleMedium, color = LocalFootyColors.current.ink)
        QuietButton(action, onAction)
    }
}

/** One match: its day, what was scored, and its overall rating or a dash. */
@Composable
private fun MatchLine(match: MatchEntity, today: LocalDate, onOpen: () -> Unit) {
    val colors = LocalFootyColors.current
    val shape = MaterialTheme.shapes.small
    val touches = remember { MutableInteractionSource() }
    val pressed by touches.collectIsPressedAsState()
    val focused by touches.collectIsFocusedAsState()
    Row(
        Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = Space.x48)
            .clip(shape)
            // A row is too wide to sink like a button. It takes the quiet fill while a finger is on it, with no ripple.
            .then(if (pressed) Modifier.background(colors.quiet) else Modifier)
            .then(if (focused) Modifier.border(Space.x4, colors.ink, shape) else Modifier)
            .clickable(interactionSource = touches, indication = null, onClickLabel = "change this match", role = Role.Button, onClick = onOpen)
            .padding(vertical = Space.x8),
        horizontalArrangement = Arrangement.spacedBy(Space.x16),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(ProgressText.matchDay(match.date, today), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, color = colors.ink)
        Text(ProgressText.matchDetail(match.goals, match.assists), style = MaterialTheme.typography.bodyMedium, color = colors.mute)
        Text(
            ProgressText.rating(match.rating),
            // The number alone says little to a screen reader.
            // Wide enough for a 10, so one column of ratings lines up down the list.
            Modifier.widthIn(min = Space.x32).semantics { contentDescription = ProgressText.ratingSpoken(match.rating) },
            style = MaterialTheme.typography.headlineMedium,
            color = colors.ink,
            textAlign = TextAlign.End,
            maxLines = 1,
        )
    }
}
