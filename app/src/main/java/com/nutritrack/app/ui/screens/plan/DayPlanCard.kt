package com.nutritrack.app.ui.screens.plan

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.nutritrack.app.domain.engine.DayPlanner
import com.nutritrack.app.domain.model.ChoiceGroup
import com.nutritrack.app.domain.model.ChoiceUsage
import com.nutritrack.app.domain.model.DayType
import com.nutritrack.app.domain.model.Intensity
import com.nutritrack.app.domain.model.PlannedMeal
import com.nutritrack.app.domain.model.PlannedSport
import com.nutritrack.app.domain.model.SportType
import com.nutritrack.app.domain.model.byFrequency
import com.nutritrack.app.domain.usecase.DailySummary
import com.nutritrack.app.ui.MainViewModel
import com.nutritrack.app.ui.components.ChipSelector
import com.nutritrack.app.ui.components.NumberField
import com.nutritrack.app.ui.components.SectionCard
import com.nutritrack.app.ui.theme.NutriColors
import com.nutritrack.app.util.toDoubleSafe
import java.time.LocalDate
import kotlin.math.roundToInt

/** Il piano del giorno: che giornata è, sport previsto e pasti fuori già messi in conto. */
@Composable
fun DayPlanCard(s: DailySummary, usage: List<ChoiceUsage>, vm: MainViewModel, onWeek: () -> Unit) {
    val today = LocalDate.now()
    val past = s.date.isBefore(today)
    var sportDialog by remember { mutableStateOf(false) }
    var mealDialog by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<PlannedMeal?>(null) }

    SectionCard(
        title = when {
            s.date == today -> "Che giornata è?"
            past -> "Com'è andata la giornata"
            else -> "Che giornata sarà?"
        },
        action = { TextButton(onClick = onWeek) { Text("Settimana tipo") } },
    ) {
        ChipSelector(DayType.entries, s.dayType, { it.label }) { t ->
            if (t == DayType.SPORT) sportDialog = true else vm.setDayType(t)
        }
        Text(
            when {
                s.profile.overrides.kcal != null && s.dayType == DayType.SEDENTARY ->
                    "Hai fissato le kcal a mano nelle Impostazioni: il tipo di giornata non le cambia, lo sport invece si somma"
                else -> s.dayType.description
            } + ". Fabbisogno del giorno: ${s.energy.dynamicTdee.roundToInt()} kcal, obiettivo ${s.targets.kcal.roundToInt()} kcal.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        s.plan?.sport?.let { sport ->
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            SportRow(s, sport, past, onEdit = { sportDialog = true }, onDone = { vm.confirmSport(sport) })
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        s.plannedMeals.forEach { m ->
            PlannedMealRow(
                m, s.profile.conditions,
                future = s.date.isAfter(today),
                onEdit = { editing = m },
                onConfirm = { vm.confirmEatingOut(m) },
                onDelete = { vm.deleteEatingOut(m) },
            )
        }
        OutlinedButton(onClick = { mealDialog = true }, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Filled.Add, null)
            Text(if (past) "  Aggiungi un pasto fuori" else "  Mangio fuori")
        }
    }

    if (sportDialog) {
        SportDialog(
            initial = s.plan?.sport, usage = usage, weightKg = s.profile.weightKg,
            onDismiss = { sportDialog = false },
            onConfirm = {
                vm.setSportPlan(it)
                sportDialog = false
            },
        )
    }
    if (mealDialog || editing != null) {
        EatingOutDialog(
            date = s.date, usage = usage, conditions = s.profile.conditions, editing = editing,
            onDismiss = {
                mealDialog = false
                editing = null
            },
            onConfirm = { kind, slot, macros, eaten ->
                vm.saveEatingOut(editing?.id ?: 0L, kind, slot, macros, eaten)
                mealDialog = false
                editing = null
            },
        )
    }
}

