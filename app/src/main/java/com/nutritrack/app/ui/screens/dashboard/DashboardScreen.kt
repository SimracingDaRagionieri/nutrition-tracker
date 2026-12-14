package com.nutritrack.app.ui.screens.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.filled.LocalDrink
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nutritrack.app.domain.model.EnergyStatus
import com.nutritrack.app.domain.model.GapSuggestion
import com.nutritrack.app.domain.model.MealSlot
import com.nutritrack.app.domain.model.PregnancyFoodSafety
import com.nutritrack.app.ui.components.MedicalNotice
import com.nutritrack.app.domain.usecase.DailySummary
import com.nutritrack.app.ui.MainViewModel
import com.nutritrack.app.ui.UpdateState
import com.nutritrack.app.ui.components.UpdateBanner
import com.nutritrack.app.ui.components.DateSwitcher
import com.nutritrack.app.ui.components.EnergyRing
import com.nutritrack.app.ui.components.LinearBar
import com.nutritrack.app.ui.components.MacroBarRow
import com.nutritrack.app.ui.components.NumberField
import com.nutritrack.app.ui.components.SectionCard
import com.nutritrack.app.ui.components.StatBlock
import com.nutritrack.app.ui.components.WeightChart
import com.nutritrack.app.ui.theme.NumberStyle
import com.nutritrack.app.ui.theme.NutriColors
import com.nutritrack.app.util.liters
import com.nutritrack.app.util.toDoubleSafe
import kotlin.math.abs
import kotlin.math.roundToInt

fun statusColor(s: EnergyStatus): Color = when (s) {
    EnergyStatus.DEFICIT -> NutriColors.Deficit
    EnergyStatus.ON_TARGET -> NutriColors.OnTarget
    EnergyStatus.SURPLUS -> NutriColors.Surplus
}

@Composable
fun DashboardScreen(vm: MainViewModel, contentPadding: PaddingValues) {
    val summary by vm.summary.collectAsStateWithLifecycle()
    val date by vm.date.collectAsStateWithLifecycle()
    val suggestions by vm.suggestions.collectAsStateWithLifecycle()
    val trend by vm.weightTrend.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val healthStatus by vm.healthStatus.collectAsStateWithLifecycle()
    val update by vm.update.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) { vm.syncHealth(silent = true) }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp, end = 16.dp,
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 16.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (update !is UpdateState.Idle && update !is UpdateState.UpToDate && update !is UpdateState.Checking) {
            item { UpdateBanner(update, vm) }
        }
        item { DateSwitcher(date, vm::prevDay, vm::nextDay, vm::today) }
        val s = summary
        if (s == null) {
            item { Text("Caricamento…", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            return@LazyColumn
        }
        item { EnergyCard(s) }
        if (s.profile.conditions.any) {
            item { ConditionsCard(s) }
        }
        item {
            SectionCard(title = "Macronutrienti") {
                s.macros.forEach { MacroBarRow(it) }
            }
        }
        if (s.profile.conditions.hasDiabetes) {
            item { CarbsPerMealCard(s) }
        }
        item { GapCard(s, suggestions, onAdd = { vm.addSuggestion(it) }) }
        item {
            WaterCard(
                waterMl = s.waterMl, targetMl = s.targets.waterMl, glassMl = settings.glassMl,
                onAdd = { vm.addWater() }, onRemove = { vm.removeWater() },
            )
        }
        if (s.profile.healthConnectEnabled) {
            item { HealthCard(s, healthStatus, onSync = { vm.syncHealth(silent = false) }) }
        }
        item {
            WeightCard(
                lastWeight = trend.lastOrNull()?.weightKg,
                trendWeight = trend.lastOrNull()?.movingAverage,
                onAdd = { vm.addWeight(it) },
            ) { WeightChart(trend.takeLast(30), height = 140.dp) }
        }
    }
}

