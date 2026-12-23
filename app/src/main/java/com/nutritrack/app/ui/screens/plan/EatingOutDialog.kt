package com.nutritrack.app.ui.screens.plan

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.nutritrack.app.domain.model.ChoiceGroup
import com.nutritrack.app.domain.model.ChoiceUsage
import com.nutritrack.app.domain.model.EatingOut
import com.nutritrack.app.domain.model.HealthConditions
import com.nutritrack.app.domain.model.MacroTotals
import com.nutritrack.app.domain.model.MealSlot
import com.nutritrack.app.domain.model.PlannedMeal
import com.nutritrack.app.domain.model.byFrequency
import com.nutritrack.app.domain.model.orderTips
import com.nutritrack.app.ui.components.ChipSelector
import com.nutritrack.app.ui.components.NumberField
import com.nutritrack.app.ui.theme.NutriColors
import com.nutritrack.app.util.toDoubleSafe
import java.time.LocalDate
import kotlin.math.roundToInt

private enum class Size(val label: String, val factor: Double) {
    LIGHT("Leggero", 0.75),
    USUAL("Normale", 1.0),
    HUGE("Esagerato", 1.25),
}

/**
 * Prima si sceglie il locale (i più usati in alto), poi pasto e quantità.
 * @param date null = giorno della settimana tipo: si salva soltanto
 */
@Composable
fun EatingOutDialog(
    date: LocalDate?,
    usage: List<ChoiceUsage>,
    conditions: HealthConditions,
    editing: PlannedMeal?,
    onDismiss: () -> Unit,
    onConfirm: (kind: EatingOut, slot: MealSlot, macros: MacroTotals, eaten: Boolean) -> Unit,
) {
    var kind by remember { mutableStateOf(editing?.kind) }
    val chosen = kind
    if (chosen == null) {
        KindPicker(usage, onDismiss, onPick = { kind = it })
    } else {
        Details(chosen, date, conditions, editing, onDismiss, onBack = { kind = null }, onConfirm = onConfirm)
    }
}

@Composable
private fun KindPicker(usage: List<ChoiceUsage>, onDismiss: () -> Unit, onPick: (EatingOut) -> Unit) {
    // Ordine fissato all'apertura, così la lista non si muove sotto le dita.
    val sorted = remember { EatingOut.entries.byFrequency(usage, ChoiceGroup.EATING_OUT) { it.name } }
    var query by remember { mutableStateOf("") }
    val q = query.trim()
    val shown = if (q.isEmpty()) sorted else sorted.filter { it.label.contains(q, true) || it.includes.contains(q, true) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Dove mangi?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    query, { query = it }, placeholder = { Text("Cerca: pizza, sushi, carne…") },
                    singleLine = true, modifier = Modifier.fillMaxWidth(),
                )
                LazyColumn(Modifier.heightIn(max = 420.dp)) {
                    if (shown.isEmpty()) {
                        item { Text("Nessun locale trovato: scegli \"Cena fuori\" e correggi le kcal.", Modifier.padding(vertical = 12.dp)) }
                    }
                    items(shown, key = { it.name }) { e ->
                        Row(
                            Modifier.fillMaxWidth().clickable { onPick(e) }.padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(e.label, style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    e.includes,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text("${e.macros.kcal.roundToInt()} kcal", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(start = 8.dp))
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Annulla") } },
    )
}

@Composable
private fun Details(
    kind: EatingOut,
    date: LocalDate?,
    conditions: HealthConditions,
    editing: PlannedMeal?,
    onDismiss: () -> Unit,
    onBack: () -> Unit,
    onConfirm: (EatingOut, MealSlot, MacroTotals, Boolean) -> Unit,
) {
    val today = LocalDate.now()
    val initial = editing?.takeIf { it.kind == kind }
    var slot by remember(kind) { mutableStateOf(initial?.slot ?: kind.defaultSlot) }
    var kcal by remember(kind) { mutableStateOf((initial?.macros ?: kind.macros).kcal.roundToInt().toString()) }
    val value = kcal.toDoubleSafe()?.takeIf { it in 50.0..8000.0 }
    val macros = value?.let { kind.macros.scaled(it / kind.macros.kcal) }
    val size = Size.entries.firstOrNull { value != null && it.kcal(kind) == value.roundToInt() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(kind.label) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("${kind.includes}. Stima volutamente alta.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                ChipSelector(Size.entries, size, { it.label }) { kcal = it.kcal(kind).toString() }
                NumberField(kcal, { kcal = it.filter(Char::isDigit) }, "Calorie stimate", Modifier.fillMaxWidth(), "kcal", decimal = false)
                macros?.let { m ->
                    Text("P ${m.protein.roundToInt()} g · C ${m.carbs.roundToInt()} g · G ${m.fat.roundToInt()} g")
                }
                Text("Quale pasto?", style = MaterialTheme.typography.labelLarge)
                ChipSelector(MealSlot.entries, slot, { it.label }) { slot = it }
                kind.warnings(conditions).forEach { (text, severe) ->
                    Text(text, style = MaterialTheme.typography.labelMedium, color = if (severe) NutriColors.Danger else NutriColors.Surplus)
                }
                OrderTipsText(kind, conditions)
                TextButton(onClick = onBack) { Text("Cambia locale") }
            }
        },
        confirmButton = {
            // Un giorno passato si registra soltanto; oggi si può prenotare o registrare.
            if (date == null) {
                Button(onClick = { macros?.let { onConfirm(kind, slot, it, false) } }, enabled = macros != null) { Text("Salva") }
            } else if (date.isBefore(today)) {
                Button(onClick = { macros?.let { onConfirm(kind, slot, it, true) } }, enabled = macros != null) { Text("Registra") }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (date == today) {
                        TextButton(onClick = { macros?.let { onConfirm(kind, slot, it, true) } }, enabled = macros != null) { Text("Già mangiato") }
                    }
                    Button(onClick = { macros?.let { onConfirm(kind, slot, it, false) } }, enabled = macros != null) { Text("Metti in conto") }
                }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annulla") } },
    )
}

/** Kcal arrotondate a 10 per ogni taglia. */
private fun Size.kcal(kind: EatingOut): Int = (kind.macros.kcal * factor / 10).roundToInt() * 10

/** Cosa scegliere e cosa pesa di più in quel tipo di locale. */
@Composable
internal fun OrderTipsText(kind: EatingOut, conditions: HealthConditions) {
    val tips = remember(kind, conditions) { kind.orderTips(conditions) }
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        if (tips.better.isNotEmpty()) {
            Text("Più leggero", style = MaterialTheme.typography.labelLarge, color = NutriColors.Accent)
            tips.better.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
        }
        Text("Pesa di più", style = MaterialTheme.typography.labelLarge, color = NutriColors.Surplus)
        tips.heavier.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
    }
}
