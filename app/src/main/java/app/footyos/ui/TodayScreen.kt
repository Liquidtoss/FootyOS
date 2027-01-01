package app.footyos.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ScrollState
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.footyos.data.NutritionRepository
import app.footyos.data.SettingsRepository
import app.footyos.data.WeightRepository
import app.footyos.domain.Amount
import app.footyos.domain.DayFood
import app.footyos.domain.FieldDrills
import app.footyos.domain.KeyMove
import app.footyos.domain.SessionKind
import app.footyos.domain.Side
import app.footyos.domain.Skill
import app.footyos.domain.TodayHero
import app.footyos.domain.WeekPlan
import app.footyos.ui.components.DemoDialog
import app.footyos.ui.components.Load
import app.footyos.ui.theme.AmountBar
import app.footyos.ui.theme.FieldView
import app.footyos.ui.theme.FieldViews
import app.footyos.ui.theme.IconChip
import app.footyos.ui.theme.LocalFootyColors
import app.footyos.ui.theme.MainButton
import app.footyos.ui.theme.Motion
import app.footyos.ui.theme.Pitch
import app.footyos.ui.theme.PitchRun
import app.footyos.ui.theme.QuietButton
import app.footyos.ui.theme.Space
import app.footyos.ui.theme.TabBarHeight
import app.footyos.ui.theme.moved
import app.footyos.ui.theme.pitchWords
import java.time.DayOfWeek
import java.time.LocalDate
import kotlinx.coroutines.launch

/**
 * Today: two pages over one football field that runs from edge to edge. The first names the
 * day's session, with one button for it and a panel with the day in numbers above the tab bar.
 * Scrolling on to the second pulls the view back until the whole field shows, with the drills on
 * it where they start. Opening one brings its part of the field above a panel with its words, and
 * the pages stay where they are until it is closed. Today draws under the status bar and under the
 * bar of tabs, and keeps its words clear of both.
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

    val run = hero.run?.let(::pitchRun)

    val pager = rememberPagerState { 2 }
    val settling = rememberSettling(pager)
    val dayScroll = rememberScrollState()
    val fieldScroll = rememberScrollState()
    // How the field lies under each page while that page isn't scrolled. Each page says it when it is laid out.
    var first by remember { mutableStateOf(FieldView(top = 0f, metre = 0f)) }
    var whole by remember { mutableStateOf(FieldView(top = 0f, metre = 0f)) }

    // And how it lies under the open drill.
    var near by remember { mutableStateOf(FieldView(top = 0f, metre = 0f)) }

    // Kept by name, so a name that is no longer known means none.
    var choice by rememberSaveable { mutableStateOf<String?>(null) }
    var openId by rememberSaveable { mutableStateOf<String?>(null) }
    var mirrored by rememberSaveable { mutableStateOf(false) }
    var watching by rememberSaveable { mutableStateOf(false) }
    val drill = remember(openId, mirrored) { FieldDrills.byId(openId)?.let { if (mirrored) it.mirrored() else it } }
    val opening = moved(if (drill != null) 1f else 0f, Motion.Land)
    val closed by remember(opening) { derivedStateOf { opening.value == 0f } }
    // A drill that was closed stays drawn until the field is back.
    var latest by remember { mutableStateOf(drill) }
    if (drill != null) latest = drill
    val drawn = if (drill == null && closed) null else latest

    // The way the field lies on the screen now. Read it only while placing or drawing, because it changes with every frame of a scroll.
    val seen = {
        val page = FieldViews.between(
            first.copy(top = first.top - dayScroll.value),
            whole.copy(top = whole.top - fieldScroll.value),
            pager.share,
        )
        FieldViews.between(page, near, opening.value)
    }

    val scope = rememberCoroutineScope()
    val toField: () -> Unit = { scope.launch { settling.turnTo(FIELD) } }
    val toDay: () -> Unit = { scope.launch { settling.turnTo(DAY) } }
    val close = { openId = null }
    BackHandler(enabled = drill != null || pager.currentPage == FIELD || pager.targetPage == FIELD) { if (drill != null) close() else toDay() }

    // Turning the phone or scrolling without a finger can stop the pages between two, where nothing lets go of them.
    val still by remember { derivedStateOf { !pager.isScrollInProgress && !dayScroll.isScrollInProgress && !fieldScroll.isScrollInProgress } }
    LaunchedEffect(still) { if (still && pager.between) pager.scrollToPage(pager.currentPage) }
    // The field view starts at its title and without a drill each time it comes. One can still open in the moment before the pages set off.
    LaunchedEffect(pager.settledPage) {
        if (pager.settledPage == DAY) {
            close()
            fieldScroll.scrollTo(0)
        }
    }

    Box(Modifier.fillMaxSize()) {
        Pitch(
            run,
            lit = true,
            // The pages cover it for a screen reader, so the first of them says what it shows.
            Modifier.fillMaxSize().clearAndSetSemantics { },
            view = seen,
            // The run belongs to the first screen and is gone halfway to the other.
            runAlpha = { (1f - 2 * pager.share).coerceAtLeast(0f) },
            drill = drawn,
            drillAlpha = { opening.value },
        )
        VerticalPager(
            pager,
            Modifier.fillMaxSize().then(settling.finger),
            beyondViewportPageCount = 1,
            flingBehavior = settling,
            userScrollEnabled = drill == null,
            pageNestedScrollConnection = settling.connection,
            // The field behind can't stretch along with a page, so the pages don't stretch either.
            overscrollEffect = null,
        ) { page ->
            if (page == DAY) {
                Day(
                    dayScroll,
                    pitchWords(run),
                    onField = { first = it },
                    heading = { Heading(TodayText.date(date), hero.title, TodayText.line(date.dayOfWeek), onWeek = { open(Destination.Schedule) }) },
                    foot = { Foot(hero.button, onButton, state, date.dayOfWeek, onWeighIn, open, toField) },
                )
            } else {
                FieldPage(
                    fieldScroll,
                    share = { pager.share },
                    view = seen,
                    choice = Skill.entries.find { it.name == choice },
                    today = hero.run,
                    onChoice = { choice = it?.name },
                    open = drill != null,
                    opening = { opening.value },
                    onOpen = {
                        // Only while the pages rest on the field. On their way, or with another finger pulling them, they can end on the first.
                        if (still && !pager.between) {
                            // It always opens on its own side.
                            openId = it.id
                            mirrored = false
                            watching = false
                        }
                    },
                    onBack = toDay,
                    onField = { whole = it },
                )
            }
        }
        if (drawn != null) {
            OpenDrill(
                drawn,
                opening = { opening.value },
                view = seen,
                onView = { near = it },
                onWatch = if (clipOf(drawn) == null) null else ({ watching = true }),
                onMirror = { mirrored = !mirrored },
                onClose = close,
            )
        }
    }

    val clip = drill?.let(::clipOf)
    if (watching && clip != null) DemoDialog(clip, startRight = drill.side == Side.Right) { watching = false }
}

// The two pages of Today, from the top.
private const val DAY = 0
private const val FIELD = 1

/**
 * The first page: [heading] at the top, [foot] at the bottom, and the field in the gap between
 * them, for which a screen reader says [words]. It scrolls only where the phone is too short for
 * all of it. [onField] is told how the field has to lie to start under the heading.
 */
