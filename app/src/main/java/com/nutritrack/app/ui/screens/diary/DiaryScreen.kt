package com.nutritrack.app.ui.screens.diary

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nutritrack.app.domain.model.MacroTotals
import com.nutritrack.app.domain.model.MealEntry
import com.nutritrack.app.domain.model.MealSlot
import com.nutritrack.app.ui.MainViewModel
import com.nutritrack.app.ui.components.DateSwitcher
import com.nutritrack.app.ui.components.NumberField
import com.nutritrack.app.ui.components.SectionCard
import com.nutritrack.app.util.toDoubleSafe
import java.time.LocalDate
import kotlin.math.roundToInt

@Composable
fun DiaryScreen(
    vm: MainViewModel,
    contentPadding: PaddingValues,
    onAddFood: (LocalDate, MealSlot) -> Unit,
) {
    val summary by vm.summary.collectAsStateWithLifecycle()
    val date by vm.date.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<MealEntry?>(null) }
    var savingSlot by remember { mutableStateOf<MealSlot?>(null) }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp, end = 16.dp,
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 16.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { DateSwitcher(date, vm::prevDay, vm::nextDay, vm::today) }
        item {
            // Solo ciò che è registrato: in festa il resto è una stima.
            val c = summary?.entries.orEmpty().values.flatten().fold(MacroTotals.ZERO) { a, e -> a + e.macros }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${c.kcal.roundToInt()} kcal · P ${c.protein.roundToInt()} · C ${c.carbs.roundToInt()} · G ${c.fat.roundToInt()}",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                OutlinedButton(onClick = { vm.copyPreviousDay(null) }) {
                    Icon(Icons.Filled.ContentCopy, null)
                    Text(" Copia ieri")
                }
            }
        }
        summary?.holiday?.let { h ->
            item(key = "holiday") {
                Text(
                    "${h.name}: oggi non serve registrare, il giorno vale ${summary?.consumed?.kcal?.roundToInt()} kcal.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        MealSlot.entries.forEach { slot ->
            item(key = slot.name) {
                val entries = summary?.entries?.get(slot).orEmpty()
                SlotCard(
                    slot = slot,
                    entries = entries,
                    showCarbs = summary?.profile?.conditions?.hasDiabetes == true,
                    onAdd = { onAddFood(date, slot) },
                    onCopy = { vm.copyPreviousDay(slot) },
                    onSaveRecipe = { savingSlot = slot },
                    onEdit = { editing = it },
                    onDelete = { vm.deleteEntry(it.id) },
                )
            }
        }
    }

    editing?.let { entry ->
        PortionEditDialog(entry, onDismiss = { editing = null }, onConfirm = { g ->
            if (entry.isEstimate) vm.updateKcal(entry.id, g) else vm.updateGrams(entry.id, g)
            editing = null
        })
    }
    savingSlot?.let { slot ->
        SaveRecipeDialog(slot, onDismiss = { savingSlot = null }, onConfirm = { name ->
            vm.saveSlotAsRecipe(slot, name)
            savingSlot = null
        })
    }
}

@Composable
private fun SlotCard(
    slot: MealSlot,
    entries: List<MealEntry>,
    showCarbs: Boolean,
    onAdd: () -> Unit,
    onCopy: () -> Unit,
    onSaveRecipe: () -> Unit,
    onEdit: (MealEntry) -> Unit,
    onDelete: (MealEntry) -> Unit,
) {
    val total = entries.fold(MacroTotals.ZERO) { acc, e -> acc + e.macros }
    var menu by remember { mutableStateOf(false) }
    SectionCard(
        title = slot.label,
        action = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${total.kcal.roundToInt()} kcal" + if (showCarbs) " · ${total.carbs.roundToInt()} g carb" else "",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Box {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, "Altro") }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(
                            text = { Text("Copia dal giorno precedente") },
                            leadingIcon = { Icon(Icons.Filled.ContentCopy, null) },
                            onClick = { menu = false; onCopy() },
                        )
                        DropdownMenuItem(
                            text = { Text("Salva come pasto preferito") },
                            leadingIcon = { Icon(Icons.Filled.BookmarkAdd, null) },
                            enabled = entries.isNotEmpty(),
                            onClick = { menu = false; onSaveRecipe() },
                        )
                    }
                }
                FilledTonalIconButton(onClick = onAdd) { Icon(Icons.Filled.Add, "Aggiungi a ${slot.label}") }
            }
        },
    ) {
        if (entries.isEmpty()) {
            Text("Nessun alimento", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        }
        entries.forEachIndexed { i, e ->
            if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                Modifier.fillMaxWidth().clickable { onEdit(e) }.padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(e.name, style = MaterialTheme.typography.bodyLarge, maxLines = 2)
                    Text(
                        (if (e.isEstimate) "stima" else "${e.grams.roundToInt()} g") + " · P ${e.macros.protein.roundToInt()} · C ${e.macros.carbs.roundToInt()} · G ${e.macros.fat.roundToInt()}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text("${e.macros.kcal.roundToInt()}", style = MaterialTheme.typography.titleMedium)
                IconButton(onClick = { onDelete(e) }) { Icon(Icons.Filled.Delete, "Elimina") }
            }
        }
    }
}

@Composable
private fun PortionEditDialog(entry: MealEntry, onDismiss: () -> Unit, onConfirm: (Double) -> Unit) {
    var grams by remember { mutableStateOf((if (entry.isEstimate) entry.macros.kcal else entry.grams).roundToInt().toString()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(entry.name, maxLines = 2) },
        text = { NumberField(grams, { grams = it }, if (entry.isEstimate) "Calorie stimate" else "Quantità", suffix = if (entry.isEstimate) "kcal" else "g") },
        confirmButton = {
            Button(onClick = { grams.toDoubleSafe()?.let(onConfirm) }, enabled = (grams.toDoubleSafe() ?: 0.0) > 0) { Text("Salva") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annulla") } },
    )
}

@Composable
private fun SaveRecipeDialog(slot: MealSlot, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var name by remember { mutableStateOf("La mia ${slot.label.lowercase()} tipo") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Salva pasto") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Potrai reinserirlo con un solo tap dalla schermata di ricerca.")
                OutlinedTextField(name, { name = it }, label = { Text("Nome") }, singleLine = true)
            }
        },
        confirmButton = { Button(onClick = { onConfirm(name) }, enabled = name.isNotBlank()) { Text("Salva") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annulla") } },
    )
}
