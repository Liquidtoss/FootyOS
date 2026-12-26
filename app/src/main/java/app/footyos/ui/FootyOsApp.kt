package app.footyos.ui

import android.net.Uri
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.footyos.FootyOsApplication
import app.footyos.football.FootballScreen
import app.footyos.nutrition.NutritionScreen
import app.footyos.training.TrainingScreen

internal enum class Destination(val label: String) {
    Today("Today"), Nutrition("Nutrition"), Training("Training"), Soccer("Soccer"), Progress("Progress"), Schedule("Schedule")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FootyOsApp(initialUri: Uri?) {
    val context = LocalContext.current
    val container = (context.applicationContext as FootyOsApplication).container
    val viewModel: AppViewModel = viewModel(factory = AppViewModel.Factory(container.repository, container.matchRepository, container.trainingRepository, container.settingsRepository))
    val state by viewModel.state.collectAsStateWithLifecycle()
    var destination by rememberSaveable { mutableStateOf(destinationFromUri(initialUri) ?: Destination.Today) }

    LaunchedEffect(initialUri) { destinationFromUri(initialUri)?.let { destination = it } }

    val screenState = rememberSaveableStateHolder()
    Scaffold(
        topBar = { TopAppBar(
            title = { Text("FOOTYOS", style = MaterialTheme.typography.titleMedium, letterSpacing = 3.sp) },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            actions = { IconButton(onClick = { destination = Destination.Schedule }) { Icon(Icons.Default.CalendarMonth, "Schedule", tint = MaterialTheme.colorScheme.primary) } },
        ) },
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.background, tonalElevation = 0.dp) {
                Destination.entries.filter { it != Destination.Schedule }.forEach { item ->
                    NavigationBarItem(
                        selected = destination == item,
                        onClick = { destination = item },
                        icon = { Icon(iconFor(item), item.label) },
                        label = { Text(item.label, maxLines = 1, fontSize = 10.sp) },
                        colors = NavigationBarItemDefaults.colors(indicatorColor = MaterialTheme.colorScheme.primaryContainer, selectedIconColor = MaterialTheme.colorScheme.primary, selectedTextColor = MaterialTheme.colorScheme.primary),
                    )
                }
            }
        },
    ) { padding ->
        Crossfade(destination, modifier = Modifier.fillMaxSize().padding(padding), animationSpec = tween(180), label = "screen") { page ->
          screenState.SaveableStateProvider(page.name) {
            when (page) {
                Destination.Today -> TodayScreen(state, viewModel) { destination = it }
                Destination.Nutrition -> NutritionScreen(container.nutrition)
                Destination.Training -> TrainingScreen(container.trainingRepository)
                Destination.Soccer -> FootballScreen(container.matchRepository)
                Destination.Progress -> ProgressScreen(state, viewModel)
                Destination.Schedule -> ScheduleScreen(container)
            }
          }
        }
    }
}

private fun destinationFromUri(uri: Uri?): Destination? = when (uri?.pathSegments?.firstOrNull()?.lowercase()) {
    "today" -> Destination.Today
    "nutrition" -> Destination.Nutrition
    "training" -> Destination.Training
    "soccer" -> Destination.Soccer
    "progress" -> Destination.Progress
    "schedule" -> Destination.Schedule
    else -> null
}

private fun iconFor(destination: Destination) = when (destination) {
    Destination.Today -> Icons.Default.Home
    Destination.Nutrition -> Icons.Default.Restaurant
    Destination.Training -> Icons.Default.DirectionsRun
    Destination.Soccer -> Icons.Default.SportsSoccer
    Destination.Progress -> Icons.Default.Insights
    Destination.Schedule -> Icons.Default.CalendarMonth
}