@Composable
private fun SportRow(s: DailySummary, sport: PlannedSport, past: Boolean, onEdit: () -> Unit, onDone: () -> Unit) {
    val kcal = DayPlanner.sportKcal(sport, s.profile.weightKg).roundToInt()
    val logged = s.activities.any { it.type == sport.type }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("${sport.type.label}, ${sport.durationMin} min", style = MaterialTheme.typography.bodyLarge)
            Text(
                when {
                    logged -> "Registrato: vale quello che hai fatto"
                    past -> "Non registrato, quindi non conta"
                    s.pendingSport == null -> "Hai già registrato di più con altre attività"
                    else -> "+$kcal kcal già messe in conto"
                },
                style = MaterialTheme.typography.labelMedium,
                color = if (logged) NutriColors.Accent else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (!logged) {
            IconButton(onClick = onEdit) { Icon(Icons.Filled.Edit, "Modifica allenamento") }
            if (!s.date.isAfter(LocalDate.now())) TextButton(onClick = onDone) { Text("Fatto") }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlannedMealRow(
    m: PlannedMeal,
    conditions: com.nutritrack.app.domain.model.HealthConditions,
    future: Boolean,
    onEdit: () -> Unit,
    onConfirm: () -> Unit,
    onDelete: () -> Unit,
) {
    var tips by rememberSaveable(m.kind) { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(m.name, style = MaterialTheme.typography.bodyLarge)
                Text(
                    "${m.slot.label}, circa ${m.macros.kcal.roundToInt()} kcal",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onEdit) { Icon(Icons.Filled.Edit, "Modifica ${m.name}") }
            IconButton(onClick = onDelete) { Icon(Icons.Filled.Delete, "Togli ${m.name}") }
        }
        m.kind.warnings(conditions).filter { it.second }.forEach { (text, _) ->
            Text(text, style = MaterialTheme.typography.labelMedium, color = NutriColors.Danger)
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!future) TextButton(onClick = onConfirm) { Text("Ho mangiato, registra") }
            TextButton(onClick = { tips = !tips }) { Text(if (tips) "Nascondi consigli" else "Cosa ordinare") }
        }
        if (tips) OrderTipsText(m.kind, conditions)
    }
}

@Composable
internal fun SportDialog(
    initial: PlannedSport?,
    usage: List<ChoiceUsage>,
    weightKg: Double,
    onDismiss: () -> Unit,
    onConfirm: (PlannedSport) -> Unit,
) {
    val sports = remember { SportType.entries.byFrequency(usage, ChoiceGroup.SPORT) { it.name } }
    var type by remember { mutableStateOf(initial?.type ?: sports.first()) }
    var intensity by remember { mutableStateOf(initial?.intensity ?: Intensity.MODERATE) }
    var minutes by remember { mutableStateOf((initial?.durationMin ?: 60).toString()) }
    var manual by remember { mutableStateOf(initial?.manualKcal != null) }
    var kcal by remember { mutableStateOf(initial?.manualKcal?.roundToInt()?.toString() ?: "") }

    val min = minutes.toIntOrNull()?.takeIf { it in 1..1000 }
    val manualKcal = kcal.toDoubleSafe()?.takeIf { it in 1.0..5000.0 }
    val sport = if (min == null || (manual && manualKcal == null)) null
    else PlannedSport(type, intensity, min, if (manual) manualKcal else null)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Sport previsto") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ChipSelector(sports, type, { it.label }) { type = it }
                NumberField(minutes, { minutes = it.filter(Char::isDigit) }, "Durata", Modifier.fillMaxWidth(), "min", decimal = false)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Conosco già le kcal", modifier = Modifier.weight(1f))
                    Switch(checked = manual, onCheckedChange = { manual = it })
                }
                if (manual) {
                    NumberField(kcal, { kcal = it.filter(Char::isDigit) }, "Kcal bruciate", Modifier.fillMaxWidth(), "kcal", decimal = false)
                } else {
                    Text("Intensità", style = MaterialTheme.typography.labelLarge)
                    ChipSelector(Intensity.entries, intensity, { it.label }) { intensity = it }
                }
                sport?.let {
                    Text(
                        "+${DayPlanner.sportKcal(it, weightKg).roundToInt()} kcal per la giornata",
                        style = MaterialTheme.typography.titleMedium,
                        color = NutriColors.Accent,
                    )
                }
                Text(
                    "Quando registri l'allenamento, questa stima viene sostituita: non si conta due volte.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = { Button(onClick = { sport?.let(onConfirm) }, enabled = sport != null) { Text("Salva") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annulla") } },
    )
}
