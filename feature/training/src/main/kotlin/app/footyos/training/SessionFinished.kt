package app.footyos.training

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import app.footyos.domain.Amount
import app.footyos.domain.FinishSummary
import app.footyos.domain.PlanDay
import app.footyos.ui.theme.LocalFootyColors
import app.footyos.ui.theme.LocalMotion
import app.footyos.ui.theme.MainButton
import app.footyos.ui.theme.Motion
import app.footyos.ui.theme.Space
import app.footyos.ui.theme.rise
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale

/**
 * What is shown once a session's last exercise is saved: how many of its exercises got done as
 * one large number, one sentence about it, every best that was set, the sets and the time,
 * what is left to eat today and what comes next in the week. The main button and Back both
 * lead to Today.
 *
 * [calories] and [protein] are today's, eaten against target. Without them the food panel
 * only points to Food. [plannedSets] is how many sets the session asks for in all. [next] is
 * the session that follows, and [today] the day it is, so one later today is called that.
 */
@Composable
internal fun SessionFinished(
    session: PlanDay,
    summary: FinishSummary,
    plannedSets: Int,
    next: PlanDay,
    today: DayOfWeek,
    calories: Amount?,
    protein: Amount?,
    onFood: () -> Unit,
    onToday: () -> Unit,
) {
    val colors = LocalFootyColors.current
    val results = remember(summary, plannedSets) { FinishText.results(summary, plannedSets) }
    BackHandler(onBack = onToday)
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = Space.x16)) {
            Spacer(Modifier.height(Space.x48))
            Text(FinishText.session(session), style = MaterialTheme.typography.titleMedium, color = colors.mute)
            Spacer(Modifier.height(Space.x8))
            Text(
                "${summary.done} of ${summary.total}",
                // The number alone doesn't say what was counted.
                Modifier.landed().semantics {
                    heading()
                    contentDescription = FinishText.exercises(summary)
                },
                style = MaterialTheme.typography.displayLarge,
                color = colors.ink,
                maxLines = 1,
                softWrap = false,
            )
            Spacer(Modifier.height(Space.x8))
            Text(summary.headline, style = MaterialTheme.typography.titleLarge, color = colors.ink)
            Spacer(Modifier.height(Space.x24))
            results.forEachIndexed { index, (name, value) ->
                if (index > 0) HorizontalDivider(color = colors.line)
                // Read out as one: "Time, 48 min".
                Row(
                    Modifier.fillMaxWidth().rise(index).semantics(mergeDescendants = true) { }.padding(vertical = Space.x16),
                    horizontalArrangement = Arrangement.spacedBy(Space.x16),
                ) {
                    Text(name, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, color = colors.ink)
                    Text(value, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, color = colors.mute, textAlign = TextAlign.End)
                }
            }
            Spacer(Modifier.height(Space.x24))
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(colors.surface, MaterialTheme.shapes.medium)
                    .rowButton("open Food", MaterialTheme.shapes.medium, onFood)
                    .padding(Space.x16),
                verticalArrangement = Arrangement.spacedBy(Space.x4),
            ) {
                Text("Eat within the hour", style = MaterialTheme.typography.titleMedium, color = colors.ink)
                Text(FinishText.food(calories, protein), style = MaterialTheme.typography.bodyMedium, color = colors.mute)
            }
            Spacer(Modifier.height(Space.x24))
            Text(FinishText.next(next, today), style = MaterialTheme.typography.bodyLarge, color = colors.ink)
            Spacer(Modifier.height(Space.x16))
        }
        // Below the page and outside its scrolling, where a thumb reaches it.
        MainButton("Back to Today", onToday, Modifier.padding(Space.x16))
    }
}

/**
 * Lets the large number arrive: it grows from its lower left corner, goes a little past its
 * size and settles, within [Motion.Land]. With the phone's animations off it is simply there.
 */
@Composable
private fun Modifier.landed(): Modifier {
    if (LocalMotion.current.reduced) return this
    val arrived = remember { Animatable(0f) }
    LaunchedEffect(arrived) { arrived.animateTo(1f, tween(Motion.Land.ms, easing = LinearEasing)) }
    return graphicsLayer {
        val scale = FinishText.landScale(arrived.value)
        scaleX = scale
        scaleY = scale
        alpha = (arrived.value / LAND_PEAK_AT).coerceIn(0f, 1f)
        transformOrigin = TransformOrigin(0f, 1f)
    }
}

/** How far into its arrival the number is at its largest. */
private const val LAND_PEAK_AT = 0.7f
private const val LAND_FROM = 0.6f
private const val LAND_PEAK = 1.08f

/** The words of the finish screen, apart from drawing them. */
internal object FinishText {
    /** "Wednesday, strength and power". English like the rest of the app's words, whatever the phone is set to. */
    fun session(day: PlanDay): String = "${dayName(day)}, ${LogRules.inSentence(day.title)}"

    /**
     * "Next: winger session, Thursday 8 pm." A session without a set hour is named with its day
     * alone, and one that is on [today] is "today 8 pm".
     */
    fun next(day: PlanDay, today: DayOfWeek? = null): String {
        val time = if (day.start == null) "" else " ${day.timeText}"
        return "Next: ${LogRules.inSentence(day.title)}, ${if (day.day == today) "today" else dayName(day)}$time."
    }

    private fun dayName(day: PlanDay): String = day.day.getDisplayName(TextStyle.FULL, Locale.ENGLISH)

    /** What the large number counts, for a screen reader: "6 of 8 exercises done". */
    fun exercises(summary: FinishSummary): String = "${summary.done} of ${summary.total} exercises done"

    /**
     * The rows under the headline, each a name and its value: one for every best the headline
     * counts, then the sets and the time, which are always there. The page scrolls, so none is
     * left out for want of room. A best comes as "Kettlebell swing: Weight PB • +2 lb".
     */
    fun results(summary: FinishSummary, plannedSets: Int): List<Pair<String, String>> {
        val bests = summary.bests.map { best ->
            if (": " in best) best.substringBefore(": ") to LogRules.plain(best.substringAfter(": ")) else "New best" to LogRules.plain(best)
        }
        // More sets than planned are possible, by logging an exercise twice. Then the plan says nothing.
        val sets = if (summary.sets <= plannedSets) "${summary.sets} of $plannedSets" else "${summary.sets}"
        return bests + ("Sets finished" to sets) + ("Time" to "${summary.minutes} min")
    }

    /** "55 g protein and 1,040 kcal left today", or how far over either one is. */
    fun food(calories: Amount?, protein: Amount?): String = when {
        calories == null || protein == null -> "See what is left to eat today"
        calories.over == 0 && protein.over == 0 -> "${protein.text("g protein").removeSuffix(" left")} and ${calories.text("kcal")} today"
        else -> "${protein.text("g protein")}, ${calories.text("kcal")} today"
    }

    /** The size of the large number [progress] of the way through its arrival, from 0 to 1. */
    fun landScale(progress: Float): Float {
        val at = progress.coerceIn(0f, 1f)
        return if (at < LAND_PEAK_AT) {
            LAND_FROM + (LAND_PEAK - LAND_FROM) * FastOutSlowInEasing.transform(at / LAND_PEAK_AT)
        } else {
            LAND_PEAK + (1f - LAND_PEAK) * ((at - LAND_PEAK_AT) / (1f - LAND_PEAK_AT))
        }
    }
}
