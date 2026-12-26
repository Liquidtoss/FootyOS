package app.footyos.football

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.footyos.data.MatchRepository
import app.footyos.data.local.MatchEntity
import app.footyos.ui.components.Demo
import app.footyos.ui.components.DemoViewer
import app.footyos.ui.components.IntegerField
import app.footyos.ui.components.Messages
import app.footyos.ui.components.PageHeading
import app.footyos.ui.components.PlanRow
import app.footyos.ui.components.ScreenColumn
import app.footyos.ui.components.SectionCard
import java.time.LocalDate

@Composable
fun FootballScreen(repository: MatchRepository, messages: Messages) {
    val viewModel = viewModel { FootballViewModel(repository) }
    val matches = viewModel.matches.collectAsStateWithLifecycle().value ?: return
    var matchDialog by remember { mutableStateOf(false) }
    var showDrill by remember { mutableStateOf(false) }
    ScreenColumn {
        PageHeading("Own your wing", "SOCCER")
        SectionCard("Thursday winger laboratory • 75–90 min") {
            PlanRow("01", "Warm up", "10 min · Dynamic movement + ball touches")
            PlanRow("02", "Find your speed", "3×10 m + 3×20 m + 2×30 m · Full recovery")
            PlanRow("03", "Build your left foot", "10 min · Passing + receiving")
            PlanRow("04", "See the next move", "15 min · First touch + scanning")
            PlanRow("05", "Beat your player", "10–15 min · 1v1 + change of pace")
            PlanRow("06", "Make it count", "15–20 min · Finishing + cutbacks + crosses")
        }
        SectionCard("Left-wing identity") {
            Text("Shown outside → cut inside onto the right.")
            Text("Shown inside → attack the line and use the left.")
            Text("Scan before receipt; first touch should set up the next action.")
        }
        SectionCard("Three dribbling weapons") {
            Text("Body feint → outside burst")
            Text("Show outside → cut inside")
            TextButton(onClick = { showDrill = true }) { Text("Watch in 3D") }
            Text("Stop/start → explode")
        }
        Button(onClick = { matchDialog = true }) { Text("Log a match") }
        matches.take(3).forEach { match ->
            SectionCard(match.date) { Text("${match.rating ?: "—"}/10 • ${match.goals}G ${match.assists}A • scan ${match.scanning ?: "—"}/10") }
        }
    }
    if (showDrill) {
        AlertDialog(
            onDismissRequest = { showDrill = false },
            confirmButton = { TextButton(onClick = { showDrill = false }) { Text("Close") } },
            title = { Text("Show outside, cut inside") },
            text = { Column(Modifier.verticalScroll(rememberScrollState())) { DemoViewer(Demo.cutInside) } },
        )
    }
    if (matchDialog) MatchDialog(onSave = { match -> messages.confirm("Match saved") { viewModel.saveMatch(match) } }) { matchDialog = false }
}

@Composable
private fun MatchDialog(onSave: (MatchEntity) -> Unit, onDismiss: () -> Unit) {
    var minutes by remember { mutableStateOf("90") }
    var rating by remember { mutableStateOf("") }
    var energy by remember { mutableStateOf("") }
    var speed by remember { mutableStateOf("") }
    var touch by remember { mutableStateOf("") }
    var scanning by remember { mutableStateOf("") }
    var weakFoot by remember { mutableStateOf("") }
    var dribbling by remember { mutableStateOf("") }
    var goals by remember { mutableStateOf("0") }
    var assists by remember { mutableStateOf("0") }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Post-match review") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                IntegerField("Minutes", minutes) { minutes = it }
                IntegerField("Overall /10", rating) { rating = it }
                IntegerField("Energy /10", energy) { energy = it }
                IntegerField("Speed /10", speed) { speed = it }
                IntegerField("First touch /10", touch) { touch = it }
                IntegerField("Scanning /10", scanning) { scanning = it }
                IntegerField("Weak foot /10", weakFoot) { weakFoot = it }
                IntegerField("Dribbling /10", dribbling) { dribbling = it }
                IntegerField("Goals", goals) { goals = it }
                IntegerField("Assists", assists) { assists = it }
                TextField(notes, { notes = it }, label = { Text("Notes / one improvement") }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(
                    MatchEntity(
                        date = LocalDate.now().toString(),
                        minutes = minutes.toIntOrNull() ?: 0,
                        rating = rating.toIntOrNull(),
                        energy = energy.toIntOrNull(),
                        speed = speed.toIntOrNull(),
                        firstTouch = touch.toIntOrNull(),
                        scanning = scanning.toIntOrNull(),
                        weakFoot = weakFoot.toIntOrNull(),
                        dribbling = dribbling.toIntOrNull(),
                        goals = goals.toIntOrNull() ?: 0,
                        assists = assists.toIntOrNull() ?: 0,
                        notes = notes,
                    ),
                )
                onDismiss()
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
