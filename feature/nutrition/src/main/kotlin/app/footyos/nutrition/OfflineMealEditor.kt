package app.footyos.nutrition

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import app.footyos.domain.decimalText
import app.footyos.ui.theme.LocalFootyColors
import app.footyos.ui.theme.QuietButton
import app.footyos.ui.theme.Space
import org.json.JSONArray
import org.json.JSONObject

/**
 * Works a meal out from what stands on the packs: for each food its values per 100 g and the
 * amount eaten. Everything stays on the phone, and no value is made up. [onApply] gets the
 * totals, the foods as they are stored with the meal, and a name made of the foods.
 */
@Composable
internal fun OfflineMealEditor(enabled: Boolean, onApply: (Nutrients, String, String) -> Unit) {
    val colors = LocalFootyColors.current
    val body = MaterialTheme.typography.bodyLarge
    var expanded by rememberSaveable { mutableStateOf(false) }
    var food by rememberSaveable { mutableStateOf("") }
    var grams by rememberSaveable { mutableStateOf("") }
    var kcal by rememberSaveable { mutableStateOf("") }
    var protein by rememberSaveable { mutableStateOf("") }
    var carbs by rememberSaveable { mutableStateOf("") }
    var fat by rememberSaveable { mutableStateOf("") }
    var rows by rememberSaveable { mutableStateOf("[]") }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.x8)) {
        QuietButton(if (expanded) "Close the label calculator" else "Work it out from labels", { expanded = !expanded }, enabled = enabled)
        if (!expanded) return@Column
        Text("For each food, enter the values per 100 g from its label and the amount you ate. Count oils and sauces too. Nothing leaves your phone.", style = body, color = colors.ink)
        FoodField("Food", food, { food = it }, enabled = enabled)
        FoodField("Amount eaten, g", grams, { grams = decimalText(it) }, enabled = enabled, number = true)
        Row(horizontalArrangement = Arrangement.spacedBy(Space.x8)) {
            FoodField("kcal per 100 g", kcal, { kcal = decimalText(it) }, Modifier.weight(1f), enabled = enabled, number = true)
            FoodField("Protein per 100 g", protein, { protein = decimalText(it) }, Modifier.weight(1f), enabled = enabled, number = true)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Space.x8)) {
            FoodField("Carbs per 100 g", carbs, { carbs = decimalText(it) }, Modifier.weight(1f), enabled = enabled, number = true)
            FoodField("Fat per 100 g", fat, { fat = decimalText(it) }, Modifier.weight(1f), enabled = enabled, number = true)
        }
        val portion = runCatching { Portion(food.trim(), grams.toDouble(), Nutrients(kcal.toDouble(), protein.toDouble(), carbs.toDouble(), fat.toDouble())) }.getOrNull()
        QuietButton("Add food", enabled = enabled && portion != null, onClick = {
            val p = requireNotNull(portion)
            val array = JSONArray(rows)
            array.put(JSONObject().put("food", p.food).put("grams", p.grams).put("values", JSONArray(p.per100g.values)))
            rows = array.toString()
            food = ""; grams = ""; kcal = ""; protein = ""; carbs = ""; fat = ""
            error = null
        })
        val array = JSONArray(rows)
        for (i in 0 until array.length()) {
            val row = array.getJSONObject(i)
            val name = row.getString("food")
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.x16), verticalAlignment = Alignment.CenterVertically) {
                Text("$name, ${row.getDouble("grams")} g", Modifier.weight(1f), style = body, color = colors.ink)
                QuietButton(
                    "Remove",
                    { val updated = JSONArray(rows); updated.remove(i); rows = updated.toString() },
                    // Each of these buttons says which food it removes.
                    Modifier.semantics { contentDescription = "Remove $name" },
                    enabled = enabled,
                )
            }
        }
        QuietButton("Use these numbers", enabled = enabled && array.length() > 0, onClick = {
            try {
                val portions = (0 until array.length()).map { i ->
                    val row = array.getJSONObject(i)
                    val values = row.getJSONArray("values")
                    Portion(row.getString("food"), row.getDouble("grams"), Nutrients(values.getDouble(0), values.getDouble(1), values.getDouble(2), values.getDouble(3)))
                }
                onApply(OfflineNutrition.estimate(portions), rows, portions.joinToString { "${it.food} ${it.grams} g" })
                expanded = false
                error = null
            } catch (_: IllegalArgumentException) { error = "These foods add up to more than one meal can hold. Check the amounts and the label values." }
        })
        error?.let { Text(it, style = body, color = MaterialTheme.colorScheme.error) }
    }
}