@Composable
private fun Day(scroll: ScrollState, words: String, onField: (FieldView) -> Unit, heading: @Composable () -> Unit, foot: @Composable () -> Unit) {
    val density = LocalDensity.current
    Column(Modifier.fillMaxSize().verticalScroll(scroll, overscrollEffect = null), verticalArrangement = Arrangement.SpaceBetween) {
        Box(
            Modifier.onSizeChanged {
                // The goal line starts clear of the last line of words, which the lamps in its corners would wash out.
                onField(with(density) { FieldViews.first(it.width.toFloat(), edge = Space.x8.toPx(), top = it.height + Space.x48.toPx()) })
            },
        ) { heading() }
        Spacer(Modifier.fillMaxWidth().height(PitchWindow).semantics { contentDescription = words })
        foot()
    }
}

/** The least of the pitch that shows between the words and the button: enough for the goal and its lamps. */
private val PitchWindow = Space.x48 + Space.x48

private fun pitchRun(move: KeyMove): PitchRun = when (move) {
    KeyMove.CutInside -> PitchRun.CutInside
    KeyMove.BodyFeint -> PitchRun.BodyFeint
    KeyMove.StopAndGo -> PitchRun.StopAndGo
}

/** The date with the chip for the week beside it, the day's session as the screen's title, and one line about it, in ink on the grass. */
@Composable
private fun Heading(date: String, title: String, line: String, onWeek: () -> Unit) {
    val colors = LocalFootyColors.current
    Column(Modifier.fillMaxWidth().statusBarsPadding().padding(start = Space.x16, top = Space.x16, end = Space.x16)) {
        Row(horizontalArrangement = Arrangement.spacedBy(Space.x16), verticalAlignment = Alignment.CenterVertically) {
            Text(date, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, color = colors.ink)
            IconChip(Icons.Outlined.CalendarMonth, "Your week", onWeek, plain = true)
        }
        Spacer(Modifier.height(Space.x8))
        Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineLarge, color = colors.ink)
        Spacer(Modifier.height(Space.x8))
        Text(line, style = MaterialTheme.typography.bodyLarge, color = colors.ink)
    }
}

/** The screen's one main button, the panel of numbers and the way to the whole field, standing on the bar of tabs. */
@Composable
private fun Foot(
    button: String,
    onButton: () -> Unit,
    state: Load<TodayState>,
    today: DayOfWeek,
    onWeighIn: () -> Unit,
    open: (Destination) -> Unit,
    toField: () -> Unit,
) {
    Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = TabBarHeight)) {
        MainButton(button, onButton, Modifier.padding(horizontal = Space.x16))
        Spacer(Modifier.height(Space.x16))
        Numbers(state, today, onWeighIn, open, Modifier.padding(horizontal = Space.x8))
        Spacer(Modifier.height(Space.x8))
        IconChip("Drills on the field", toField, Modifier.align(Alignment.CenterHorizontally), plain = true) {
            Row(
                // Fills the chip, whose own tint lets the field's lines through the words.
                Modifier.background(LocalFootyColors.current.surface).defaultMinSize(minHeight = Space.x48).padding(horizontal = Space.x16),
                horizontalArrangement = Arrangement.spacedBy(Space.x8),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Drills on the field")
                Icon(Icons.Outlined.ExpandMore, contentDescription = null, modifier = Modifier.size(Space.x24))
            }
        }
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
