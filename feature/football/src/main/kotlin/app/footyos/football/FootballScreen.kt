package app.footyos.football

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.footyos.domain.SessionKind
import app.footyos.domain.WeekPlan
import app.footyos.ui.components.Demo
import app.footyos.ui.components.DemoPlayer
import app.footyos.ui.components.FigureCredit
import app.footyos.ui.theme.ControlRules
import app.footyos.ui.theme.LocalFootyColors
import app.footyos.ui.theme.LocalMotion
import app.footyos.ui.theme.MainButton
import app.footyos.ui.theme.Motion
import app.footyos.ui.theme.Pitch
import app.footyos.ui.theme.PitchRun
import app.footyos.ui.theme.QuietButton
import app.footyos.ui.theme.Space
import java.time.format.TextStyle
import java.util.Locale

/**
 * The ball session: the three moves to watch, each on its own piece of pitch, then what the
 * session is made of and what to remember on the left wing. A tap on a move plays its clip,
 * which is also where the wing and the angle are chosen. [onReviewMatch] opens the review of
 * today's match.
 */
@Composable
fun FootballScreen(onReviewMatch: () -> Unit) {
    val colors = LocalFootyColors.current
    // Kept by name, so the clip that was open is open again after the phone is turned.
    var playing by rememberSaveable { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = Space.x16)) {
            Text(
                session.title,
                Modifier.padding(top = Space.x8).semantics { heading() },
                style = MaterialTheme.typography.headlineLarge,
                color = colors.ink,
            )
            Text(sessionTime, style = MaterialTheme.typography.bodyLarge, color = colors.ink)
            Spacer(Modifier.height(Space.x24))
            Row(horizontalArrangement = Arrangement.spacedBy(Space.x8)) {
                Move.entries.forEach { move -> MoveTile(move, { playing = move.name }, Modifier.weight(1f)) }
            }
            Spacer(Modifier.height(Space.x16))
            Blocks.forEachIndexed { index, block ->
                if (index > 0) HorizontalDivider(thickness = 1.dp, color = colors.line)
                BlockRow(block)
            }
            Spacer(Modifier.height(Space.x24))
            Text("On the left wing", style = MaterialTheme.typography.titleMedium, color = colors.ink)
            Spacer(Modifier.height(Space.x4))
            LeftWingNotes.forEach { note ->
                Text(note, Modifier.padding(vertical = Space.x4), style = MaterialTheme.typography.bodyLarge, color = colors.ink)
            }
            Spacer(Modifier.height(Space.x16))
        }
        // Below the list and outside its scrolling, where a thumb reaches it at any scroll position.
        MainButton("Log a match", onReviewMatch, Modifier.padding(Space.x16))
    }

    Move.entries.firstOrNull { it.name == playing }?.let { move ->
        AlertDialog(
            onDismissRequest = { playing = null },
            // As wide as the dialog, like the buttons of the other dialogs.
            confirmButton = { QuietButton("Close", { playing = null }, Modifier.fillMaxWidth()) },
            title = { Text(move.demo.name) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Space.x8)) {
                    DemoPlayer(move.demo)
                    FigureCredit()
                }
            },
            // The surface color, so the quiet fill of the button shows on it.
            containerColor = colors.surface,
            titleContentColor = colors.ink,
            textContentColor = colors.ink,
        )
    }
}

/**
 * The three moves of the session, in the order they are shown. [window] is the part of the
 * pitch a move's tile looks at: where its run turns, clear of the play mark in the tile's corner.
 */
private enum class Move(val label: String, val run: PitchRun, val demo: Demo, val window: Alignment) {
    // The left wing by the box, with the goal the shot ends in.
    CutInside("Cut inside", PitchRun.CutInside, Demo.cutInside, BiasAlignment(horizontalBias = -1f, verticalBias = -0.9f)),

    // In from the touchline and further out, around the defender the run goes past.
    BodyFeint("Body feint", PitchRun.BodyFeint, Demo.bodyFeint, BiasAlignment(horizontalBias = -0.4f, verticalBias = -0.15f)),

    // The touchline from short of the halfway line to the box.
    StopAndGo("Stop and go", PitchRun.StopAndGo, Demo.stopStart, BiasAlignment(horizontalBias = -1f, verticalBias = -0.15f)),
}

/**
 * One move: its run on the pitch with a play mark, and its name underneath. The whole tile is
 * the button. It sinks a little while a finger is on it, as the other buttons do.
 */
