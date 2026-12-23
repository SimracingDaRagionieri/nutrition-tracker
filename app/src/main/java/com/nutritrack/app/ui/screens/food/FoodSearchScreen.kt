package com.nutritrack.app.ui.screens.food

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PostAdd
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nutritrack.app.domain.model.FoodItem
import com.nutritrack.app.domain.model.HealthConditions
import com.nutritrack.app.ui.components.FoodWarningsView
import com.nutritrack.app.ui.components.foodWarnings
import com.nutritrack.app.domain.model.MealSlot
import com.nutritrack.app.domain.model.Recipe
import com.nutritrack.app.ui.components.ChipSelector
import com.nutritrack.app.ui.components.NumberField
import com.nutritrack.app.ui.navigation.containerViewModel
import com.nutritrack.app.ui.theme.NutriColors
import com.nutritrack.app.util.label
import com.nutritrack.app.util.toDoubleSafe
import java.time.LocalDate
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FoodSearchScreen(
    date: LocalDate,
    slot: MealSlot,
    scannedBarcode: String?,
    onBarcodeConsumed: () -> Unit,
    onScan: () -> Unit,
    onCreateFood: (barcode: String?) -> Unit,
    onBack: () -> Unit,
) {
    val vm = containerViewModel(key = "food_${date.toEpochDay()}_${slot.name}") { FoodSearchViewModel(it, date, slot) }
    val state by vm.state.collectAsStateWithLifecycle()
    val recent by vm.recent.collectAsStateWithLifecycle()
    val custom by vm.custom.collectAsStateWithLifecycle()
    val recipes by vm.recipes.collectAsStateWithLifecycle()
    val conditions by vm.conditions.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var tab by rememberSaveable { mutableIntStateOf(0) }

    LaunchedEffect(scannedBarcode) {
        if (scannedBarcode != null) {
            vm.onBarcode(scannedBarcode)
            onBarcodeConsumed()
        }
    }
    LaunchedEffect(Unit) {
        vm.events.collect { e ->
            when (e) {
                is FoodEvent.Message -> snackbar.showSnackbar(e.text)
                is FoodEvent.CreateFromBarcode -> onCreateFood(e.barcode)
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(slot.label)
                        Text(date.label(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Indietro") } },
                actions = {
                    IconButton(onClick = { onCreateFood(null) }) { Icon(Icons.Filled.PostAdd, "Nuovo alimento") }
                    FilledTonalIconButton(onClick = onScan) { Icon(Icons.Filled.QrCodeScanner, "Scansiona codice a barre") }
                    Spacer(Modifier.width(8.dp))
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            OutlinedTextField(
                value = state.query,
                onValueChange = vm::onQuery,
                placeholder = { Text("Cerca alimento…") },
                leadingIcon = { Icon(Icons.Filled.Search, null) },
                trailingIcon = {
                    if (state.query.isNotEmpty()) IconButton(onClick = { vm.onQuery("") }) { Icon(Icons.Filled.Clear, "Cancella") }
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            )
            if (state.barcodeLoading) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(12.dp))
                    Text("Cerco il prodotto su Open Food Facts…")
                }
            }

            if (state.query.isNotBlank()) {
                LazyColumn(contentPadding = PaddingValues(16.dp, 0.dp, 16.dp, 24.dp)) {
                    foodItems(state.local, conditions, onClick = vm::select, onFavorite = vm::toggleFavorite)
                    item {
                        Spacer(Modifier.height(12.dp))
                        if (state.remoteLoading) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.width(12.dp))
                                Text("Ricerca su Open Food Facts…")
                            }
                        } else if (state.remote.isEmpty()) {
                            OutlinedButton(onClick = vm::searchOnline, modifier = Modifier.fillMaxWidth()) {
                                Icon(Icons.Filled.CloudDownload, null)
                                Text("  Cerca \"${state.query}\" su Open Food Facts")
                            }
                        }
                        state.remoteMessage?.let {
                            Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
                        }
                    }
                    if (state.remote.isNotEmpty()) {
                        item {
                            Text("Open Food Facts", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(vertical = 8.dp))
                        }
                        foodItems(state.remote, conditions, onClick = vm::select, onFavorite = null)
                    }
                }
            } else {
                TabRow(selectedTabIndex = tab) {
                    Tab(tab == 0, onClick = { tab = 0 }, text = { Text("Frequenti") })
                    Tab(tab == 1, onClick = { tab = 1 }, text = { Text("Pasti salvati") })
                    Tab(tab == 2, onClick = { tab = 2 }, text = { Text("Miei alimenti") })
                }
                LazyColumn(contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 24.dp)) {
                    when (tab) {
                        0 -> foodItems(recent, conditions, onClick = vm::select, onFavorite = vm::toggleFavorite)
                        1 -> {
                            if (recipes.isEmpty()) {
                                item {
                                    Text(
                                        "Nessun pasto salvato. Dal Diario usa ⋮ › \"Salva come pasto preferito\" per creare ad es. \"La mia colazione tipo\".",
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            items(recipes, key = { it.id }) { r ->
                                RecipeRow(r, onAdd = { vm.addRecipe(r) }, onDelete = { vm.deleteRecipe(r) })
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            }
                        }
                        else -> {
                            item {
                                OutlinedButton(onClick = { onCreateFood(null) }, modifier = Modifier.fillMaxWidth()) {
                                    Icon(Icons.Filled.Add, null)
                                    Text("  Crea alimento personalizzato")
                                }
                            }
                            items(custom, key = { it.id }) { f ->
                                FoodRow(f, conditions, onClick = { vm.select(f) }, onFavorite = { vm.toggleFavorite(f) }, onDelete = { vm.deleteCustomFood(f) })
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            }
                        }
                    }
                }
            }
        }
    }

    state.selected?.let { food ->
        PortionDialog(
            food = food,
            conditions = conditions,
            onDismiss = { vm.select(null) },
            onFavorite = { vm.toggleFavorite(food) },
            onConfirm = { grams -> vm.add(food, grams) },
        )
    }
}

private fun LazyListScope.foodItems(
    list: List<FoodItem>,
    conditions: HealthConditions,
    onClick: (FoodItem) -> Unit,
    onFavorite: ((FoodItem) -> Unit)?,
) {
    items(list, key = { "${it.id}_${it.barcode}_${it.name}" }) { f ->
        FoodRow(f, conditions, onClick = { onClick(f) }, onFavorite = onFavorite?.let { cb -> { cb(f) } }, onDelete = null)
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun FoodRow(
    food: FoodItem,
    conditions: HealthConditions,
    onClick: () -> Unit,
    onFavorite: (() -> Unit)?,
    onDelete: (() -> Unit)?,
) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(food.displayName, style = MaterialTheme.typography.bodyLarge, maxLines = 2)
            Text(
                "${food.kcal100.roundToInt()} kcal · P ${food.protein100.roundToInt()} · C ${food.carbs100.roundToInt()} · G ${food.fat100.roundToInt()}  /100 g",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            // In lista solo gli avvisi gravi (allergeni, gravidanza): gli altri nel dettaglio.
            val severe = foodWarnings(food, conditions).filter { it.severe }
            severe.forEach { Text(it.text, style = MaterialTheme.typography.labelMedium, color = NutriColors.Danger) }
        }
        if (onFavorite != null) {
            IconButton(onClick = onFavorite) {
                Icon(
                    if (food.isFavorite) Icons.Filled.Star else Icons.Filled.StarBorder,
                    "Preferito",
                    tint = if (food.isFavorite) NutriColors.Carbs else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (onDelete != null) IconButton(onClick = onDelete) { Icon(Icons.Filled.Delete, "Elimina") }
    }
}

@Composable
private fun RecipeRow(recipe: Recipe, onAdd: () -> Unit, onDelete: () -> Unit) {
    val t = recipe.totals
    Row(Modifier.fillMaxWidth().clickable(onClick = onAdd).padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(recipe.name, style = MaterialTheme.typography.bodyLarge)
            Text(
                recipe.items.joinToString { it.name.substringBefore(" · ") },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
            )
            Text(
                "${t.kcal.roundToInt()} kcal · P ${t.protein.roundToInt()} · C ${t.carbs.roundToInt()} · G ${t.fat.roundToInt()}",
                style = MaterialTheme.typography.labelMedium,
            )
        }
        IconButton(onClick = onDelete) { Icon(Icons.Filled.Delete, "Elimina pasto salvato") }
        FilledTonalIconButton(onClick = onAdd) { Icon(Icons.Filled.Add, "Aggiungi con un tap") }
    }
}

@Composable
private fun PortionDialog(
    food: FoodItem,
    conditions: HealthConditions,
    onDismiss: () -> Unit,
    onFavorite: () -> Unit,
    onConfirm: (Double) -> Unit,
) {
    val defaultG = food.servingG?.roundToInt() ?: 100
    var grams by remember(food.id, food.barcode) { mutableStateOf(defaultG.toString()) }
    val g = grams.toDoubleSafe() ?: 0.0
    val m = food.macrosFor(g)
    val quick = listOfNotNull(food.servingG?.roundToInt(), 50, 100, 150, 200).distinct()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(food.displayName, modifier = Modifier.weight(1f), maxLines = 2)
                IconButton(onClick = onFavorite) {
                    Icon(
                        if (food.isFavorite) Icons.Filled.Star else Icons.Filled.StarBorder, "Preferito",
                        tint = if (food.isFavorite) NutriColors.Carbs else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                NumberField(grams, { grams = it }, "Quantità", suffix = "g", modifier = Modifier.fillMaxWidth())
                ChipSelector(quick, g.roundToInt(), { if (it == food.servingG?.roundToInt()) "Porzione ${it}g" else "${it}g" }) {
                    grams = it.toString()
                }
                Text("${m.kcal.roundToInt()} kcal", style = MaterialTheme.typography.headlineSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text("P ${m.protein.roundToInt()} g", color = NutriColors.Protein)
                    Text("C ${m.carbs.roundToInt()} g", color = NutriColors.Carbs)
                    Text("G ${m.fat.roundToInt()} g", color = NutriColors.Fat)
                    Text("F ${m.fiber.roundToInt()} g", color = NutriColors.Fiber)
                }
                if (food.sugars100 != null || food.salt100 != null) {
                    Text(
                        listOfNotNull(
                            food.sugars100?.let { "Zuccheri %.1f g".format(m.sugars) },
                            food.salt100?.let { "Sale %.2f g".format(m.salt) },
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                FoodWarningsView(food, conditions)
            }
        },
        confirmButton = { Button(onClick = { onConfirm(g) }, enabled = g > 0) { Text("Aggiungi") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annulla") } },
    )
}
