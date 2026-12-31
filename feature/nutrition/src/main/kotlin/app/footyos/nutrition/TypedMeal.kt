package app.footyos.nutrition

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import app.footyos.data.local.MealEntryEntity
import app.footyos.data.local.MealEstimateEntity
import app.footyos.ui.theme.IconChip
import app.footyos.ui.theme.LocalFootyColors
import app.footyos.ui.theme.MainButton
import app.footyos.ui.theme.Space
import java.time.LocalDate
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject

/**
 * A meal typed in by hand: its name and its four numbers, or the numbers worked out from food
 * labels. [photo] is the photo the meal is saved with, when typing follows a photo, and
 * [estimateSeen] whether an estimate of that photo was on show before. [onSave] gets the meal,
 * and the label calculation behind it when its numbers came from there. Nothing here leaves
 * the phone.
 */
@Composable
internal fun TypedMeal(
    photo: String?,
    estimateSeen: Boolean,
    date: LocalDate,
    saving: Boolean,
    onBack: () -> Unit,
    onSave: (MealEntryEntity, MealEstimateEntity?) -> Unit,
) {
    val colors = LocalFootyColors.current
    // One id for as long as this meal is typed, so a save that is tried twice writes the same meal.
    val id by rememberSaveable { mutableStateOf(UUID.randomUUID().toString()) }
    var name by rememberSaveable { mutableStateOf("") }
    var kcal by rememberSaveable { mutableStateOf("") }
    var protein by rememberSaveable { mutableStateOf("") }
    var carbs by rememberSaveable { mutableStateOf("") }
    var fat by rememberSaveable { mutableStateOf("") }
    // What the label calculator worked out, and for which photo. It is stored with the meal as long as the photo is the same.
    var labelTotals by rememberSaveable { mutableStateOf<String?>(null) }
    var labelDetails by rememberSaveable { mutableStateOf("") }
    var labelPhoto by rememberSaveable { mutableStateOf("") }
    var labelAt by rememberSaveable { mutableStateOf(0L) }
    val photoKey = photo ?: NO_PHOTO
    val amounts = listOf(kcal, protein, carbs, fat).map { it.toIntOrNull() }
    val complete = name.isNotBlank() && amounts.all { it != null && it in 0..AMOUNT_MOST }

    BackHandler(onBack = onBack)
    // The keyboard pushes the button up with it.
    Column(Modifier.fillMaxSize().imePadding()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = Space.x16)) {
            IconChip(Icons.AutoMirrored.Filled.ArrowBack, if (photo == null) "Back to Food" else "Back to the photo", onBack, Modifier.padding(vertical = Space.x8))
            Text("Type in a meal", Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineLarge, color = colors.ink)
            Spacer(Modifier.height(Space.x8))
            Text(
                if (photo == null) "Enter the numbers yourself, or work them out from food labels." else "The meal is saved with your photo. The photo stays on your phone.",
                style = MaterialTheme.typography.bodyLarge,
                color = colors.mute,
            )
            Spacer(Modifier.height(Space.x24))
            Column(verticalArrangement = Arrangement.spacedBy(Space.x16)) {
                FoodField("Meal name", name, { name = it.take(NAME_MOST) }, enabled = !saving)
                Row(horizontalArrangement = Arrangement.spacedBy(Space.x8)) {
                    FoodField("kcal", kcal, { kcal = digits(it) }, Modifier.weight(1f), enabled = !saving, number = true)
                    FoodField("Protein, g", protein, { protein = digits(it) }, Modifier.weight(1f), enabled = !saving, number = true)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(Space.x8)) {
                    FoodField("Carbs, g", carbs, { carbs = digits(it) }, Modifier.weight(1f), enabled = !saving, number = true)
                    FoodField("Fat, g", fat, { fat = digits(it) }, Modifier.weight(1f), enabled = !saving, number = true)
                }
            }
            Spacer(Modifier.height(Space.x32))
            OfflineMealEditor(enabled = !saving) { totals, details, description ->
                val rounded = totals.rounded()
                kcal = rounded[0].toString(); protein = rounded[1].toString(); carbs = rounded[2].toString(); fat = rounded[3].toString()
                name = description.take(NAME_MOST)
                labelTotals = JSONArray(totals.values).toString()
                labelDetails = JSONObject().put("portions", JSONArray(details)).put("geminiShownBeforeOffline", estimateSeen).toString()
                labelPhoto = photoKey
                labelAt = System.currentTimeMillis()
            }
            Spacer(Modifier.height(Space.x16))
        }
        MainButton(
            if (saving) "Saving" else "Save meal",
            {
                val fromLabels = labelTotals?.takeIf { labelPhoto == photoKey }?.let {
                    val values = JSONArray(it)
                    MealEstimateEntity(id, "offline", labelPhoto, values.getDouble(0), values.getDouble(1), values.getDouble(2), values.getDouble(3),
                        OfflineNutrition.VERSION, labelAt, labelDetails)
                }
                onSave(
                    MealEntryEntity(id, date.toString(), name.trim(), photo, kcal.toInt(), protein.toInt(), carbs.toInt(), fat.toInt(),
                        source = if (fromLabels != null) "offline (user confirmed)" else "manual"),
                    fromLabels,
                )
            },
            Modifier.padding(Space.x16),
            enabled = complete && !saving,
        )
    }
}

private fun digits(typed: String): String = typed.filter(Char::isDigit).take(AMOUNT_DIGITS)

// What a meal without a photo is filed under where a photo's name is expected.
private const val NO_PHOTO = "no-photo"
private const val NAME_MOST = 200
private const val AMOUNT_MOST = 10000
private const val AMOUNT_DIGITS = 5
