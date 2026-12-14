package com.nutritrack.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import com.nutritrack.app.domain.model.FoodItem
import com.nutritrack.app.domain.model.HealthConditions
import com.nutritrack.app.domain.model.PregnancyFoodSafety
import com.nutritrack.app.ui.theme.NutriColors

data class FoodWarning(val text: String, val severe: Boolean)

/** Avvisi su un alimento in base alle condizioni dell'utente. */
fun foodWarnings(food: FoodItem, c: HealthConditions): List<FoodWarning> = buildList {
    val conflicts = food.conflicts(c.allergens)
    if (conflicts.isNotEmpty()) add(FoodWarning("⚠ Contiene: " + conflicts.joinToString { it.label.lowercase() }, true))
    if (c.allergens.isNotEmpty() && food.allergens == null) {
        add(FoodWarning("Allergeni non indicati: controlla l'etichetta", false))
    }
    if (c.pregnancy.isActive) {
        PregnancyFoodSafety.warningFor(food.name)?.let { add(FoodWarning("Gravidanza/allattamento: $it", true)) }
    }
    if (c.limitSalt && (food.salt100 ?: 0.0) >= 1.5) {
        add(FoodWarning("Molto salato: %.1f g di sale per 100 g".format(food.salt100), false))
    }
    if (c.hasDiabetes && (food.sugars100 ?: 0.0) >= 15.0) {
        add(FoodWarning("Ricco di zuccheri: %.0f g per 100 g".format(food.sugars100), false))
    }
}

@Composable
fun FoodWarningsView(food: FoodItem, conditions: HealthConditions) {
    val warnings = foodWarnings(food, conditions)
    if (warnings.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        warnings.forEach { w ->
            Text(
                w.text,
                style = MaterialTheme.typography.labelMedium,
                color = if (w.severe) NutriColors.Danger else NutriColors.Surplus,
            )
        }
    }
}
