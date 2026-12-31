package app.footyos.football

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.footyos.data.MatchRepository
import app.footyos.ui.components.Demo
import app.footyos.ui.components.DemoPlayer
import app.footyos.ui.components.FigureCredit
import app.footyos.ui.components.PageHeading
import app.footyos.ui.components.PlanRow
import app.footyos.ui.components.ScreenColumn
import app.footyos.ui.components.SectionCard

/** The ball session. [onReviewMatch] opens the review of today's match. */
@Composable
fun FootballScreen(repository: MatchRepository, onReviewMatch: () -> Unit) {
    val viewModel = viewModel { FootballViewModel(repository) }
    val matches = viewModel.matches.collectAsStateWithLifecycle().value ?: return
    var drill by remember { mutableStateOf<Demo?>(null) }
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
            Weapon("Body feint → outside burst") { drill = Demo.bodyFeint }
            Weapon("Show outside → cut inside") { drill = Demo.cutInside }
            Weapon("Stop/start → explode") { drill = Demo.stopStart }
        }
        Button(onClick = onReviewMatch) { Text("Log a match") }
        matches.take(3).forEach { match ->
            SectionCard(match.date) { Text("${match.rating ?: "—"}/10 • ${match.goals}G ${match.assists}A • scan ${match.scanning ?: "—"}/10") }
        }
    }
    drill?.let { demo ->
        AlertDialog(
            onDismissRequest = { drill = null },
            confirmButton = { TextButton(onClick = { drill = null }) { Text("Close") } },
            title = { Text(demo.name) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    DemoPlayer(demo)
                    FigureCredit()
                }
            },
        )
    }
}

@Composable
private fun Weapon(name: String, onWatch: () -> Unit) = Row(
    Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
) {
    Text(name, Modifier.weight(1f))
    TextButton(onClick = onWatch, modifier = Modifier.semantics { contentDescription = "Watch $name" }) { Text("Watch") }
}
