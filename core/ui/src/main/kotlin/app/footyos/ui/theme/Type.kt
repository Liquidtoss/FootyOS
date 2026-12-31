package app.footyos.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.footyos.core.ui.R

private val Weights = listOf(FontWeight.Normal, FontWeight.SemiBold, FontWeight.Bold)

// Inter draws small and large text differently along its optical size axis, from 14 to 32.
// Choosing a place on a font's axes is still marked experimental in Compose.
@OptIn(ExperimentalTextApi::class)
private val InterBySize: Map<Int, FontFamily> = DesignRules.SCALE.map { it.coerceIn(14, 32) }.distinct().associateWith { opticalSize ->
    FontFamily(
        Weights.map { weight ->
            Font(
                R.font.inter,
                weight,
                variationSettings = FontVariation.Settings(
                    FontVariation.weight(weight.weight),
                    FontVariation.Setting("opsz", opticalSize.toFloat()),
                ),
            )
        },
    )
}

/** Inter for text of [sp], which is a size on the scale. */
fun inter(sp: Int): FontFamily = InterBySize.getValue(sp.coerceIn(14, 32))

// Sizes and line heights come in as plain numbers: the size from the scale, the line height
// a multiple of four. Large text gets tighter lines and letters, and digits keep one width
// so numbers that change don't shift. Inter's "tnum" also swaps the hyphen for one as wide as
// a digit, which pulls "weigh-in" apart. The bundled font has that one swap taken out by
// tools/tight_hyphen.py: run it again whenever the font file is replaced.
private fun style(size: Int, line: Int, weight: FontWeight) = TextStyle(
    fontFamily = inter(size),
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = line.sp,
    letterSpacing = if (size >= 32) (-0.02).em else 0.em,
    fontFeatureSettings = "tnum",
)

val FootyTypography = Typography(
    displayLarge = style(64, 72, FontWeight.Bold),
    displayMedium = style(48, 56, FontWeight.Bold),
    displaySmall = style(32, 40, FontWeight.Bold),
    headlineLarge = style(32, 40, FontWeight.Bold),
    headlineMedium = style(24, 32, FontWeight.Bold),
    headlineSmall = style(20, 28, FontWeight.SemiBold),
    titleLarge = style(20, 28, FontWeight.SemiBold),
    titleMedium = style(16, 24, FontWeight.SemiBold),
    titleSmall = style(14, 20, FontWeight.SemiBold),
    bodyLarge = style(16, 24, FontWeight.Normal),
    bodyMedium = style(14, 20, FontWeight.Normal),
    bodySmall = style(12, 16, FontWeight.Normal),
    labelLarge = style(14, 20, FontWeight.SemiBold),
    labelMedium = style(12, 16, FontWeight.SemiBold),
    labelSmall = style(12, 16, FontWeight.SemiBold),
)
