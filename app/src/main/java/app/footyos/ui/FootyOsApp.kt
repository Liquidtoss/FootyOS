package app.footyos.ui

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.SnackbarHost
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.rememberLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import app.footyos.FootyOsApplication
import app.footyos.data.AppContainer
import app.footyos.domain.SessionKind
import app.footyos.football.MatchScreen
import app.footyos.nutrition.NutritionScreen
import app.footyos.progress.ProgressScreen
import app.footyos.schedule.ScheduleScreen
import app.footyos.ui.components.Messages
import app.footyos.ui.theme.GlassHost
import app.footyos.ui.theme.IconChip
import app.footyos.ui.theme.LeaveDialog
import app.footyos.ui.theme.LocalFootyColors
import app.footyos.ui.theme.Space
import app.footyos.ui.theme.TabBar
import app.footyos.ui.theme.TabBarHeight
import app.footyos.ui.theme.TabItem
import java.time.LocalDate
import kotlin.math.roundToInt

/**
 * The frame around every screen: the page of the selected tab or the cover lying over it, and
 * the bottom bar in front. A swipe sideways leads to the next tab, as a tap in the bar does. A cover and a page that has taken the whole screen have no bar.
 */
@Composable
fun FootyOsApp(link: Uri?, onLinkOpened: () -> Unit) {
    val container = (LocalContext.current.applicationContext as FootyOsApplication).container
    val colors = LocalFootyColors.current
    var nav by rememberSaveable(stateSaver = NavSaver) {
        mutableStateOf(linkTarget(link)?.let { NavState().open(it.page) } ?: NavState())
    }
    // Which of the two gym sessions the Training page shows, and the day that was settled on. The
    // date is read whenever something happens, never kept: the app can stay open over midnight.
    var gym by rememberSaveable(stateSaver = GymSaver) {
        val today = LocalDate.now()
        mutableStateOf(linkTarget(link)?.gym?.let { GymChoice(it, today) } ?: GymChoice.due(today))
    }
    // True from a tap on Today's "Weigh in" until Progress has opened on its entry page for it.
    var weighIn by remember { mutableStateOf(false) }
    // True while the page on show has taken the whole screen, as a guided exercise does while it runs and a meal photo does.
    // Kept with the saved state, so a session that was running is known to be when the app is put together again.
    var fullScreen by rememberSaveable { mutableStateOf(false) }
    // True while the match review or the meal photo on show holds something that isn't saved.
    var unsaved by remember { mutableStateOf(false) }
    // The stored match the review on show is for. Null for today's match, which is what every way in but Progress opens.
    var matchId by rememberSaveable { mutableStateOf<Long?>(null) }
    // What going where the user asked to does, while either was so. It waits for their answer.
    var leave by remember { mutableStateOf<(() -> Unit)?>(null) }
    val pages = rememberSaveableStateHolder()
    // How often Today was asked for. Today alone is keyed by it, because what a page kept is only found again under the same keys.
    var todays by rememberSaveable { mutableIntStateOf(0) }
    val swipe = rememberTabSwipe()
    // The page Train was left on and the day of that, for a swipe back to it. A tap on Train leads to the day's own.
    var trainLeft by rememberSaveable { mutableStateOf<Destination?>(null) }
    var trainLeftOn by rememberSaveable { mutableLongStateOf(0) }
    // What the page beside the one on show says about the whole screen and about unsaved things. It counts once that page is the one on show.
    val wholeBeside = remember { mutableMapOf<Destination, Boolean>() }
    val unsavedBeside = remember { mutableMapOf<Destination, Boolean>() }

    /** Shows [next]. Today opens on its first screen, and only [back] or a swipe leads to it as it was left. */
    fun go(next: NavState, back: Boolean = false) {
        if (next.showing != nav.showing || next.resets != nav.resets) swipe.clear()
        if (next.showing == Destination.Today && !back) {
            pages.removeState(Destination.Today.name)
            todays++
        }
        if (next.resets != nav.resets) {
            // The tab starts over, so what its screens kept is dropped.
            Destination.entries.filter { NavState(it).tab == next.tab }.forEach { pages.removeState(it.name) }
        }
        // Coming to Train from elsewhere on a later day, or starting it over, shows the session due today.
        gym = gym.after(nav, next, LocalDate.now())
        if (nav.tab == Tab.Train) {
            trainLeft = nav.page
            trainLeftOn = LocalDate.now().toEpochDay()
        }
        if (next.showing != nav.showing) {
            fullScreen = false
            unsaved = false
            // A review that was left starts empty the next time, whether it was saved or given up.
            if (nav.showing == Destination.Match) {
                pages.removeState(Destination.Match.name)
                matchId = null
            }
        }
        nav = next
    }

    /** Goes to [next], after asking first when that would end what fills the screen now or lose what was entered. */
    fun move(next: NavState, back: Boolean = false) {
        if ((fullScreen || unsaved) && next.showing != nav.showing) leave = { go(next, back) } else go(next, back)
    }

    fun back() {
        nav.back()?.let { move(it, back = true) }
    }

    /** Opens the review of the stored match [id], or of today's match without one. */
    fun openMatch(id: Long?) {
        // The review reads its match once, when it comes on show, so one that is open keeps the match it has.
        if (nav.showing != Destination.Match) matchId = id
        move(nav.open(Destination.Match))
    }

    LaunchedEffect(link) {
        if (link == null) return@LaunchedEffect
        linkTarget(link)?.let { target ->
            // A gym session that is under way keeps the screen: a link never swaps it for the other one.
            val underWay = fullScreen && nav.showing == Destination.Training
            if (target.page == Destination.Training && !underWay) {
                val today = LocalDate.now()
                // A reminder names its session. A link that names none gets the one due today.
                gym = target.gym?.let { GymChoice(it, today) } ?: gym.entering(today)
            }
            move(nav.open(target.page))
        }
        // So the same link works again, and Back isn't undone.
        onLinkOpened()
    }

    // Left with Train on show and back in front on a later day, still running or put together again
    // from its saved state: nothing navigates, so the choice is looked at here. A gym session that is
    // under way keeps the screen.
    LifecycleStartEffect(Unit) {
        gym = gym.returning(LocalDate.now(), underWay = fullScreen && nav.showing == Destination.Training)
        onStopOrDispose { }
    }

    BackHandler(enabled = nav.back() != null) { back() }

    val messages = viewModel { Messages() }
    val barShown = nav.cover == null && !fullScreen
    val barSpace = if (barShown) TabBarHeight else 0.dp
    CompositionLocalProvider(LocalContentColor provides colors.ink) {
        GlassHost(
            Modifier.fillMaxSize(),
            behind = {
                // The ground is part of what the glass sees, so the bar never shows through to nothing.
                Box(
                    Modifier.fillMaxSize().background(colors.ground).swipesTabs(
                        swipe,
                        { nav },
                        // What would be lost by leaving is asked about first, which a page that is half gone can't do.
                        enabled = barShown && !unsaved,
                        next = { side ->
                            val today = LocalDate.now()
                            nav.beside(side, trainLeft?.takeIf { trainLeftOn == today.toEpochDay() } ?: trainPageOn(today.dayOfWeek))
                        },
                        // The pages lie side by side, so each is found as it was left, the way Back finds Today.
                        onTurn = {
                            go(it, back = true)
                            fullScreen = wholeBeside.remove(it.showing) == true
                            unsaved = unsavedBeside.remove(it.showing) == true
                        },
                    ),
                ) {
                    val beside = swipe.beside
                    for (at in listOfNotNull(nav, beside?.nav)) key(at.showing, at.resets, if (at.showing == Destination.Today) todays else 0) {
                        // Today draws its pitch under the status bar and under the tabs, and keeps clear of both itself.
                        val edgeToEdge = at.showing == Destination.Today
                        val within = if (edgeToEdge) Modifier else Modifier.statusBarsPadding().navigationBarsPadding().padding(bottom = barSpace)
                        val side = if (at === nav) 0 else beside?.side ?: 0
                        val onShow = { nav.showing == at.showing }
                        Column(Modifier.offset { IntOffset(swipe.offset.roundToInt() + side * swipe.width, 0) }.fillMaxSize().then(within)) {
                            if (at.cover != null) {
                                IconChip(Icons.AutoMirrored.Filled.ArrowBack, "Back", ::back, Modifier.padding(horizontal = Space.x16, vertical = Space.x8))
                            }
                            // A page that is only half in view loads what it shows, but nothing runs in it: no session and no clip.
                            val awake = rememberLifecycleOwner(if (at === nav) Lifecycle.State.RESUMED else Lifecycle.State.STARTED)
                            CompositionLocalProvider(LocalLifecycleOwner provides awake) { pages.SaveableStateProvider(at.showing.name) {
                                Page(at.showing, container, messages, gym.after(nav, at, LocalDate.now()).kind, fullScreen && onShow(), matchId, weighIn,
                                    // Asked for by its name alone, the review is for today's match.
                                    open = { if (it == Destination.Match) openMatch(null) else move(nav.open(it)) },
                                    onMatch = ::openMatch,
                                    // Picked by hand, on the switch or with Today's button, it stays for the day.
                                    onGym = { gym = GymChoice(it, LocalDate.now()); move(nav.open(Destination.Training)) },
                                    onWeighIn = {
                                        // Progress opens on its entry page this once, not where it was left.
                                        weighIn = true
                                        pages.removeState(Destination.Progress.name)
                                        move(nav.open(Destination.Progress))
                                    },
                                    onWeighInOpened = { weighIn = false },
                                    onFullScreen = { if (onShow()) fullScreen = it else wholeBeside[at.showing] = it },
                                    onUnsaved = { if (onShow()) unsaved = it else unsavedBeside[at.showing] = it },
                                    // Nothing is left to lose by then, so these two go without asking.
                                    onMatchSaved = { go(nav.open(Destination.Progress)) },
                                    onSessionDone = { go(nav.open(it)) })
                            } }
                        }
                    }
                    // Last, so it comes before what the pages do on Back: while they move, Back only brings them to rest.
                    if (beside != null) BackHandler { swipe.clear() }
                }
            },
            front = {
                SnackbarHost(messages.host, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = barSpace))
                if (barShown) {
                    val onTab = { index: Int -> move(nav.select(Tab.entries[index], trainPageOn(LocalDate.now().dayOfWeek))) }
                    TabBar(Tabs, nav.tab.ordinal, onTab, Modifier.align(Alignment.BottomCenter))
                }
            },
        )
    }

    leave?.let { goThere ->
        if (unsaved) {
            LeaveDialog(onStay = { leave = null }, onLeave = { leave = null; goThere() })
        } else {
            LeaveDialog(
                onStay = { leave = null },
                onLeave = { leave = null; goThere() },
                title = "Leave this session?",
                detail = "The exercise you are doing stops here. Sets you already logged stay saved.",
            )
        }
    }
}

