package app.footyos.football

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import app.footyos.data.MatchRepository
import app.footyos.data.toDraft
import app.footyos.data.toMatch
import app.footyos.domain.MatchDraft
import app.footyos.domain.MatchSkill
import app.footyos.ui.components.Load
import app.footyos.ui.components.Messages
import app.footyos.ui.theme.Loaded
import app.footyos.ui.theme.LocalFootyColors
import app.footyos.ui.theme.MainButton
import app.footyos.ui.theme.RatingSlider
import app.footyos.ui.theme.Space
import app.footyos.ui.theme.Stepper
import app.footyos.ui.theme.TypedEntry
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The review of one match: what was scored and played, a rating for the match and for six
 * parts of the player's game, and one thing to do better. Without a [matchId] it is today's
 * match, and a review already stored for today opens again instead of starting a second one.
 *
 * [onChanged] hears whether there is something here that leaving would lose, so whoever owns
 * Back can ask first. [onSaved] is called once the match is stored.
 */
@Composable
fun MatchScreen(
    repository: MatchRepository,
    messages: Messages,
    onChanged: (Boolean) -> Unit,
    onSaved: () -> Unit,
    matchId: Long? = null,
) {
    val scope = rememberCoroutineScope()
    val today = remember { LocalDate.now().toString() }
    // Saved, so a half-filled review comes back after a rotation or after Android closed the app.
    var form by rememberSaveable(stateSaver = FormSaver) { mutableStateOf<MatchForm?>(null) }
    var readFailed by remember { mutableStateOf(false) }
    var reads by remember { mutableIntStateOf(0) }
    var saving by remember { mutableStateOf(false) }

    LaunchedEffect(reads) {
        if (form != null) return@LaunchedEffect
        readFailed = false
        try {
            val stored = if (matchId != null) repository.match(matchId) else repository.matchOn(today)
            form = if (stored != null) MatchForm(stored.id, stored.date, stored.toDraft()) else MatchForm(NEW, today, MatchDraft())
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: Exception) {
            readFailed = true
        }
    }

    val changed = form?.draft?.changed == true
    val report by rememberUpdatedState(onChanged)
    LaunchedEffect(changed) { report(changed) }

    fun save(filled: MatchForm) {
        if (saving) return
        saving = true
        scope.launch {
            try {
                // Once it has started, the write finishes even if the screen is left meanwhile.
                val id = withContext(NonCancellable) { repository.saveMatch(filled.draft.toMatch(filled.date, filled.id)) }
                // The form now stands for the stored row, so saving it again writes over that row.
                form = MatchForm(id, filled.date, filled.draft.copy(changed = false))
                messages.show("Match saved")
                ensureActive()
                onSaved()
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                messages.show("The match wasn't saved. Please try again.")
            } finally {
                saving = false
            }
        }
    }

    val state: Load<MatchForm> = form?.let { Load.Ready(it) } ?: if (readFailed) Load.Failed else Load.Waiting
    // Today's date is known before anything is read. The date of another match comes with it.
    val date = form?.date ?: today.takeIf { matchId == null }
    MatchPage(
        state = state,
        date = date?.let(::dayText).orEmpty(),
        saving = saving,
        // Applied to the form as it is at that moment, so two quick presses both count.
        // While a save runs the form holds still, so what is stored is what stays on screen.
        onEdit = { edit -> if (!saving) form = form?.let { it.copy(draft = edit(it.draft)) } },
        onRetry = { reads++ },
        onSave = { form?.let(::save) },
    )
}

/** The match being reviewed: its row, or [NEW] before it has one, its date as stored, and the review. */
private data class MatchForm(val id: Long, val date: String, val draft: MatchDraft)

private const val NEW = 0L

