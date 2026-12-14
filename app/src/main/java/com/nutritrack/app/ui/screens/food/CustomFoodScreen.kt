package com.nutritrack.app.ui.screens.food

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.nutritrack.app.domain.engine.NutritionCalculator
import com.nutritrack.app.domain.model.Allergen
import com.nutritrack.app.domain.model.FoodItem
import com.nutritrack.app.ui.components.MultiChipSelector
import com.nutritrack.app.ui.components.NumberField
import com.nutritrack.app.ui.components.SectionCard
import com.nutritrack.app.ui.navigation.LocalAppContainer
import com.nutritrack.app.util.toDoubleSafe
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/** Creazione di un alimento personalizzato (valori per 100 g, come in etichetta). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomFoodScreen(initialBarcode: String?, onDone: () -> Unit) {
    val container = LocalAppContainer.current
    val scope = rememberCoroutineScope()
    var name by rememberSaveable { mutableStateOf("") }
    var brand by rememberSaveable { mutableStateOf("") }
    var barcode by rememberSaveable { mutableStateOf(initialBarcode ?: "") }
    var kcal by rememberSaveable { mutableStateOf("") }
    var protein by rememberSaveable { mutableStateOf("") }
    var carbs by rememberSaveable { mutableStateOf("") }
    var fat by rememberSaveable { mutableStateOf("") }
    var fiber by rememberSaveable { mutableStateOf("") }
    var serving by rememberSaveable { mutableStateOf("") }
    var sugars by rememberSaveable { mutableStateOf("") }
    var salt by rememberSaveable { mutableStateOf("") }
    var allergenNames by rememberSaveable { mutableStateOf(listOf<String>()) }
    val allergens = allergenNames.mapNotNull { n -> Allergen.entries.firstOrNull { it.name == n } }.toSet()

    val p = protein.toDoubleSafe() ?: 0.0
    val c = carbs.toDoubleSafe() ?: 0.0
    val f = fat.toDoubleSafe() ?: 0.0
    val fib = fiber.toDoubleSafe() ?: 0.0
    val estimated = p * NutritionCalculator.KCAL_PROTEIN + c * NutritionCalculator.KCAL_CARBS + f * NutritionCalculator.KCAL_FAT + fib * NutritionCalculator.KCAL_FIBER
    val kcalValue = kcal.toDoubleSafe() ?: estimated.takeIf { it > 0 }
    val valid = name.isNotBlank() && kcalValue != null && (p + c + f) <= 100.5

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Nuovo alimento") },
                navigationIcon = { IconButton(onClick = onDone) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Indietro") } },
            )
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SectionCard(title = "Alimento") {
                OutlinedTextField(name, { name = it }, label = { Text("Nome *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(brand, { brand = it }, label = { Text("Marca") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                NumberField(barcode, { barcode = it.filter(Char::isDigit) }, "Codice a barre", Modifier.fillMaxWidth(), decimal = false)
                NumberField(serving, { serving = it }, "Porzione tipica", Modifier.fillMaxWidth(), "g", supportingText = "Opzionale: velocizza l'inserimento")
            }
            SectionCard(title = "Valori per 100 g") {
                NumberField(
                    kcal, { kcal = it }, "Energia", Modifier.fillMaxWidth(), "kcal",
                    supportingText = if (kcal.isBlank() && estimated > 0) "Vuoto = stimato dai macro: ${estimated.roundToInt()} kcal" else null,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    NumberField(protein, { protein = it }, "Proteine", Modifier.weight(1f), "g")
                    NumberField(carbs, { carbs = it }, "Carboidrati", Modifier.weight(1f), "g")
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    NumberField(fat, { fat = it }, "Grassi", Modifier.weight(1f), "g")
                    NumberField(fiber, { fiber = it }, "Fibre", Modifier.weight(1f), "g")
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    NumberField(sugars, { sugars = it }, "di cui zuccheri", Modifier.weight(1f), "g")
                    NumberField(salt, { salt = it }, "Sale", Modifier.weight(1f), "g")
                }
                val declared = kcal.toDoubleSafe()
                if (declared != null && estimated > 0 && abs(declared - estimated) / declared > 0.2) {
                    Text(
                        "Attenzione: le kcal dichiarate differiscono dai macro (stima ${estimated.roundToInt()} kcal). Controlla l'etichetta.",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                if (p + c + f > 100.5) {
                    Text("La somma dei macro supera 100 g", color = MaterialTheme.colorScheme.error)
                }
            }
            SectionCard(title = "Allergeni (dall'etichetta)") {
                MultiChipSelector(Allergen.entries, allergens, { it.label }) { a ->
                    allergenNames = if (a.name in allergenNames) allergenNames - a.name else allergenNames + a.name
                }
            }
            Button(
                enabled = valid,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                onClick = {
                    val k = kcalValue ?: return@Button
                    scope.launch {
                        container.foodRepository.saveCustomFood(
                            FoodItem(
                                id = 0, name = name.trim(), brand = brand.trim().ifBlank { null },
                                barcode = barcode.ifBlank { null }, kcal100 = k, protein100 = p, carbs100 = c,
                                fat100 = f, fiber100 = fib, servingG = serving.toDoubleSafe()?.takeIf { it > 0 },
                                isCustom = true, isFavorite = true,
                                sugars100 = sugars.toDoubleSafe(), salt100 = salt.toDoubleSafe(),
                                allergens = allergens,
                            ),
                        )
                        onDone()
                    }
                },
            ) { Text("Salva alimento") }
        }
    }
}