@Composable
private fun EnergyCard(s: DailySummary) {
    val e = s.energy
    val color = statusColor(e.status)
    SectionCard(title = "Bilancio energetico") {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            EnergyRing(fraction = (e.consumedKcal / e.dynamicTargetKcal).toFloat(), color = color) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(e.consumedKcal.roundToInt().toString(), style = NumberStyle)
                    Text("/ ${e.dynamicTargetKcal.roundToInt()} kcal", style = MaterialTheme.typography.labelMedium)
                }
            }
            Spacer(Modifier.width(16.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = color.copy(alpha = 0.18f)),
                ) {
                    Text(
                        e.status.label.uppercase(),
                        color = color,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
                val rem = e.remainingToTarget
                Text(
                    if (rem >= 0) "Restano ${rem.roundToInt()} kcal" else "Oltre il target di ${abs(rem).roundToInt()} kcal",
                    style = MaterialTheme.typography.titleMedium,
                )
                val net = e.netBalanceVsTdee
                Text(
                    if (net < 0) "Deficit reale: ${abs(net).roundToInt()} kcal" else "Surplus reale: +${net.roundToInt()} kcal",
                    color = if (net < 0) NutriColors.Deficit else NutriColors.Surplus,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    "rispetto al dispendio totale (${e.dynamicTdee.roundToInt()} kcal)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            StatBlock(e.baseTargetKcal.toString(), "Target base")
            StatBlock("+${e.exerciseKcal.roundToInt()}", "Sport", NutriColors.Accent)
            StatBlock("+${e.stepsBonusKcal.roundToInt()}", "Passi extra", NutriColors.Accent)
        }
    }
}