/** The screen for [showing]. */
@Composable
private fun Page(
    showing: Destination,
    container: AppContainer,
    messages: Messages,
    gym: SessionKind,
    fullScreen: Boolean,
    matchId: Long?,
    weighIn: Boolean,
    open: (Destination) -> Unit,
    onMatch: (Long?) -> Unit,
    onGym: (SessionKind) -> Unit,
    onWeighIn: () -> Unit,
    onWeighInOpened: () -> Unit,
    onFullScreen: (Boolean) -> Unit,
    onUnsaved: (Boolean) -> Unit,
    onMatchSaved: () -> Unit,
    onSessionDone: (Destination) -> Unit,
) {
    when (showing) {
        Destination.Today -> TodayScreen(container.settingsRepository, container.weightRepository, container.nutrition.repository, onGym, onWeighIn, open)
        Destination.Nutrition -> NutritionScreen(container.nutrition, messages, onFullScreen = onFullScreen, onUnsaved = onUnsaved)
        Destination.Training, Destination.Soccer -> TrainPage(
            page = showing,
            gym = gym,
            onPick = { if (it == SessionKind.Ball) open(Destination.Soccer) else onGym(it) },
            fullScreen = fullScreen,
            onFullScreen = onFullScreen,
            training = container.trainingRepository,
            nutrition = container.nutrition.repository,
            settings = container.settingsRepository,
            onMatch = { onMatch(null) },
            onDone = onSessionDone,
        )
        Destination.Progress -> ProgressScreen(
            container.settingsRepository, container.weightRepository, container.matchRepository, container.trainingRepository, messages, onMatch,
            startOnWeighIn = weighIn,
            onStartUsed = onWeighInOpened,
        )
        Destination.Schedule -> ScheduleScreen(container.reminderScheduler, container.settingsRepository, messages)
        Destination.Match -> MatchScreen(container.matchRepository, messages, onChanged = onUnsaved, onSaved = onMatchSaved, matchId = matchId)
    }
}

