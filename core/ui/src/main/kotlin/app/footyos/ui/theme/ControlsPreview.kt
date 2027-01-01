package app.footyos.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.footyos.domain.Amount
import app.footyos.ui.components.Load

// Every shared control on one sheet, in both schemes. The numbers are examples.

@Preview(name = "Controls, dark", widthDp = 392, heightDp = 1280)
@Composable
private fun ControlsDark() = FootyOsTheme(dark = true) { Controls() }

@Preview(name = "Controls, light", widthDp = 392, heightDp = 1280)
@Composable
private fun ControlsLight() = FootyOsTheme(dark = false) { Controls() }

@Preview(name = "Pitch and glass, dark", widthDp = 392, heightDp = 1216)
@Composable
private fun PitchDark() = FootyOsTheme(dark = true) { Pitches() }

@Preview(name = "Pitch and glass, light", widthDp = 392, heightDp = 1216)
@Composable
private fun PitchLight() = FootyOsTheme(dark = false) { Pitches() }

@Preview(name = "Whole field, dark", widthDp = 392, heightDp = 640)
@Composable
private fun WholeFieldDark() = FootyOsTheme(dark = true) { WholeField() }

@Preview(name = "Whole field, light", widthDp = 392, heightDp = 640)
@Composable
private fun WholeFieldLight() = FootyOsTheme(dark = false) { WholeField() }

@Preview(name = "States, dark", widthDp = 392, heightDp = 880)
@Composable
private fun StatesDark() = FootyOsTheme(dark = true) { States() }

@Preview(name = "States, light", widthDp = 392, heightDp = 880)
@Composable
private fun StatesLight() = FootyOsTheme(dark = false) { States() }

@Preview(name = "Leave dialog, dark", widthDp = 392, heightDp = 400)
@Composable
private fun LeaveDark() = FootyOsTheme(dark = true) { LeaveDialog(onStay = {}, onLeave = {}) }

@Preview(name = "Leave dialog, light", widthDp = 392, heightDp = 400)
@Composable
private fun LeaveLight() = FootyOsTheme(dark = false) { LeaveDialog(onStay = {}, onLeave = {}) }

@Composable
private fun Sheet(content: @Composable () -> Unit) {
    val colors = LocalFootyColors.current
    Column(
        Modifier.fillMaxWidth().background(colors.ground).padding(Space.x16),
        verticalArrangement = Arrangement.spacedBy(Space.x24),
    ) {
        content()
    }
}