@Composable
private fun MatchPage(
    state: Load<MatchForm>,
    date: String,
    saving: Boolean,
    onEdit: ((MatchDraft) -> MatchDraft) -> Unit,
    onRetry: () -> Unit,
    onSave: () -> Unit,
) {
    val colors = LocalFootyColors.current
    // The keyboard pushes the button up with it, so the note is never typed behind either of them.
    Column(Modifier.fillMaxSize().imePadding()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = Space.x16)) {
            // Keeps its line while the date is still being read, so the heading doesn't move.
            Text(date, Modifier.padding(top = Space.x8), style = MaterialTheme.typography.titleMedium, color = colors.ink, maxLines = 1)
            Text(
                "How did it go?",
                Modifier.padding(top = Space.x8).semantics { heading() },
                style = MaterialTheme.typography.headlineLarge,
                color = colors.ink,
            )
            Spacer(Modifier.height(Space.x16))
            Loaded(state, onRetry = onRetry) { form -> Review(form.draft, onEdit) }
        }
        // Below the form and outside its scrolling, where a thumb reaches it at any scroll position.
        MainButton("Save match", onSave, Modifier.padding(Space.x16), enabled = state is Load.Ready && !saving)
    }
}

@Composable
private fun Review(draft: MatchDraft, onEdit: ((MatchDraft) -> MatchDraft) -> Unit) {
    val colors = LocalFootyColors.current
    Column {
        Row(Modifier.fillMaxWidth()) {
            Stepper(
                label = "Goals",
                text = draft.goals.toString(),
                onStep = { step -> onEdit { it.goals(step) } },
                modifier = Modifier.weight(1f),
                stacked = true,
                canLess = draft.goals > 0,
                canMore = draft.goals < MatchDraft.MAX_COUNT,
                typed = TypedEntry(draft.goals.toDouble(), 0.0, MatchDraft.MAX_COUNT.toDouble()) { typed -> onEdit { it.goalsTyped(typed.roundToInt()) } },
            )
            Stepper(
                label = "Assists",
                text = draft.assists.toString(),
                onStep = { step -> onEdit { it.assists(step) } },
                modifier = Modifier.weight(1f),
                stacked = true,
                canLess = draft.assists > 0,
                canMore = draft.assists < MatchDraft.MAX_COUNT,
                typed = TypedEntry(draft.assists.toDouble(), 0.0, MatchDraft.MAX_COUNT.toDouble()) { typed -> onEdit { it.assistsTyped(typed.roundToInt()) } },
            )
            Stepper(
                label = "Minutes",
                text = draft.minutes.toString(),
                onStep = { step -> onEdit { it.minutes(step) } },
                modifier = Modifier.weight(1f),
                stacked = true,
                canLess = draft.minutes > 0,
                canMore = draft.minutes < MatchDraft.MAX_MINUTES,
                // Typed, the minutes can be any minute, not only every fifth.
                typed = TypedEntry(draft.minutes.toDouble(), 0.0, MatchDraft.MAX_MINUTES.toDouble(), unit = "min") { typed -> onEdit { it.minutesTyped(typed.roundToInt()) } },
            )
        }
        Spacer(Modifier.height(Space.x24))
        Rating(MatchSkill.Overall, draft, onEdit)
        // The match as a whole stands apart from the parts of the player's game.
        HorizontalDivider(thickness = 1.dp, color = colors.line)
        MatchSkill.entries.filter { it != MatchSkill.Overall }.forEach { skill -> Rating(skill, draft, onEdit) }
        Text(
            NOTE_LABEL,
            Modifier.padding(top = Space.x8, bottom = Space.x4),
            style = MaterialTheme.typography.titleMedium,
            color = colors.ink,
        )
        NoteField(draft.note) { text -> onEdit { it.note(text) } }
        Spacer(Modifier.height(Space.x16))
    }
}

/** One skill's slider. It stays empty, with a dash for its number, until the player rates the skill. */
@Composable
private fun Rating(skill: MatchSkill, draft: MatchDraft, onEdit: ((MatchDraft) -> MatchDraft) -> Unit) {
    RatingSlider(
        value = draft.rating(skill),
        onValue = { value -> onEdit { it.rate(skill, value) } },
        modifier = Modifier.fillMaxWidth(),
        label = skill.label,
    )
}

