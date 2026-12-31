package app.footyos.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import app.footyos.domain.Exercise
import app.footyos.ui.theme.LocalFootyColors
import app.footyos.ui.theme.Space

/**
 * One picture out of [exercise]'s clip, small enough for a row in a list. A screen reader
 * passes over it, because the row beside it names the exercise. Whoever shows these also
 * shows [FigureCredit] on the same screen.
 */
@Composable
fun ExerciseStill(exercise: Exercise, modifier: Modifier = Modifier) {
    val still = remember(exercise.id) { Demo.of(exercise).still }
    // The box keeps its place in the row even where there is no picture to put in it.
    Box(modifier.size(Space.x48).clip(MaterialTheme.shapes.small).background(LocalFootyColors.current.quiet)) {
        if (still != null) {
            Image(painterResource(still), contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
    }
}
