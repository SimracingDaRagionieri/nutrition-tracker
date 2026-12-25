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
import androidx.compose.material.icons.filled.Celebration
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.nutritrack.app.domain.model.Festivities
import com.nutritrack.app.domain.model.Holiday
import com.nutritrack.app.domain.usecase.DailySummary
import com.nutritrack.app.ui.MainViewModel
import com.nutritrack.app.ui.components.NumberField
import com.nutritrack.app.ui.components.SectionCard
import com.nutritrack.app.ui.theme.NutriColors
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.roundToInt

private val dayMonth = DateTimeFormatter.ofPattern("d MMMM", Locale.ITALIAN)
private val fullDay = DateTimeFormatter.ofPattern("EEE d MMMM yyyy", Locale.ITALIAN)
private const val DAY_MS = 86_400_000L

private val Holiday.period: String
    get() = if (start == end) "il ${start.format(dayMonth)}" else "dal ${start.format(dayMonth)} al ${end.format(dayMonth)}"

/** Sostituisce piano, menù e bilancio nei giorni di festa: non c'è niente da fare. */
@Composable
fun HolidayCard(s: DailySummary, h: Holiday, all: List<Holiday>, vm: MainViewModel) {
    var edit by remember { mutableStateOf(false) }
    SectionCard(title = h.name, action = { Icon(Icons.Filled.Celebration, null, tint = NutriColors.Carbs) }) {
        Text("Giorno di festa: niente da registrare", style = MaterialTheme.typography.titleMedium)
        Text(
            "Conto ${s.consumed.kcal.roundToInt()} kcal al posto tuo, ${h.period}. I promemoria di pasti e acqua sono in pausa " +
                "e dopo la festa non ti tolgo calorie per recuperare.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (s.profile.conditions.hasDiabetes || s.profile.conditions.pregnancy.isActive || s.profile.conditions.allergens.isNotEmpty()) {
            Text(
                "La pausa riguarda solo il conteggio: continua a seguire le indicazioni del medico, le terapie e le precauzioni sugli alimenti.",
                style = MaterialTheme.typography.bodySmall,
                color = NutriColors.Surplus,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { edit = true }) { Text("Modifica") }
            if (s.date == LocalDate.now()) TextButton(onClick = { vm.endHolidayToday(h) }) { Text("Torna al piano da oggi") }
        }
    }
    if (edit) HolidayDialog(h, all, onDismiss = { edit = false }) {
        vm.saveHoliday(it)
        edit = false
    }
}