@Composable
private fun MoveTile(move: Move, onPlay: () -> Unit, modifier: Modifier = Modifier) {
    val colors = LocalFootyColors.current
    val shape = MaterialTheme.shapes.medium
    val touches = remember { MutableInteractionSource() }
    val pressed by touches.collectIsPressedAsState()
    val focused by touches.collectIsFocusedAsState()
    val scale = pressedScale(pressed)
    Column(
        modifier
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
            }
            // The change of size is the answer to a touch, so there is no ripple on top of it.
            .clickable(interactionSource = touches, indication = null, role = Role.Button, onClick = onPlay)
            // One name for the whole tile. The words under the picture would only repeat it.
            .clearAndSetSemantics { contentDescription = "Play ${move.label}" },
        verticalArrangement = Arrangement.spacedBy(Space.x8),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(shape)
                .then(if (focused) Modifier.border(Space.x4, colors.ink, shape) else Modifier),
        ) {
            Pitch(move.run, lit = false, Modifier.window(move.window))
            Box(
                Modifier.align(Alignment.BottomEnd).padding(Space.x8).size(Space.x32).background(colors.ink, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(Space.x24), tint = colors.ground)
            }
        }
        Text(move.label, style = MaterialTheme.typography.labelLarge, color = colors.ink)
    }
}

/**
 * Draws what follows [ZOOM] times the size of the place it is given and shows the part of it
 * that [look] points at. The tile is a window onto a larger pitch, so a run is as easy to read
 * in a tile as on a whole screen. The place it is in has to clip.
 */
private fun Modifier.window(look: Alignment): Modifier = layout { measurable, constraints ->
    val frame = IntSize(constraints.maxWidth, constraints.maxHeight)
    val whole = IntSize(frame.width * ZOOM, frame.height * ZOOM)
    val picture = measurable.measure(Constraints.fixed(whole.width, whole.height))
    layout(frame.width, frame.height) {
        // Never mirrored: the left wing is on the left in every language.
        picture.place(look.align(whole, frame, LayoutDirection.Ltr))
    }
}

private const val ZOOM = 2

/** The size a button has now: a little smaller while [pressed], and at once with the phone's animations off. */
@Composable
private fun pressedScale(pressed: Boolean): State<Float> {
    val target = if (pressed) ControlRules.PRESSED_SCALE else 1f
    return if (LocalMotion.current.reduced) rememberUpdatedState(target) else animateFloatAsState(target, tween(Motion.Press.ms), label = "pressed")
}

/** One part of the session. [minutes] is empty for a part that is counted in runs instead. */
private class Block(val name: String, val detail: String, val minutes: String? = null)

@Composable
private fun BlockRow(block: Block) {
    val colors = LocalFootyColors.current
    Row(
        // Read as one line: the part, what it is and how long it takes.
        Modifier.fillMaxWidth().padding(vertical = Space.x8).semantics(mergeDescendants = true) { },
        horizontalArrangement = Arrangement.spacedBy(Space.x16),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(block.name, style = MaterialTheme.typography.titleMedium, color = colors.ink)
            Text(block.detail, style = MaterialTheme.typography.bodyMedium, color = colors.mute)
        }
        if (block.minutes != null) {
            Text(block.minutes, style = MaterialTheme.typography.titleLarge, color = colors.ink, maxLines = 1)
        }
    }
}

private val session = WeekPlan.days.first { it.kind == SessionKind.Ball }

// English like the rest of the app's words, whatever language the phone is set to.
private val sessionTime = "${session.day.getDisplayName(TextStyle.FULL, Locale.ENGLISH)} ${session.timeText}, 75–90 min"

private val Blocks = listOf(
    Block("Warm up", "Dynamic movement and ball touches", "10 min"),
    Block("Speed", "3 × 10 m, 3 × 20 m, 2 × 30 m, full recovery"),
    Block("Left foot", "Passing and receiving", "10 min"),
    Block("Scanning", "First touch, looking before you receive", "15 min"),
    Block("1v1", "Beat your player, change of pace", "10–15 min"),
    Block("Finishing", "Shots, cutbacks and crosses", "15–20 min"),
)

private val LeftWingNotes = listOf(
    "Shown the outside: cut inside onto your right foot.",
    "Shown the inside: attack the line and use your left.",
    "Look before the ball arrives, so your first touch sets up the next action.",
)
