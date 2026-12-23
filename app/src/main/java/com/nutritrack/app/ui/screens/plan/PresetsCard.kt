package com.nutritrack.app.ui.screens.plan

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import com.nutritrack.app.domain.engine.Habit
import com.nutritrack.app.domain.model.ChoiceGroup
import com.nutritrack.app.domain.model.ChoiceUsage
import com.nutritrack.app.domain.model.MealSlot
import com.nutritrack.app.domain.model.Recipe
import com.nutritrack.app.domain.model.byFrequency
import com.nutritrack.app.domain.usecase.DailySummary
import com.nutritrack.app.ui.MainViewModel
import com.nutritrack.app.ui.components.SectionCard
import kotlin.math.roundToInt

private const val MAX_PER_SLOT = 6

/** Pasti salvati, un tocco e sono nel diario. Prima le fasce ancora vuote, poi i più usati. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PresetsCard(s: DailySummary, recipes: List<Recipe>, usage: List<ChoiceUsage>, habit: Habit?, vm: MainViewModel) {
    var naming by remember { mutableStateOf<Habit?>(null) }
    // L'ordine per frequenza resta fermo finché la schermata è aperta.
    val sorted = remember(recipes, usage.isEmpty()) { recipes.byFrequency(usage, ChoiceGroup.RECIPE) { it.id.toString() } }
    val bySlot = sorted.groupBy { it.defaultSlot }.toList()
        .sortedWith(compareBy({ (slot, _) -> slot != null && s.entries[slot].orEmpty().isNotEmpty() }, { (slot, _) -> slot?.ordinal ?: 99 }))

    SectionCard(title = "I tuoi pasti abituali") {
        bySlot.forEach { (slot, list) ->
            Text(slot?.label ?: "Altri", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                list.take(MAX_PER_SLOT).forEach { r ->
                    AssistChip(onClick = { vm.addPreset(r) }, label = { Text("${r.name} · ${r.totals.kcal.roundToInt()} kcal") })
                }
            }
        }
        if (habit != null) {
            if (bySlot.isNotEmpty()) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Text("${habit.slot.label}: lo mangi spesso, vuoi salvarlo?", style = MaterialTheme.typography.bodyLarge)
            Text(
                habit.items.joinToString(", ") { "${it.name} ${it.grams.roundToInt()} g" } +
                    ". ${habit.times} volte nell'ultimo mese, ${habit.totals.kcal.roundToInt()} kcal.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row {
                TextButton(onClick = { naming = habit }) { Text("Salva") }
                TextButton(onClick = { vm.dismissHabit(habit) }) { Text("No, grazie") }
            }
        }
    }

    naming?.let { h ->
        var name by rememberSaveable { mutableStateOf(suggestedName(h)) }
        AlertDialog(
            onDismissRequest = { naming = null },
            title = { Text("Come lo chiami?") },
            text = { OutlinedTextField(name, { name = it }, singleLine = true, label = { Text("Nome del pasto") }) },
            confirmButton = {
                Button(onClick = {
                    vm.saveHabit(h, name)
                    naming = null
                }) { Text("Salva") }
            },
            dismissButton = { TextButton(onClick = { naming = null }) { Text("Annulla") } },
        )
    }
}

private fun suggestedName(h: Habit): String {
    val main = h.items.maxBy { it.macros.kcal }.name.substringBefore(" (")
    return if (h.slot == MealSlot.BREAKFAST) "Colazione con ${main.lowercase()}" else main
}