/** Proposta per Natale o Pasqua, da una settimana prima e anche a festa iniziata. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HolidaySuggestionCard(h: Holiday, all: List<Holiday>, vm: MainViewModel) {
    var edit by remember { mutableStateOf(false) }
    SectionCard(title = "${h.name}: ti prendi una pausa?", action = { Icon(Icons.Filled.Celebration, null, tint = NutriColors.Carbs) }) {
        Text(
            "${h.period.replaceFirstChar { it.uppercase() }} non registri nulla: conto ${h.dailyKcal} kcal al giorno.",
            style = MaterialTheme.typography.bodyMedium,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { vm.saveHoliday(h) }) { Text("Attiva") }
            OutlinedButton(onClick = { edit = true }) { Text("Scegli le date") }
            TextButton(onClick = { vm.dismissHoliday(h) }) { Text("No, grazie") }
        }
    }
    if (edit) HolidayDialog(h, all, onDismiss = { edit = false }) {
        vm.saveHoliday(it)
        edit = false
    }
}

/** Elenco delle feste nella schermata Settimana tipo. */
@Composable
fun HolidaysCard(all: List<Holiday>, vm: MainViewModel) {
    var editing by remember { mutableStateOf<Holiday?>(null) }
    val today = LocalDate.now()
    // Le feste vecchie restano nei conti ma non affollano l'elenco.
    val shown = all.filter { !it.end.isBefore(today.minusDays(30)) }
    SectionCard(title = "Feste senza registrare", action = { Icon(Icons.Filled.Celebration, null, tint = NutriColors.Carbs) }) {
        Text(
            "Nei giorni di festa non segni nulla e ogni giorno vale una stima fissa.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        shown.forEach { h ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(h.name)
                    Text(
                        "${h.period}, ${h.dailyKcal} kcal al giorno",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = { editing = h }) { Icon(Icons.Filled.Edit, "Modifica ${h.name}") }
                IconButton(onClick = { vm.deleteHoliday(h) }) { Icon(Icons.Filled.Delete, "Elimina ${h.name}") }
            }
        }
        TextButton(onClick = {
            editing = Festivities.upcoming(today).firstOrNull { f -> all.none { it.overlaps(f) } }
                ?: Holiday(0, "Festa", today, today.plusDays(6))
        }) { Text("Aggiungi una festa") }
    }
    editing?.let { h ->
        HolidayDialog(h, all, onDismiss = { editing = null }) {
            vm.saveHoliday(it)
            editing = null
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HolidayDialog(initial: Holiday, all: List<Holiday>, onDismiss: () -> Unit, onConfirm: (Holiday) -> Unit) {
    var name by remember { mutableStateOf(initial.name) }
    var start by remember { mutableStateOf(initial.start) }
    var end by remember { mutableStateOf(initial.end) }
    var kcal by remember { mutableStateOf(initial.dailyKcal.toString()) }
    var picking by remember { mutableStateOf<Boolean?>(null) } // true = inizio, false = fine

    val value = kcal.toIntOrNull()?.takeIf { it in Holiday.KCAL_RANGE }
    val days = ChronoUnit.DAYS.between(start, end) + 1
    val result = value?.let { Holiday(initial.id, name.trim().ifEmpty { "Festa" }, start, end, it) }
    val error = when {
        days < 1 -> "L'ultimo giorno viene prima del primo."
        days > Holiday.MAX_DAYS -> "Al massimo ${Holiday.MAX_DAYS} giorni."
        value == null -> "Inserisci da ${Holiday.KCAL_RANGE.first} a ${Holiday.KCAL_RANGE.last} kcal."
        result != null && all.any { it.id != initial.id && it.overlaps(result) } -> "Si sovrappone a un'altra festa già impostata."
        else -> null
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Festa") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (initial.id == 0L) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Festivities.upcoming(LocalDate.now()).forEach { f ->
                            AssistChip(
                                onClick = {
                                    name = f.name
                                    start = f.start
                                    end = f.end
                                },
                                label = { Text("${f.name} ${f.start.year}") },
                            )
                        }
                    }
                }
                OutlinedTextField(name, { name = it }, label = { Text("Nome") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedButton(onClick = { picking = true }, modifier = Modifier.fillMaxWidth()) { Text("Dal ${start.format(fullDay)}") }
                OutlinedButton(onClick = { picking = false }, modifier = Modifier.fillMaxWidth()) { Text("Al ${end.format(fullDay)}") }
                NumberField(kcal, { kcal = it.filter(Char::isDigit) }, "Kcal al giorno", Modifier.fillMaxWidth(), "kcal", decimal = false)
                Text(
                    error ?: if (days == 1L) "1 giorno senza registrare" else "$days giorni senza registrare",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (error != null) NutriColors.Danger else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = { Button(onClick = { result?.let(onConfirm) }, enabled = error == null) { Text("Salva") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annulla") } },
    )

    picking?.let { isStart ->
        DayPicker(if (isStart) start else end, onDismiss = { picking = null }) { d ->
            if (isStart) {
                // Spostando l'inizio la durata resta la stessa.
                end = d.plusDays(ChronoUnit.DAYS.between(start, end).coerceAtLeast(0))
                start = d
            } else {
                end = d
            }
            picking = null
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DayPicker(initial: LocalDate, onDismiss: () -> Unit, onPick: (LocalDate) -> Unit) {
    val state = rememberDatePickerState(initialSelectedDateMillis = initial.toEpochDay() * DAY_MS)
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = { state.selectedDateMillis?.let { onPick(LocalDate.ofEpochDay(Math.floorDiv(it, DAY_MS))) } }) { Text("OK") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annulla") } },
    ) { DatePicker(state) }
}
