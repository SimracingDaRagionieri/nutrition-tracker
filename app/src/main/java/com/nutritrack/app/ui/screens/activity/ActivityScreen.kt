package com.nutritrack.app.ui.screens.activity

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nutritrack.app.domain.engine.ActivityCalculator
import com.nutritrack.app.domain.engine.EnergyBalanceEngine
import com.nutritrack.app.domain.model.ActivityEntry
import com.nutritrack.app.domain.model.ActivitySource
import com.nutritrack.app.domain.model.Intensity
import com.nutritrack.app.domain.model.ChoiceGroup
import com.nutritrack.app.domain.model.SportType
import com.nutritrack.app.domain.model.byFrequency
import com.nutritrack.app.health.HealthAvailability
import com.nutritrack.app.ui.MainViewModel
import com.nutritrack.app.ui.components.ChipSelector
import com.nutritrack.app.ui.components.DateSwitcher
import com.nutritrack.app.ui.components.NumberField
import com.nutritrack.app.ui.components.SectionCard
import com.nutritrack.app.ui.theme.NutriColors
import com.nutritrack.app.util.toDoubleSafe
import kotlin.math.roundToInt

@Composable
fun ActivityScreen(vm: MainViewModel, contentPadding: PaddingValues) {
    val summary by vm.summary.collectAsStateWithLifecycle()
    val date by vm.date.collectAsStateWithLifecycle()
    val healthStatus by vm.healthStatus.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val usage by vm.usage.collectAsStateWithLifecycle()
    // Ordine fissato all'apertura: i pulsanti non si spostano mentre li usi.
    val sports = remember { SportType.entries.byFrequency(usage, ChoiceGroup.SPORT) { it.name } }
    var type by rememberSaveable { mutableStateOf(sports.first()) }
    var intensity by rememberSaveable { mutableStateOf(Intensity.MODERATE) }
    var duration by rememberSaveable { mutableStateOf("60") }
    var manual by rememberSaveable { mutableStateOf(false) }
    var manualKcal by rememberSaveable { mutableStateOf("") }

    val weight = summary?.profile?.weightKg ?: 70.0
    val minutes = duration.toIntOrNull() ?: 0
    val estimate = ActivityCalculator.netKcal(type, intensity, minutes, weight)
    val gross = ActivityCalculator.grossKcal(type, intensity, minutes, weight)

    val availability = remember { vm.healthAvailability() }
    val permissionLauncher = rememberLauncherForActivityResult(remember { vm.healthPermissionContract() }) { granted ->
        vm.onHealthPermissionsResult(granted)
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp, end = 16.dp,
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 16.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { DateSwitcher(date, vm::prevDay, vm::nextDay, vm::today) }
        item {
            SectionCard(title = "Aggiungi attività", action = { Icon(Icons.Filled.FitnessCenter, null, tint = NutriColors.Accent) }) {
                ChipSelector(sports, type, { it.label }) { type = it }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Inserisci kcal manualmente", modifier = Modifier.weight(1f))
                    Switch(checked = manual, onCheckedChange = { manual = it })
                }
                NumberField(duration, { duration = it.filter(Char::isDigit) }, "Durata", Modifier.fillMaxWidth(), "min", decimal = false)
                if (manual) {
                    NumberField(
                        manualKcal, { manualKcal = it }, "Kcal bruciate", Modifier.fillMaxWidth(), "kcal",
                        supportingText = "Es. dal cardiofrequenzimetro. Verranno sommate così come sono.",
                    )
                } else {
                    Text("Intensità", style = MaterialTheme.typography.labelLarge)
                    ChipSelector(Intensity.entries, intensity, { "${it.label} (${type.met(it)} MET)" }) { intensity = it }
                    Text(
                        "Stima: +${estimate.roundToInt()} kcal nette (${gross.roundToInt()} lorde − quota a riposo già nel TDEE)",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                val extra = if (manual) manualKcal.toDoubleSafe() ?: 0.0 else estimate
                if (extra > 0) {
                    Text(
                        "Target aggiornato: +${(extra * EnergyBalanceEngine.EXTRA_CARBS_SHARE / 4).roundToInt()} g carboidrati, " +
                            "+${(extra * EnergyBalanceEngine.EXTRA_PROTEIN_SHARE / 4).roundToInt()} g proteine, " +
                            "+${(extra * EnergyBalanceEngine.EXTRA_FAT_SHARE / 9).roundToInt()} g grassi",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Button(
                    onClick = {
                        vm.addActivity(type, intensity, minutes, if (manual) manualKcal.toDoubleSafe() else null)
                        manualKcal = ""
                    },
                    enabled = if (manual) (manualKcal.toDoubleSafe() ?: 0.0) > 0 else minutes > 0,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Aggiungi") }
            }
        }

        val acts = summary?.activities.orEmpty()
        item {
            SectionCard(title = "Attività del giorno") {
                if (acts.isEmpty()) {
                    Text("Nessuna attività registrata", color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    Text(
                        "Totale: +${acts.sumOf { it.kcal }.roundToInt()} kcal · ${acts.sumOf { it.durationMin }} min",
                        style = MaterialTheme.typography.titleMedium,
                        color = NutriColors.Accent,
                    )
                }
            }
        }
        items(acts, key = { it.id }) { a -> ActivityRow(a, onDelete = { vm.deleteActivity(a.id) }) }

        item {
            SectionCard(title = "Health Connect") {
                val enabled = summary?.profile?.healthConnectEnabled == true
                when (availability) {
                    HealthAvailability.NOT_SUPPORTED -> Text(
                        "Health Connect non è disponibile su questo dispositivo.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    HealthAvailability.NEEDS_UPDATE -> {
                        Text("Installa o aggiorna Health Connect per leggere passi e calorie attive.")
                        OutlinedButton(onClick = {
                            runCatching { context.startActivity(vm.healthInstallIntent()) }
                        }) { Text("Apri Play Store") }
                    }
                    HealthAvailability.AVAILABLE -> {
                        Text(
                            "Legge passi e calorie attive. Anti-doppio conteggio: si sommano solo i passi oltre quelli " +
                                "previsti dal tuo livello di attività e non già coperti dagli allenamenti registrati qui.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (enabled) {
                            Text("${summary?.health?.steps ?: 0} passi · bonus +${summary?.energy?.stepsBonusKcal?.roundToInt() ?: 0} kcal")
                            healthStatus?.let { Text(it, style = MaterialTheme.typography.labelSmall) }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { vm.syncHealth(silent = false) }) { Text("Sincronizza") }
                                OutlinedButton(onClick = { vm.disableHealth() }) { Text("Disattiva") }
                            }
                        } else {
                            Button(onClick = { permissionLauncher.launch(vm.healthPermissions) }) { Text("Collega Health Connect") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActivityRow(a: ActivityEntry, onDelete: () -> Unit) {
    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(a.type.label, style = MaterialTheme.typography.titleMedium)
                Text(
                    if (a.source == ActivitySource.MANUAL) "${a.durationMin} min · kcal inserite a mano"
                    else "${a.durationMin} min · intensità ${a.intensity.label.lowercase()} (${a.type.met(a.intensity)} MET)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text("+${a.kcal.roundToInt()} kcal", color = NutriColors.Accent, style = MaterialTheme.typography.titleMedium)
            IconButton(onClick = onDelete) { Icon(Icons.Filled.Delete, "Elimina") }
        }
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.background)
}
