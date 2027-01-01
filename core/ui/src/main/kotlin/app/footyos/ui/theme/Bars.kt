package app.footyos.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import app.footyos.domain.Amount

/**
 * How much of a day's target is eaten, as a bar in ink. Alone it is only the bar, for under a
 * number the screen draws itself. With a [label] it is the label, the bar and what is left
 * ("55 g left"), for a few amounts side by side. [thick] is for the one amount a screen leads with.
 */
@Composable
fun AmountBar(amount: Amount, unit: String, modifier: Modifier = Modifier, label: String? = null, thick: Boolean = false) {
    val left = amount.text(unit)
    if (label == null) {
        Bar(amount.share, thick, modifier.semantics { contentDescription = left })
        return
    }
    Column(modifier.clearAndSetSemantics { contentDescription = "$label, $left" }, verticalArrangement = Arrangement.spacedBy(Space.x4)) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Bar(amount.share, thick, Modifier)
        Text(left, style = MaterialTheme.typography.labelLarge, maxLines = 1)
    }
}

@Composable
private fun Bar(share: Float, thick: Boolean, modifier: Modifier) {
    val colors = LocalFootyColors.current
    val filled by moved(share.coerceIn(0f, 1f))
    Canvas(modifier.fillMaxWidth().height(if (thick) Space.x16 else Space.x8)) {
        val round = CornerRadius(size.height / 2)
        drawRoundRect(colors.track, cornerRadius = round)
        // Anything eaten shows at least as a dot, and never as a sliver thinner than the bar.
        if (filled > 0f) {
            drawRoundRect(colors.ink, size = Size(maxOf(size.height, size.width * filled), size.height), cornerRadius = round)
        }
    }
}

/**
 * The sets of an exercise as a row of short bars: [done] of [total] in ink. While [working],
 * the set being done now stands out from the ones still to come.
 */
@Composable
fun SetBar(done: Int, total: Int, modifier: Modifier = Modifier, working: Boolean = false) {
    if (total <= 0) return
    val colors = LocalFootyColors.current
    val finished = done.coerceIn(0, total)
    Row(
        modifier.fillMaxWidth().semantics(mergeDescendants = true) { contentDescription = "$finished of $total sets done" },
        horizontalArrangement = Arrangement.spacedBy(Space.x4),
    ) {
        repeat(total) { set ->
            val fill by moved(
                when {
                    set < finished -> colors.ink
                    set == finished && working -> colors.mute
                    else -> colors.track
                },
            )
            // The color is read while drawing, so a set that fills in doesn't lay the row out again.
            Box(Modifier.weight(1f).height(Space.x8).drawBehind { drawRoundRect(fill, cornerRadius = CornerRadius(size.height / 2)) })
        }
    }
}