@Composable
private fun ConditionsCard(s: DailySummary) {
    val cond = s.profile.conditions
    var showTips by rememberSaveable { mutableStateOf(false) }
    SectionCard(title = "Le tue condizioni") {
        Text(cond.labels().joinToString(" · "), style = MaterialTheme.typography.bodyMedium)
        s.baseTargets.adaptations.forEach {
            Text("• $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (cond.pregnancy.isActive) {
            TextButton(onClick = { showTips = !showTips }) {
                Text(if (showTips) "Nascondi consigli" else if (cond.pregnancy.isPregnant) "Sicurezza alimentare in gravidanza" else "Consigli per l'allattamento")
            }
            if (showTips) {
                val tips = if (cond.pregnancy.isPregnant) PregnancyFoodSafety.tips else PregnancyFoodSafety.breastfeedingTips
                tips.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
            }
        }
        MedicalNotice()
    }
}

/** Diabete: distribuzione dei carboidrati (e zuccheri) nei pasti della giornata. */
@Composable
private fun CarbsPerMealCard(s: DailySummary) {
    val totalCarbs = s.consumed.carbs
    SectionCard(title = "Carboidrati per pasto") {
        MealSlot.entries.forEach { slot ->
            val entries = s.entries[slot].orEmpty()
            if (entries.isNotEmpty()) {
                val carbs = entries.sumOf { it.macros.carbs }
                val sugars = entries.sumOf { it.macros.sugars }
                val share = if (totalCarbs > 0) carbs / totalCarbs else 0.0
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(slot.label, modifier = Modifier.weight(1f))
                    Text(
                        "${carbs.roundToInt()} g" + (if (sugars > 0) " (zuccheri ${sugars.roundToInt()} g)" else ""),
                        style = MaterialTheme.typography.titleSmall,
                        color = if (share > 0.45 && totalCarbs > 60) NutriColors.Surplus else MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
        if (totalCarbs == 0.0) {
            Text("Nessun pasto registrato oggi.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(
            "In evidenza i pasti con quasi metà dei carboidrati del giorno. Quantità e distribuzione vanno concordate con il diabetologo.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun GapCard(s: DailySummary, suggestions: List<GapSuggestion>, onAdd: (GapSuggestion) -> Unit) {
    SectionCard(
        title = "Colma il gap",
        action = { Icon(Icons.Filled.AutoAwesome, null, tint = NutriColors.Accent) },
    ) {
        val gap = s.gap
        when {
            s.consumed.kcal == 0.0 -> Text(
                "Registra i primi pasti: qui troverai combinazioni di alimenti per chiudere i macro mancanti.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            gap.kcal < 60 -> Text(
                if (gap.kcal < -100) "Hai già superato il target calorico: niente suggerimenti per oggi."
                else "Giornata praticamente chiusa. Ottimo lavoro!",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            suggestions.isEmpty() -> Text(
                "Mancano ${gap.kcal.roundToInt()} kcal ma i macro sono già coperti: scegli liberamente.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            else -> {
                Text(
                    "Mancano: P ${gap.protein.coerceAtLeast(0.0).roundToInt()} g · C ${gap.carbs.coerceAtLeast(0.0).roundToInt()} g · " +
                        "G ${gap.fat.coerceAtLeast(0.0).roundToInt()} g · ${gap.kcal.roundToInt()} kcal",
                    style = MaterialTheme.typography.bodyMedium,
                )
                suggestions.forEachIndexed { i, sug ->
                    if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SuggestionRow(sug, onAdd)
                }
            }
        }
    }
}

@Composable
private fun SuggestionRow(s: GapSuggestion, onAdd: (GapSuggestion) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            s.items.forEach { (food, grams) ->
                Text("${grams.roundToInt()} g  ${food.name}", style = MaterialTheme.typography.bodyLarge)
            }
            Text(
                "${s.totals.kcal.roundToInt()} kcal · P ${s.totals.protein.roundToInt()} · C ${s.totals.carbs.roundToInt()} · G ${s.totals.fat.roundToInt()}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        FilledTonalIconButton(onClick = { onAdd(s) }) { Icon(Icons.Filled.Add, "Aggiungi") }
    }
}

@Composable
private fun WaterCard(waterMl: Int, targetMl: Int, glassMl: Int, onAdd: () -> Unit, onRemove: () -> Unit) {
    SectionCard(title = "Acqua", action = { Icon(Icons.Filled.LocalDrink, null, tint = NutriColors.Water) }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("${waterMl.liters()} / ${targetMl.liters()}", style = MaterialTheme.typography.titleLarge)
                Text(
                    "${waterMl / glassMl.coerceAtLeast(1)} bicchieri da $glassMl ml",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onRemove, enabled = waterMl > 0) { Icon(Icons.Filled.Remove, "Togli bicchiere") }
            FilledTonalButton(onClick = onAdd) {
                Icon(Icons.Filled.Add, null)
                Spacer(Modifier.width(4.dp))
                Text("$glassMl ml")
            }
        }
        LinearBar(waterMl.toFloat() / targetMl.coerceAtLeast(1), NutriColors.Water)
    }
}

@Composable
private fun HealthCard(s: DailySummary, status: String?, onSync: () -> Unit) {
    SectionCard(
        title = "Health Connect",
        action = { IconButton(onClick = onSync) { Icon(Icons.Filled.Sync, "Sincronizza") } },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.AutoMirrored.Filled.DirectionsWalk, null, tint = NutriColors.Accent)
            Spacer(Modifier.width(8.dp))
            Text("${s.health?.steps ?: 0} passi", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Text(
                "${(s.health?.activeKcal ?: 0.0).roundToInt()} kcal attive",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            "Bonus passi: +${s.energy.stepsBonusKcal.roundToInt()} kcal (esclusi i ${s.profile.activityLevel.baselineSteps} passi già nel tuo livello di attività e quelli degli allenamenti registrati)",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        status?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

@Composable
private fun WeightCard(
    lastWeight: Double?,
    trendWeight: Double?,
    onAdd: (Double) -> Unit,
    chart: @Composable () -> Unit,
) {
    var showDialog by rememberSaveable { mutableStateOf(false) }
    SectionCard(
        title = "Peso",
        action = { AssistChip(onClick = { showDialog = true }, label = { Text("Registra") }) },
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            StatBlock(lastWeight?.let { "%.1f".format(it) } ?: "–", "Ultima pesata (kg)")
            StatBlock(trendWeight?.let { "%.1f".format(it) } ?: "–", "Trend 7 gg (kg)", NutriColors.Accent)
        }
        chart()
    }
    if (showDialog) {
        WeightDialog(initial = lastWeight, onDismiss = { showDialog = false }, onConfirm = {
            onAdd(it)
            showDialog = false
        })
    }
}

@Composable
fun WeightDialog(initial: Double?, onDismiss: () -> Unit, onConfirm: (Double) -> Unit) {
    var value by remember { mutableStateOf(initial?.let { "%.1f".format(java.util.Locale.US, it) } ?: "") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Peso di oggi") },
        text = {
            Column {
                NumberField(value, { value = it }, "Peso", suffix = "kg")
                Spacer(Modifier.height(4.dp))
                Text(
                    "Pesati al mattino, a digiuno: il trend a 7 giorni filtra le fluttuazioni.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        },
        confirmButton = {
            Button(onClick = { value.toDoubleSafe()?.let(onConfirm) }, enabled = value.toDoubleSafe() != null) { Text("Salva") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annulla") } },
    )
}