@Composable
private fun Controls() = Sheet {
    val colors = LocalFootyColors.current
    var goals by remember { mutableIntStateOf(1) }
    var minutes by remember { mutableIntStateOf(90) }
    var load by remember { mutableIntStateOf(53) }
    var overall by remember { mutableStateOf<Int?>(7) }
    var speed by remember { mutableStateOf<Int?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(Space.x8)) {
        MainButton("Open session", onClick = {})
        MainButton("Save match", onClick = {}, enabled = false)
        Row(horizontalArrangement = Arrangement.spacedBy(Space.x8), verticalAlignment = Alignment.CenterVertically) {
            QuietButton("Weigh in", onClick = {})
            QuietButton("Skip rest", onClick = {}, enabled = false)
            IconChip(Icons.Rounded.CalendarMonth, "Your week", onClick = {})
            IconChip(Icons.Rounded.Close, "End exercise", onClick = {}, plain = true)
            IconChip("Demo speed", onClick = {}) { Text("1×") }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(Space.x8)) {
        Stepper("Load", value = load, min = 0, max = 400, onValue = { load = it }, text = "$load lb")
        Stepper("Reps a set", text = "8", onStep = {}, canLess = false)
        Row(horizontalArrangement = Arrangement.spacedBy(Space.x8)) {
            Stepper("Goals", value = goals, min = 0, max = 20, onValue = { goals = it }, modifier = Modifier.weight(1f), stacked = true)
            Stepper("Assists", value = 0, min = 0, max = 20, onValue = {}, modifier = Modifier.weight(1f), stacked = true)
            Stepper("Minutes", value = minutes, min = 0, max = 120, onValue = { minutes = it }, modifier = Modifier.weight(1f), step = 5, stacked = true)
        }
    }

    Column {
        RatingSlider(overall, { overall = it }, label = "Overall")
        RatingSlider(speed, { speed = it }, label = "Speed")
        RatingSlider(1, {}, label = "First touch")
        RatingSlider(10, {})
    }

    Column(verticalArrangement = Arrangement.spacedBy(Space.x16)) {
        val calories = Amount(eaten = 1410, target = 2450)
        Column(verticalArrangement = Arrangement.spacedBy(Space.x8)) {
            Text(calories.text("kcal"), style = MaterialTheme.typography.displaySmall, color = colors.ink)
            AmountBar(calories, "kcal", thick = true)
            AmountBar(Amount(eaten = 2570, target = 2450), "kcal")
            AmountBar(Amount(eaten = 0, target = 2450), "kcal")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Space.x16)) {
            AmountBar(Amount(eaten = 115, target = 170), "g", Modifier.weight(1f), label = "Protein")
            AmountBar(Amount(eaten = 170, target = 250), "g", Modifier.weight(1f), label = "Carbs")
            AmountBar(Amount(eaten = 82, target = 70), "g", Modifier.weight(1f), label = "Fat")
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(Space.x8)) {
        SetBar(done = 1, total = 4, working = true)
        SetBar(done = 1, total = 4)
        SetBar(done = 4, total = 4)
    }
}

@Composable
private fun Pitches() = Sheet {
    // Without a host, as on Android 11 and below: the glass is solid.
    Row(horizontalArrangement = Arrangement.spacedBy(Space.x8)) {
        Glass(Modifier.weight(1f).height(Space.x48), blur = false, contentAlignment = Alignment.Center) {
            Text("Glass, solid", style = MaterialTheme.typography.labelLarge)
        }
        IconChip(Icons.Rounded.CalendarMonth, "Your week", onClick = {})
    }
    GlassHost(
        Modifier.fillMaxWidth().height(480.dp),
        behind = { Pitch(PitchRun.CutInside, lit = true, Modifier.fillMaxSize()) },
        front = {
            IconChip(Icons.Rounded.CalendarMonth, "Your week", onClick = {}, modifier = Modifier.align(Alignment.TopEnd).padding(Space.x24))
            Glass(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(80.dp), contentAlignment = Alignment.Center) {
                Text("Glass over the pitch", style = MaterialTheme.typography.labelLarge)
            }
        },
    )
    Row(horizontalArrangement = Arrangement.spacedBy(Space.x8)) {
        Pitch(PitchRun.BodyFeint, lit = false, Modifier.weight(1f).height(320.dp))
        Pitch(PitchRun.StopAndGo, lit = false, Modifier.weight(1f).height(320.dp))
    }
    Pitch(run = null, lit = false, Modifier.fillMaxWidth().height(160.dp))
}

@Composable
private fun WholeField() = BoxWithConstraints(Modifier.fillMaxSize()) {
    val whole = with(LocalDensity.current) {
        FieldViews.whole(maxWidth.toPx(), edge = Space.x8.toPx(), room = Space.x16.toPx()..(maxHeight - Space.x16).toPx(), least = 0f)
    }
    Pitch(run = null, lit = true, Modifier.fillMaxSize(), view = { whole })
}

@Composable
private fun States() = Sheet {
    EmptyState("No meals yet today", "Add what you eat and the day's numbers fill in.", action = "Add a meal")
    EmptyState("No tests yet", "Your first sprint or jump test shows here.")
    Loaded(Load.Waiting) { _: Int -> }
    Loaded(Load.Failed, onRetry = {}) { _: Int -> }
    Loaded(Load.Failed) { _: Int -> }
    Loaded(Load.Ready(88.6)) { weight -> Text("$weight kg", style = MaterialTheme.typography.headlineMedium) }
    Box(Modifier.rise(index = 1)) {
        Text("A row that rises into place", style = MaterialTheme.typography.bodyLarge)
    }
}