private val MatchSkill.label: String
    get() = when (this) {
        MatchSkill.Overall -> "Overall"
        MatchSkill.Energy -> "Energy"
        MatchSkill.Speed -> "Speed"
        MatchSkill.FirstTouch -> "First touch"
        MatchSkill.Scanning -> "Scanning"
        MatchSkill.LeftFoot -> "Left foot"
        MatchSkill.Dribbling -> "Dribbling"
    }

/** A few lines of free text. It may stay empty, and the example in it goes away with the first letter. */
@Composable
private fun NoteField(text: String, onText: (String) -> Unit) {
    val colors = LocalFootyColors.current
    val shape = MaterialTheme.shapes.medium
    val style = MaterialTheme.typography.bodyLarge
    val focus = LocalFocusManager.current
    val touches = remember { MutableInteractionSource() }
    val focused by touches.collectIsFocusedAsState()
    BasicTextField(
        value = text,
        onValueChange = onText,
        // The words above it are for the eye. A screen reader gets them with the field itself.
        modifier = Modifier.fillMaxWidth().semantics { contentDescription = NOTE_LABEL },
        textStyle = style.copy(color = colors.ink),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
        maxLines = 3,
        interactionSource = touches,
        cursorBrush = SolidColor(colors.ink),
        decorationBox = { field ->
            Box(
                Modifier
                    .defaultMinSize(minHeight = Space.x48)
                    .clip(shape)
                    .background(colors.surface)
                    .border(1.dp, if (focused) colors.ink else colors.mute, shape)
                    .padding(horizontal = Space.x16, vertical = Space.x8),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (text.isEmpty()) Text(NOTE_EXAMPLE, style = style, color = colors.mute, maxLines = 1)
                field()
            }
        },
    )
}

private const val NOTE_LABEL = "One thing to improve"
private const val NOTE_EXAMPLE = "Look over my shoulder sooner"

// English like the rest of the app's words, whatever language the phone is set to.
private val DayThisYear = DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.ENGLISH)
private val DayOtherYear = DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", Locale.ENGLISH)

/** "Thursday 31 December" for a date stored as 2026-12-31, with its year when that isn't this one. */
private fun dayText(stored: String): String = try {
    val date = LocalDate.parse(stored)
    (if (date.year == LocalDate.now().year) DayThisYear else DayOtherYear).format(date)
} catch (_: DateTimeParseException) {
    // A date in a form this version doesn't know is still better shown than hidden.
    stored
}

// Stored as plain values and read back leniently: anything missing or of another kind
// falls back to an empty review's value instead of stopping the screen from opening.
private val FormSaver = listSaver<MatchForm?, Any?>(
    save = { form ->
        if (form == null) {
            emptyList()
        } else {
            val draft = form.draft
            listOf(form.id, form.date, draft.goals, draft.assists, draft.minutes, draft.note, draft.changed) +
                MatchSkill.entries.map(draft::rating)
        }
    },
    restore = { saved ->
        val empty = MatchDraft()
        val date = saved.getOrNull(1) as? String
        if (date == null) {
            null
        } else {
            val ratings = MatchSkill.entries.mapIndexedNotNull { index, skill ->
                (saved.getOrNull(RATINGS_FROM + index) as? Int)?.let { skill to it }
            }
            MatchForm(
                id = saved.getOrNull(0) as? Long ?: NEW,
                date = date,
                draft = MatchDraft(
                    goals = saved.getOrNull(2) as? Int ?: empty.goals,
                    assists = saved.getOrNull(3) as? Int ?: empty.assists,
                    minutes = saved.getOrNull(4) as? Int ?: empty.minutes,
                    ratings = ratings.toMap(),
                    note = saved.getOrNull(5) as? String ?: empty.note,
                    changed = saved.getOrNull(6) as? Boolean ?: true,
                ),
            )
        }
    },
)

// Where the seven ratings start in the saved list, after the seven values in front of them.
private const val RATINGS_FROM = 7
