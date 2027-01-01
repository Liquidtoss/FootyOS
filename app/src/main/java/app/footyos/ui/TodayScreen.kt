package app.footyos.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.footyos.data.NutritionRepository
import app.footyos.data.SettingsRepository
import app.footyos.data.WeightRepository
import app.footyos.domain.Amount
import app.footyos.domain.DayFood
import app.footyos.domain.KeyMove
import app.footyos.domain.SessionKind
import app.footyos.domain.TodayHero
import app.footyos.domain.WeekPlan
import app.footyos.ui.components.Load
import app.footyos.ui.theme.AmountBar
import app.footyos.ui.theme.LocalFootyColors
import app.footyos.ui.theme.MainButton
import app.footyos.ui.theme.Pitch
import app.footyos.ui.theme.PitchRun
import app.footyos.ui.theme.QuietButton
import app.footyos.ui.theme.Space
import app.footyos.ui.theme.TabBarHeight
import java.time.DayOfWeek
import java.time.LocalDate

/**
 * Today: the pitch from edge to edge with the day's session named over it, one button for that
 * session, and a panel with the day in numbers above the tab bar. It draws under the status bar
 * and under the bar of tabs, and keeps its words clear of both. The chip for the week lies over
 * the top right corner and belongs to the frame of the app, because glass has to be in front.
 *
 * The main button leads where [sessionPage] says: through [onGym] to one of the two gym
 * sessions, and through [open] anywhere else. [open] also leads to Food and to the week.
 * [onWeighIn] leads straight to the page where a weigh-in is entered.
 */
@Composable
internal fun TodayScreen(
    settings: SettingsRepository,
    weights: WeightRepository,
    nutrition: NutritionRepository,
    onGym: (SessionKind) -> Unit,
    onWeighIn: () -> Unit,
    open: (Destination) -> Unit,
) {
    val viewModel = viewModel { TodayViewModel(settings, weights, nutrition) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    // The date comes with the numbers once they are read, and then moves on with them at midnight.
    val opened = remember { LocalDate.now() }
    val date = (state as? Load.Ready)?.value?.food?.date ?: opened
    val hero = remember(date) { TodayHero.on(date.dayOfWeek) }
    val onButton = {
        val page = sessionPage(hero.target, WeekPlan.on(date.dayOfWeek).kind)
        if (page == Destination.Training) onGym(hero.target) else open(page)
    }

    // Scrolls only where the phone is too short for all of it. Otherwise the three parts fill the screen exactly.
    SubcomposeLayout(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) { constraints ->
        val width = constraints.maxWidth
        val heading = subcompose(Part.Heading) { Heading(TodayText.date(date), hero.title, TodayText.line(date.dayOfWeek)) }
            .first().measure(Constraints.fixedWidth(width))
        val foot = subcompose(Part.Foot) {
            Foot(hero.button, onButton, state, date.dayOfWeek, onWeighIn, open)
        }.first().measure(Constraints.fixedWidth(width))
        // Inside the scrolling, the least height is the height of the screen.
        val height = maxOf(constraints.minHeight, heading.height + PitchWindow.roundToPx() + foot.height)
        // The goal line starts clear of the last line of words, which the lamps in its corners would wash out.
        val goalLine = heading.height.toDp() + Space.x48
        val pitch = subcompose(Part.Pitch) { Pitch(hero.run?.let(::pitchRun), lit = true, top = goalLine) }
            .first().measure(Constraints.fixed(width, height))
        layout(width, height) {
            pitch.place(0, 0)
            heading.place(0, 0)
            foot.place(0, height - foot.height)
        }
    }
}

/** The three things Today lays out: the words at the top, the button and panel at the bottom, and the pitch behind both. */
private enum class Part { Heading, Foot, Pitch }

/** The least of the pitch that shows between the words and the button: enough for the goal and its lamps. */
private val PitchWindow = Space.x48 + Space.x48

private fun pitchRun(move: KeyMove): PitchRun = when (move) {
    KeyMove.CutInside -> PitchRun.CutInside
    KeyMove.BodyFeint -> PitchRun.BodyFeint
    KeyMove.StopAndGo -> PitchRun.StopAndGo
}

/** The date, the day's session as the screen's title, and one line about it, in ink on the grass. */
@Composable
private fun Heading(date: String, title: String, line: String) {
    val colors = LocalFootyColors.current
    Column(Modifier.fillMaxWidth().statusBarsPadding().padding(start = Space.x16, top = Space.x16, end = Space.x16)) {
        // As high as the chip for the week beside it, and ending before it.
        Box(Modifier.defaultMinSize(minHeight = Space.x48).padding(end = Space.x48 + Space.x16), contentAlignment = Alignment.CenterStart) {
            Text(date, style = MaterialTheme.typography.titleMedium, color = colors.ink)
        }
        Spacer(Modifier.height(Space.x8))
        Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineLarge, color = colors.ink)
        Spacer(Modifier.height(Space.x8))
        Text(line, style = MaterialTheme.typography.bodyLarge, color = colors.ink)
    }
}

/** The screen's one main button and the panel of numbers, standing on the bar of tabs. */
@Composable
private fun Foot(button: String, onButton: () -> Unit, state: Load<TodayState>, today: DayOfWeek, onWeighIn: () -> Unit, open: (Destination) -> Unit) {
    Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = TabBarHeight)) {
        MainButton(button, onButton, Modifier.padding(horizontal = Space.x16))
        Spacer(Modifier.height(Space.x16))
        Numbers(state, today, onWeighIn, open, Modifier.padding(horizontal = Space.x8))
        Spacer(Modifier.height(Space.x8))
    }
}