private val Tabs = listOf(
    TabItem(Tab.Today.name, Icons.Outlined.Home),
    TabItem(Tab.Train.name, Icons.Outlined.FitnessCenter),
    TabItem(Tab.Food.name, Icons.Outlined.Restaurant),
    TabItem(Tab.Progress.name, Icons.Outlined.Insights),
)

// Kept as names, and read back leniently: a state saved by another version of the app must
// never stop this one from opening.
private val NavSaver = listSaver<NavState, Any?>(
    save = { listOf(it.page.name, it.cover?.name, it.resets) },
    restore = { saved ->
        fun named(name: Any?) = Destination.entries.firstOrNull { it.name == name }
        NavState(named(saved.getOrNull(0)) ?: Destination.Today, named(saved.getOrNull(1)), saved.getOrNull(2) as? Int ?: 0)
    },
)

// Kept as a name and a day number, and read back as leniently: what can't be read gives today's session.
private val GymSaver = Saver<GymChoice, Any>(
    save = { arrayListOf<Any>(it.kind.name, it.day.toEpochDay()) },
    restore = { saved ->
        val kept = saved as? List<*>
        val kind = GymKinds.firstOrNull { it.name == kept?.getOrNull(0) }
        val day = (kept?.getOrNull(1) as? Long)?.let(LocalDate::ofEpochDay)
        if (kind == null || day == null) GymChoice.due(LocalDate.now()) else GymChoice(kind, day)
    },
)

private fun linkTarget(uri: Uri?): LinkTarget? = uri?.pathSegments?.let(::linkTarget)
