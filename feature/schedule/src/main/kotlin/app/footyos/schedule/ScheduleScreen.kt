package app.footyos.schedule

import android.Manifest
import android.content.ActivityNotFoundException
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.footyos.data.SettingsRepository
import app.footyos.domain.PerformancePlan
import app.footyos.domain.PlanDay
import app.footyos.domain.WeekPlan
import app.footyos.domain.WeekRows
import app.footyos.reminders.ReminderScheduler
import app.footyos.ui.components.Load
import app.footyos.ui.components.Messages
import app.footyos.ui.components.loadState
import app.footyos.ui.theme.Loaded
import app.footyos.ui.theme.LocalFootyColors
import app.footyos.ui.theme.MainButton
import app.footyos.ui.theme.Space
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.format.TextStyle
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The week at a glance: each day's session, when it is and what to eat, with a switch for that
 * day's reminder. The main button puts Thursday's session in the phone's calendar.
 */
@Composable
fun ScheduleScreen(reminders: ReminderScheduler, settings: SettingsRepository, messages: Messages) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val week by remember(reminders, settings) {
        combine(reminders.days, settings.settings) { days, saved -> Week(days, saved.calorieOffset) }.loadState(scope)
    }.collectAsStateWithLifecycle()

    fun notificationsAllowed() = NotificationManagerCompat.from(context).areNotificationsEnabled()
    var allowed by remember { mutableStateOf(notificationsAllowed()) }
    var today by remember { mutableStateOf(LocalDate.now().dayOfWeek) }
    // Both can change while the screen is out of sight: the permission in the phone's settings, the day at midnight.
    LifecycleResumeEffect(Unit) {
        allowed = notificationsAllowed()
        today = LocalDate.now().dayOfWeek
        onPauseOrDispose { }
    }

    fun store(day: DayOfWeek, on: Boolean) {
        scope.launch {
            try {
                // Leaving the screen mid-way must not keep a stored day from getting its alarm.
                withContext(NonCancellable) { reminders.setOn(day, on) }
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                messages.show("The reminder couldn't be changed. Please try again.")
            }
        }
    }

    // The day whose switch is waiting for Android's question. Saved, so the answer still finds it after a rotation.
    var asking by rememberSaveable { mutableStateOf<String?>(null) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val day = DayOfWeek.entries.firstOrNull { it.name == asking }
        asking = null
        allowed = notificationsAllowed()
        // Nothing was stored before asking, so after a no the switch is at off with nothing to undo.
        if (!granted) messages.show(HOW_TO_ALLOW) else if (day != null) store(day, true)
    }

    fun remind(day: DayOfWeek, on: Boolean) {
        allowed = notificationsAllowed()
        when {
            !on || allowed -> store(day, on)
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> {
                asking = day.name
                permission.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            // Before Android 13 there is nothing to ask: notifications were switched off by hand.
            else -> messages.show(HOW_TO_ALLOW)
        }
    }

    WeekPage(
        week = week,
        today = today,
        allowed = allowed,
        onRemind = ::remind,
        onCalendar = {
            val draft = CalendarEventDraft(
                title = "FootyOS • ${thursday.title}",
                start = nextOccurrence(thursday.day, thursdayStart),
                durationMinutes = 90,
                deepLink = thursdayLink,
            )
            try {
                context.startActivity(CalendarEvents.insertIntent(context, draft))
            } catch (_: ActivityNotFoundException) {
                messages.show("This phone has no calendar app to add the session to.")
            }
        },
    )
}

/** What the rows need from storage: the days whose reminder is stored, and the change to every day's calories. */
private data class Week(val reminderDays: Set<DayOfWeek>, val calorieOffset: Int)

