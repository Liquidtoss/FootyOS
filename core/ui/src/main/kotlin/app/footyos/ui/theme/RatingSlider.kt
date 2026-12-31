package app.footyos.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

private val Thumb = Space.x24

/**
 * A rating from 1 to 10 with its number beside it. Without a value the track is empty and
 * the number is a dash. Every tap reports where it landed, also on the place the thumb is
 * already at and on 1, so an unrated row can be set to any value with one touch. A drag
 * reports each value it passes. With a [label], its name stands in front.
 */
@Composable
fun RatingSlider(value: Int?, onValue: (Int) -> Unit, modifier: Modifier = Modifier, label: String = "") {
    val colors = LocalFootyColors.current
    val report by rememberUpdatedState(onValue)
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(Space.x16), verticalAlignment = Alignment.CenterVertically) {
        if (label.isNotEmpty()) {
            // One width for every label, so a column of sliders lines up.
            Text(label, Modifier.width(88.dp).clearAndSetSemantics { }, style = MaterialTheme.typography.titleMedium)
        }
        Canvas(
            Modifier
                .weight(1f)
                .height(Target)
                .semantics {
                    if (label.isNotEmpty()) contentDescription = label
                    stateDescription = value?.toString() ?: "Not rated"
                    progressBarRangeInfo = ProgressBarRangeInfo(
                        current = (value ?: ControlRules.RATING_MIN).toFloat(),
                        range = ControlRules.RATING_MIN.toFloat()..ControlRules.RATING_MAX.toFloat(),
                        steps = ControlRules.RATING_MAX - ControlRules.RATING_MIN - 1,
                    )
                    setProgress { wanted ->
                        report(wanted.roundToInt().coerceIn(ControlRules.RATING_MIN, ControlRules.RATING_MAX))
                        true
                    }
                }
                .pointerInput(Unit) {
                    detectTapGestures { touch -> report(ratingUnder(touch.x, size.width, Thumb.toPx())) }
                }
                .pointerInput(Unit) {
                    var last = 0
                    detectHorizontalDragGestures(
                        onDragStart = { touch ->
                            last = ratingUnder(touch.x, size.width, Thumb.toPx())
                            report(last)
                        },
                    ) { change, _ ->
                        change.consume()
                        val now = ratingUnder(change.position.x, size.width, Thumb.toPx())
                        if (now != last) {
                            last = now
                            report(now)
                        }
                    }
                },
        ) {
            val track = Space.x8.toPx()
            val top = (size.height - track) / 2
            val round = CornerRadius(track / 2)
            drawRoundRect(colors.track, Offset(0f, top), Size(size.width, track), round)
            if (value != null) {
                val radius = Thumb.toPx() / 2
                val at = radius + ControlRules.ratingShare(value) * (size.width - 2 * radius)
                drawRoundRect(colors.ink, Offset(0f, top), Size(at, track), round)
                drawCircle(colors.ink, radius, Offset(at, size.height / 2))
            }
        }
        Text(
            value?.toString() ?: "–",
            Modifier.widthIn(min = Space.x32).clearAndSetSemantics { },
            style = MaterialTheme.typography.headlineMedium,
            textAlign = TextAlign.End,
            maxLines = 1,
        )
    }
}

// The thumb's middle travels from half a thumb inside one end of the track to half a thumb
// inside the other, and a touch is read against that same stretch.
private fun ratingUnder(x: Float, width: Int, thumb: Float): Int =
    ControlRules.ratingAt((x - thumb / 2) / (width - thumb))
