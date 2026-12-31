package app.footyos.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class DesignRulesTest {
    @Test fun sizesSpacingAndTimingAreJudgedByTheRules() {
        assertTrue(DesignRules.onScale(14))
        assertFalse(DesignRules.onScale(13))
        assertEquals(listOf(12, 14, 16, 20, 24, 32, 48, 64), DesignRules.SCALE)

        for (dp in listOf(0, 4, 8, 16, 24, 48, 56)) assertTrue("$dp dp", DesignRules.onGrid(dp))
        for (dp in listOf(1, 2, 6, 12, 20, 28)) assertFalse("$dp dp", DesignRules.onGrid(dp))

        assertTrue(DesignRules.animationOk(300))
        assertTrue(DesignRules.animationOk(200, 100))
        assertFalse(DesignRules.animationOk(301))
        assertFalse(DesignRules.animationOk(200, 150))
    }

    @Test fun sourceWithAnOffValueIsReported() {
        assertEquals(1, DesignRules.violations("Text(fontSize = 13.sp)").size)
        assertEquals(1, DesignRules.violations("padding(12.dp)").size)
        assertEquals(1, DesignRules.violations("tween(400)").size)
        assertEquals(1, DesignRules.violations("tween<Float>(durationMillis = 301)").size)
        assertEquals(1, DesignRules.violations("letterSpacing = 1.5.sp").size)
        assertEquals(1, DesignRules.violations("Spacer(Modifier.height(0.5.dp))").size)
        assertEquals(
            listOf("line 2: 20.dp is off the spacing grid", "line 3: 22.sp is not a size on the type scale"),
            DesignRules.violations("Column {\n  Spacer(Modifier.height(20.dp))\n  Text(\"Hi\", fontSize = 22.sp)\n}"),
        )
    }

    @Test fun sourceWithinTheRulesIsClean() {
        assertEquals(emptyList<String>(), DesignRules.violations("padding(16.dp); tween(200)"))
        assertEquals(emptyList<String>(), DesignRules.violations("border(1.dp, line); padding(0.dp, 4.dp); tween(300)"))
        assertEquals(emptyList<String>(), DesignRules.violations("Text(fontSize = 14.sp, lineHeight = 20.sp)"))
        // Values that aren't written as numbers can't be judged here. The theme's own tests cover those.
        assertEquals(emptyList<String>(), DesignRules.violations("padding(Space.x16); tween(Motion.Land.ms); fontSize = size.sp"))
    }

    @Test fun contrastFollowsTheWcagFormula() {
        assertEquals(21.0, DesignRules.contrast(0xFFFFFFFF, 0xFF000000), 0.01)
        assertEquals(21.0, DesignRules.contrast(0xFF000000, 0xFFFFFFFF), 0.01)
        assertEquals(1.0, DesignRules.contrast(0xFF808080, 0xFF808080), 0.001)
        assertEquals(4.54, DesignRules.contrast(0xFF767676, 0xFFFFFFFF), 0.01)
        // Text that is half see-through reads as the mix of itself and what is behind it.
        assertEquals(DesignRules.contrast(0xFF7F7F7F, 0xFFFFFFFF), DesignRules.contrast(0x80000000, 0xFFFFFFFF), 0.001)
    }

    @Test fun everyTextStyleIsOnTheScale() {
        assertEquals(15, textStyles.size)
        for ((name, style) in textStyles) {
            assertTrue("$name has a size in sp", style.fontSize.isSp)
            val size = style.fontSize.value
            assertTrue("$name is ${size} sp", size == size.toInt().toFloat() && DesignRules.onScale(size.toInt()))
        }
    }

    @Test fun everyTextStyleIsInterWithEvenLinesAndSteadyDigits() {
        val weights = setOf(FontWeight.Normal, FontWeight.SemiBold, FontWeight.Bold)
        for ((name, style) in textStyles) {
            val size = style.fontSize.value.toInt()
            val line = style.lineHeight.value
            assertEquals("$name font", inter(size), style.fontFamily)
            assertTrue("$name weight ${style.fontWeight}", style.fontWeight in weights)
            assertTrue("$name line height $line", style.lineHeight.isSp && line % 4f == 0f && line >= size)
            assertEquals("$name digits", "tnum", style.fontFeatureSettings)
        }
    }

    @Test fun everySpaceIsOnTheGrid() {
        val spaces = listOf(Space.x4, Space.x8, Space.x16, Space.x24, Space.x32, Space.x48)
        assertEquals(listOf(4f, 8f, 16f, 24f, 32f, 48f), spaces.map { it.value })
        for (space in spaces) assertTrue("$space", DesignRules.onGrid(space.value.toInt()))
    }

    @Test fun everyMotionIsWithinTheLimit() {
        assertEquals(listOf(100, 200, 300), Motion.entries.map { it.ms })
        for (motion in Motion.entries) assertTrue("$motion", motion.ms > 0 && DesignRules.animationOk(motion.ms))
    }

    @Test fun everyTextPairIsReadableInBothSchemes() {
        for ((scheme, colors) in schemes) {
            for (pair in colors.textPairs) {
                val needed = if (pair.largeOnly) LARGE_TEXT_CONTRAST else TEXT_CONTRAST
                val ratio = DesignRules.contrast(pair.text.argb(), pair.background.argb())
                assertTrue("$scheme, ${pair.name}: $ratio to 1, needs $needed", ratio >= needed)
            }
        }
    }

    @Test fun materialNamesAreReadableInBothSchemes() {
        for ((scheme, colors) in schemes) {
            val material = materialScheme(colors, dark = scheme == "dark")
            for ((name, text, background) in material.textPairs()) {
                val ratio = DesignRules.contrast(text.argb(), background.argb())
                assertTrue("$scheme, $name: $ratio to 1", ratio >= TEXT_CONTRAST)
            }
        }
    }

    @Test fun inkLeadsAndOrangeIsOnlyTertiary() {
        for ((scheme, colors) in schemes) {
            val material = materialScheme(colors, dark = scheme == "dark")
            assertEquals(scheme, colors.ink, material.primary)
            assertEquals(scheme, Color(0xFFF27B45), material.tertiary)
            assertEquals(scheme, Color(0xFF12172B), material.onTertiary)
            val others = listOf(material.primary, material.secondary, material.primaryContainer, material.secondaryContainer,
                material.surface, material.background, material.surfaceVariant, material.outline, material.inversePrimary)
            assertFalse(scheme, colors.orange in others)
        }
    }

    @Test fun theWindowOpensInTheGroundColor() {
        assertEquals(FootyColors.Light.ground.argb(), windowBackground("values"))
        assertEquals(FootyColors.Dark.ground.argb(), windowBackground("values-night"))
    }

    @Test fun everySourceFileFollowsTheRules() {
        val sources = mainSources()
        assertTrue("found only ${sources.size} files under $root", sources.size > 20)
        val broken = sources.filterKeys { it !in NOT_YET }
            .mapValues { (_, file) -> DesignRules.violations(file.readText()) }
            .filterValues { it.isNotEmpty() }
        assertTrue(
            broken.entries.joinToString("\n", prefix = "Off the design rules:\n") { (path, found) -> "$path\n  " + found.joinToString("\n  ") },
            broken.isEmpty(),
        )
    }

    @Test fun notYetNamesOnlyFilesThatStillBreakARule() {
        val sources = mainSources()
        val done = NOT_YET.filter { path -> sources[path]?.let { DesignRules.violations(it.readText()).isEmpty() } ?: true }
        assertEquals("Take these off NOT_YET: they are gone or follow the rules now.", emptyList<String>(), done)
    }

    private val schemes = listOf("dark" to FootyColors.Dark, "light" to FootyColors.Light)

    private val textStyles: List<Pair<String, TextStyle>> = with(FootyTypography) {
        listOf(
            "displayLarge" to displayLarge, "displayMedium" to displayMedium, "displaySmall" to displaySmall,
            "headlineLarge" to headlineLarge, "headlineMedium" to headlineMedium, "headlineSmall" to headlineSmall,
            "titleLarge" to titleLarge, "titleMedium" to titleMedium, "titleSmall" to titleSmall,
            "bodyLarge" to bodyLarge, "bodyMedium" to bodyMedium, "bodySmall" to bodySmall,
            "labelLarge" to labelLarge, "labelMedium" to labelMedium, "labelSmall" to labelSmall,
        )
    }

    private fun ColorScheme.textPairs(): List<Triple<String, Color, Color>> = listOf(
        Triple("onPrimary", onPrimary, primary),
        Triple("onPrimaryContainer", onPrimaryContainer, primaryContainer),
        Triple("onSecondary", onSecondary, secondary),
        Triple("onSecondaryContainer", onSecondaryContainer, secondaryContainer),
        Triple("onTertiary", onTertiary, tertiary),
        Triple("onTertiaryContainer", onTertiaryContainer, tertiaryContainer),
        Triple("onBackground", onBackground, background),
        Triple("onSurface", onSurface, surface),
        Triple("onSurfaceVariant", onSurfaceVariant, surfaceVariant),
        Triple("onSurfaceVariant on surface", onSurfaceVariant, surface),
        Triple("onSurface on surfaceContainerHigh", onSurface, surfaceContainerHigh),
        Triple("onSurface on surfaceContainerHighest", onSurface, surfaceContainerHighest),
        Triple("onSurfaceVariant on surfaceContainerHighest", onSurfaceVariant, surfaceContainerHighest),
        Triple("inverseOnSurface", inverseOnSurface, inverseSurface),
        Triple("inversePrimary on inverseSurface", inversePrimary, inverseSurface),
        Triple("onError", onError, error),
        Triple("onErrorContainer", onErrorContainer, errorContainer),
        Triple("error on surface", error, surface),
        Triple("error on background", error, background),
    )

    private fun Color.argb(): Long = toArgb().toLong() and 0xFFFFFFFFL

    private fun windowBackground(folder: String): Long {
        val theme = File(root, "app/src/main/res/$folder/themes.xml").readText()
        val color = Regex("""android:windowBackground">#([0-9A-Fa-f]{6})<""").find(theme)
        return checkNotNull(color) { "$folder/themes.xml sets no solid windowBackground" }.groupValues[1].toLong(16) or 0xFF000000
    }

    // The top of the repository, found from wherever Gradle runs the test.
    private val root: File = generateSequence(File("").absoluteFile) { it.parentFile }
        .first { File(it, "settings.gradle.kts").isFile }

    /** Every Kotlin file under a module's src/main, by its path from the top of the repository. */
    private fun mainSources(): Map<String, File> = root.walkTopDown()
        .onEnter { it.name != "build" && !it.name.startsWith(".") }
        .filter { it.isFile && it.extension == "kt" }
        .associateBy { it.relativeTo(root).invariantSeparatorsPath }
        .filterKeys { "/src/main/" in it }

    companion object {
        const val TEXT_CONTRAST = 4.5
        const val LARGE_TEXT_CONTRAST = 3.0

        /**
         * Files written before the design rules, which still hold sizes and spacing off them.
         * Rewriting a screen takes its files off this list. Nothing is ever added.
         */
        val NOT_YET: Set<String> = setOf(
            "app/src/main/java/app/footyos/ui/FootyOsApp.kt",
            "app/src/main/java/app/footyos/ui/TodayScreen.kt",
            "core/clips/src/main/kotlin/app/footyos/ui/components/ExerciseReferenceDialog.kt",
            "core/ui/src/main/kotlin/app/footyos/ui/components/Layout.kt",
            "feature/nutrition/src/main/kotlin/app/footyos/nutrition/GeminiSetup.kt",
            "feature/nutrition/src/main/kotlin/app/footyos/nutrition/MealPhotoCard.kt",
            "feature/nutrition/src/main/kotlin/app/footyos/nutrition/NutritionScreen.kt",
            "feature/progress/src/main/kotlin/app/footyos/progress/WeightChart.kt",
            "feature/training/src/main/kotlin/app/footyos/training/TrainingScreen.kt",
            "feature/training/src/main/kotlin/app/footyos/training/TrainingSession.kt",
        )
    }
}