@Composable
private fun WeekPage(
    week: Load<Week>,
    today: DayOfWeek,
    allowed: Boolean,
    onRemind: (DayOfWeek, Boolean) -> Unit,
    onCalendar: () -> Unit,
) {
    val colors = LocalFootyColors.current
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = Space.x16)) {
            Text(
                "Your week",
                Modifier.padding(top = Space.x8).semantics { heading() },
                style = MaterialTheme.typography.headlineLarge,
                color = colors.ink,
            )
            Spacer(Modifier.height(Space.x16))
            Text(REMINDER_TIMES, style = MaterialTheme.typography.bodyLarge, color = colors.ink)
            Spacer(Modifier.height(Space.x24))
            Loaded(week) { stored ->
                Column {
                    // Heads the column of switches, so no row has to repeat it.
                    Text(
                        "Remind me",
                        Modifier.align(Alignment.End),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.mute,
                    )
                    WeekPlan.days.forEachIndexed { index, plan ->
                        if (index > 0) HorizontalDivider(thickness = 1.dp, color = colors.line)
                        DayRow(
                            plan = plan,
                            calories = PerformancePlan.calories(plan.day, stored.calorieOffset),
                            isToday = plan.day == today,
                            remind = WeekRows.switchOn(stored = plan.day in stored.reminderDays, allowed = allowed),
                            onRemind = { onRemind(plan.day, it) },
                        )
                    }
                }
            }
        }
        // Below the list and outside its scrolling, where a thumb reaches it at any scroll position.
        MainButton("Add to calendar", onCalendar, Modifier.padding(Space.x16))
    }
}

/** One day: its name, the session with its time and calories, and the reminder switch. Today's name is on ink. */
@Composable
private fun DayRow(plan: PlanDay, calories: Int, isToday: Boolean, remind: Boolean, onRemind: (Boolean) -> Unit) {
    val colors = LocalFootyColors.current
    // English like the rest of the app's words, whatever language the phone is set to.
    val name = plan.day.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
    Row(
        Modifier.fillMaxWidth().defaultMinSize(minHeight = Space.x48).padding(vertical = Space.x8),
        horizontalArrangement = Arrangement.spacedBy(Space.x16),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .defaultMinSize(minWidth = Space.x48, minHeight = Space.x48)
                .clip(MaterialTheme.shapes.medium)
                .background(if (isToday) colors.ink else colors.quiet)
                .padding(horizontal = Space.x4),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                plan.day.getDisplayName(TextStyle.SHORT, Locale.ENGLISH),
                // A screen reader says the whole name, and which day is today, which the eye gets from the fill.
                Modifier.semantics { contentDescription = if (isToday) "$name, today" else name },
                style = MaterialTheme.typography.labelLarge,
                color = if (isToday) colors.ground else colors.ink,
                maxLines = 1,
            )
        }
        Column(Modifier.weight(1f)) {
            Text(plan.title, style = MaterialTheme.typography.titleMedium, color = colors.ink)
            Text(WeekRows.detail(plan, calories), style = MaterialTheme.typography.bodyMedium, color = colors.mute)
        }
        // The square around the switch is what takes the tap and what a screen reader meets: it
        // carries the name, the state as drawn, and a full touch target. The switch inside only draws.
        // Material's own colors: the theme gives its switches ink and mute, never orange.
        val touches = remember { MutableInteractionSource() }
        Box(
            Modifier
                .defaultMinSize(minWidth = Space.x48, minHeight = Space.x48)
                .toggleable(remind, interactionSource = touches, indication = null, role = Role.Switch, onValueChange = onRemind)
                .semantics {
                    contentDescription = "Remind me, $name"
                    stateDescription = if (remind) "On" else "Off"
                },
            contentAlignment = Alignment.Center,
        ) {
            Switch(remind, onCheckedChange = null, interactionSource = touches)
        }
    }
}

private const val REMINDER_TIMES = "Reminders come 30 minutes before a session with a set time, and at 9 am on the other days."

private const val HOW_TO_ALLOW = "Reminders need notifications. Allow them in the phone's Settings, under Apps, FootyOS, Notifications."

private val thursday: PlanDay = WeekPlan.on(DayOfWeek.THURSDAY)
private val thursdayStart: LocalTime = checkNotNull(thursday.start) { "Thursday's session needs a start time" }
private val thursdayLink = "footyos://open/${thursday.link}"

private fun nextOccurrence(day: DayOfWeek, at: LocalTime): ZonedDateTime {
    var date = ZonedDateTime.now().with(at)
    while (date.dayOfWeek != day || !date.isAfter(ZonedDateTime.now())) date = date.plusDays(1)
    return date
}
