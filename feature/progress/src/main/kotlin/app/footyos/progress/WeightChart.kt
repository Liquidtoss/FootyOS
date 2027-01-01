package app.footyos.progress

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import app.footyos.domain.WeighIn
import app.footyos.ui.theme.LocalFootyColors
import app.footyos.ui.theme.Space
import java.time.LocalDate
import java.time.temporal.ChronoUnit.DAYS

/**
 * The weigh-ins as a line over their real dates, oldest first, with the newest one marked by a
 * larger point and written out beside it. The first weight, the two end dates and a few whole
 * kilograms at the side give the line its scale. [weighIns] holds at least one, and [today]
 * decides whether the dates need their year.
 *
 * Nothing here moves, so it looks the same with the phone's animations off.
 */
@Composable
internal fun WeightChart(weighIns: List<WeighIn>, today: LocalDate, modifier: Modifier = Modifier) {
    if (weighIns.isEmpty()) return
    val colors = LocalFootyColors.current
    val measurer = rememberTextMeasurer()
    // 14 sp for the scale and 16 sp for the newest weight: nothing on the chart is smaller.
    val scaleStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.mute)
    val firstStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.ink)
    val latestStyle = MaterialTheme.typography.titleMedium.copy(color = colors.ink)
    val summary = remember(weighIns, today) { ProgressText.chartSummary(weighIns, today) }

    Canvas(modifier.fillMaxWidth().height(240.dp).semantics { contentDescription = summary }) {
        val first = weighIns.first()
        val last = weighIns.last()
        val lightest = weighIns.minOf { it.kilograms }
        val heaviest = weighIns.maxOf { it.kilograms }
        // At least a kilogram of air on both sides, so a flat line still has whole kilograms around it.
        val air = maxOf(1.0, (heaviest - lightest) * AIR_SHARE)
        val lowKg = lightest - air
        val highKg = heaviest + air

        val lines = ProgressText.gridLines(lowKg, highKg).map { it to measurer.measure(it.toString(), scaleStyle) }
        val latestText = measurer.measure("${ProgressText.oneDecimal(last.kilograms)} kg", latestStyle)
        val firstText = measurer.measure(ProgressText.oneDecimal(first.kilograms), firstStyle)
        val firstDay = measurer.measure(ProgressText.chartDay(first.date, today), scaleStyle)
        val lastDay = measurer.measure(ProgressText.chartDay(last.date, today), scaleStyle)

        val gap = Space.x8.toPx()
        val point = Space.x4.toPx()
        val mark = Space.x8.toPx()
        // The plot keeps clear of the kilograms at its left and the dates under it, and leaves
        // room for a weight written above its highest point or below its lowest.
        val left = (lines.maxOfOrNull { it.second.size.width } ?: 0) + gap
        val right = size.width - mark
        val top = latestText.size.height + gap
        val bottom = size.height - lastDay.size.height - gap - latestText.size.height - mark
        if (right <= left || bottom <= top) return@Canvas

        val days = DAYS.between(first.date, last.date).coerceAtLeast(1)
        // A single weigh-in stands at the right, where the newest one always is.
        fun x(weighIn: WeighIn): Float =
            if (weighIns.size == 1) right else left + (right - left) * DAYS.between(first.date, weighIn.date) / days
        fun y(kilograms: Double): Float = bottom - ((kilograms - lowKg) / (highKg - lowKg)).toFloat() * (bottom - top)

        lines.forEach { (kilograms, text) ->
            val at = y(kilograms.toDouble())
            drawLine(colors.line, Offset(left, at), Offset(size.width, at), strokeWidth = 1.dp.toPx())
            drawText(text, topLeft = Offset(0f, at - text.size.height / 2f))
        }

        val line = Path()
        weighIns.forEachIndexed { index, weighIn ->
            if (index == 0) line.moveTo(x(weighIn), y(weighIn.kilograms)) else line.lineTo(x(weighIn), y(weighIn.kilograms))
        }
        drawPath(line, colors.ink, style = Stroke(width = Space.x4.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        // Past a few weeks of daily weigh-ins the points would run into each other, and the line alone reads better.
        if (weighIns.size <= MOST_POINTS) {
            weighIns.dropLast(1).forEach { drawCircle(colors.ink, point, Offset(x(it), y(it.kilograms))) }
        }

        // The newest weigh-in: a larger point, set off from the line by a ring of the page's color.
        val newest = Offset(x(last), y(last.kilograms))
        drawCircle(colors.ground, mark + point, newest)
        drawCircle(colors.ink, mark, newest)
        // Its weight stands to its left, on the side the line doesn't come from.
        val rising = weighIns.size > 1 && last.kilograms > weighIns[weighIns.lastIndex - 1].kilograms
        val latestLeft = (newest.x - mark - gap - latestText.size.width).coerceAtLeast(left)
        drawText(latestText, topLeft = Offset(latestLeft, if (rising) newest.y - mark - latestText.size.height else newest.y + mark))

        if (weighIns.size > 1) {
            // The first weight stands right of its point, again on the side the line leaves free.
            val start = Offset(x(first), y(first.kilograms))
            val firstLeft = start.x + point + gap
            if (firstLeft + firstText.size.width + gap <= latestLeft) {
                val climbs = weighIns[1].kilograms > first.kilograms
                drawText(firstText, topLeft = Offset(firstLeft, if (climbs) start.y + point else start.y - point - firstText.size.height))
            }
        }

        val datesTop = size.height - lastDay.size.height
        val lastDayLeft = size.width - lastDay.size.width
        drawText(lastDay, topLeft = Offset(lastDayLeft, datesTop))
        if (first.date != last.date && left + firstDay.size.width + gap <= lastDayLeft) {
            drawText(firstDay, topLeft = Offset(left, datesTop))
        }
    }
}

// How much of the spread between the lightest and the heaviest weigh-in is left free above and below them.
private const val AIR_SHARE = 0.1

// The most weigh-ins that each get their own point.
private const val MOST_POINTS = 14
