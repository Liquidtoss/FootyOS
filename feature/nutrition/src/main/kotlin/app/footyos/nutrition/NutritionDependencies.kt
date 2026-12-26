package app.footyos.nutrition

import app.footyos.data.NutritionRepository
import app.footyos.data.SettingsRepository

/** Everything the nutrition screen needs from the app. Photo analysis outlives the screen, so the app owns it. */
class NutritionDependencies(
    val repository: NutritionRepository,
    val settings: SettingsRepository,
    val geminiKeys: GeminiKeyStore,
    val geminiAnalysis: GeminiAnalysis,
)