/**
 * The day in numbers on a solid panel: what is left to eat, the week with today marked, and the
 * newest weight with its trend. The first leads to Food, the second to the week, and "Weigh in"
 * to the page where one is entered. Until the numbers are read their places stay empty, so
 * nothing jumps when they come.
 */
@Composable
private fun Numbers(state: Load<TodayState>, today: DayOfWeek, onWeighIn: () -> Unit, open: (Destination) -> Unit, modifier: Modifier = Modifier) {
    val colors = LocalFootyColors.current
    val ready = (state as? Load.Ready)?.value
    Column(
        // What can be tapped in here lies half a step in from the edge, and its corners follow the panel's.
        modifier.fillMaxWidth().clip(MaterialTheme.shapes.extraLarge).background(colors.surface).padding(Space.x8),
        verticalArrangement = Arrangement.spacedBy(Space.x8),
    ) {
        if (state is Load.Failed) {
            Text(
                "Today's numbers didn't load. Close the app and open it again.",
                Modifier.padding(Space.x8),
                style = MaterialTheme.typography.bodyLarge,
                color = colors.mute,
            )
            Week(today) { open(Destination.Schedule) }
        } else {
            LeftToEat(ready?.food?.food) { open(Destination.Nutrition) }
            Week(today) { open(Destination.Schedule) }
            Weight(ready?.let { TodayText.weight(it.weight, it.food.date) }, onWeighIn)
        }
    }
}

/** Calories left as the panel's large number, protein left beside it, and the calories as a bar. Null draws it empty. */
@Composable
private fun LeftToEat(food: DayFood?, onOpen: () -> Unit) {
    val colors = LocalFootyColors.current
    val (number, words) = food?.let { TodayText.left(it.calories, "kcal") } ?: ("" to "")
    val protein = food?.protein?.text("g protein").orEmpty()
    Column(
        Modifier
            .fillMaxWidth()
            .tappable(MaterialTheme.shapes.large, "open Food", onOpen)
            // Read out as one sentence: "1,040 kcal left, 55 g protein left".
            .clearAndSetSemantics { contentDescription = if (food == null) "Food" else "$number $words, $protein" }
            .padding(Space.x8),
        verticalArrangement = Arrangement.spacedBy(Space.x8),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.x8)) {
            Text(number, Modifier.alignByBaseline(), style = MaterialTheme.typography.headlineLarge, color = colors.ink, maxLines = 1, softWrap = false)
            Text(
                words,
                Modifier.alignByBaseline().weight(1f),
                style = MaterialTheme.typography.titleMedium,
                color = colors.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(protein, Modifier.alignByBaseline(), style = MaterialTheme.typography.bodyMedium, color = colors.mute, maxLines = 1)
        }
        AmountBar(food?.calories ?: Amount(eaten = 0, target = 0), "kcal")
    }
}

/**
 * The seven days of the plan, each over its kind of session, with [today] on ink. Every day
 * leads to the same page, so the row is one thing to tap and not seven narrow ones.
 */
@Composable
private fun Week(today: DayOfWeek, onOpen: () -> Unit) {
    val colors = LocalFootyColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .tappable(MaterialTheme.shapes.large, "open Your week", onOpen)
            .clearAndSetSemantics { contentDescription = TodayText.week(today) }
            .padding(horizontal = Space.x8),
    ) {
        WeekPlan.days.forEach { plan ->
            val marked = plan.day == today
            val text = if (marked) colors.ground else colors.ink
            Column(
                Modifier
                    .weight(1f)
                    .clip(MaterialTheme.shapes.medium)
                    .then(if (marked) Modifier.background(colors.ink) else Modifier)
                    .padding(vertical = Space.x8),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(TodayText.shortDay(plan.day), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = text, maxLines = 1)
                Text(plan.kind.name, style = MaterialTheme.typography.bodySmall, color = text, maxLines = 1)
            }
        }
    }
}

/** The newest weight in ink with its trend after it, and the button that leads to adding a weigh-in. Null draws the line empty. */
@Composable
private fun Weight(line: Pair<String, String>?, onWeighIn: () -> Unit) {
    val colors = LocalFootyColors.current
    val newest = MaterialTheme.typography.titleMedium.toSpanStyle().copy(color = colors.ink, fontWeight = FontWeight.Bold)
    Row(
        Modifier.fillMaxWidth().padding(horizontal = Space.x8),
        horizontalArrangement = Arrangement.spacedBy(Space.x16),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            buildAnnotatedString {
                withStyle(newest) { append(line?.first.orEmpty()) }
                append(line?.second.orEmpty())
            },
            Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.mute,
        )
        QuietButton("Weigh in", onWeighIn)
    }
}

/**
 * Makes one thing to tap of a part of the panel. It is too wide to sink like a button, so it
 * takes the quiet fill while a finger is on it, with no ripple, and a ring under a keyboard's
 * focus. [does] finishes a screen reader's "double tap to".
 */
@Composable
private fun Modifier.tappable(shape: Shape, does: String, onClick: () -> Unit): Modifier {
    val colors = LocalFootyColors.current
    val touches = remember { MutableInteractionSource() }
    val pressed by touches.collectIsPressedAsState()
    val focused by touches.collectIsFocusedAsState()
    return this
        .defaultMinSize(minHeight = Space.x48)
        .clip(shape)
        .then(if (pressed) Modifier.background(colors.quiet) else Modifier)
        .then(if (focused) Modifier.border(Space.x4, colors.ink, shape) else Modifier)
        .clickable(interactionSource = touches, indication = null, onClickLabel = does, role = Role.Button, onClick = onClick)
}
