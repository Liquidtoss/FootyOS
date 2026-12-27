package app.footyos.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withLink

/** The licence of the figure's base model requires this wherever the clips are introduced. */
@Composable
fun FigureCredit() = Text(
    buildAnnotatedString {
        append("Figure adapted from “")
        withLink(LinkAnnotation.Url("https://sketchfab.com/3d-models/male-anatomy-figure-e39449c8c59346788834b94706faf4bb")) { append("Male anatomy figure") }
        append("” by C.J..Goldman, ")
        withLink(LinkAnnotation.Url("https://creativecommons.org/licenses/by/4.0/")) { append("CC BY 4.0") }
        append(".")
    },
    style = MaterialTheme.typography.labelSmall,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
)
