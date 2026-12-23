package com.nutritrack.app.ui.screens.settings

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nutritrack.app.domain.engine.NutritionCalculator
import com.nutritrack.app.domain.engine.WeeklyBudget
import com.nutritrack.app.domain.model.AppSettings
import com.nutritrack.app.domain.model.MealReminder
import com.nutritrack.app.domain.model.TargetOverrides
import com.nutritrack.app.domain.model.UserProfile
import com.nutritrack.app.ui.MainViewModel
import com.nutritrack.app.ui.components.ChipSelector
import com.nutritrack.app.ui.components.MEDICAL_NOTICE_FULL
import com.nutritrack.app.ui.components.UpdateBanner
import com.nutritrack.app.ui.components.NumberField
import com.nutritrack.app.ui.components.SectionCard
import com.nutritrack.app.ui.navigation.containerViewModel
import com.nutritrack.app.ui.theme.NutriColors
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(mainVm: MainViewModel, contentPadding: PaddingValues, onEditProfile: () -> Unit) {
    val vm = containerViewModel { SettingsViewModel(it) }
    val profile by vm.profile.collectAsStateWithLifecycle()
    val reminders by vm.reminders.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val update by mainVm.update.collectAsStateWithLifecycle()

    fun notificationsGranted() = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    var notifGranted by remember { mutableStateOf(notificationsGranted()) }
    var exactGranted by remember { mutableStateOf(vm.canScheduleExact()) }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { notifGranted = it }

    // Aggiorna lo stato dei permessi quando si torna dalle impostazioni di sistema.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, e ->
            if (e == Lifecycle.Event.ON_RESUME) {
                notifGranted = notificationsGranted()
                val nowExact = vm.canScheduleExact()
                if (nowExact && !exactGranted) vm.rescheduleAll()
                exactGranted = nowExact
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    var editingReminder by remember { mutableStateOf<MealReminder?>(null) }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp, end = 16.dp,
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 16.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { Text("Impostazioni", style = MaterialTheme.typography.headlineSmall) }

        profile?.let { p ->
            item {
                SectionCard(title = "Profilo") {
                    Text(
                        "${p.sex.label}, ${p.age} anni · ${p.heightCm.roundToInt()} cm · %.1f kg".format(p.weightKg) +
                            (p.bodyFatPct?.let { " · BF %.0f%%".format(it) } ?: ""),
                    )
                    Text("${p.activityLevel.label} · ${p.goal.label} (${if (p.goalAdjustmentKcal > 0) "+" else ""}${p.goalAdjustmentKcal} kcal)")
                    val cond = p.conditions.labels()
                    if (cond.isNotEmpty()) {
                        Text(cond.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = NutriColors.Surplus)
                    }
                    OutlinedButton(onClick = onEditProfile) { Text("Modifica profilo, obiettivo e condizioni") }
                }
            }
            item { TargetsCard(p, onSave = vm::saveOverrides) }
        }

        item {
            SectionCard(title = "Permessi notifiche") {
                PermissionRow(
                    title = "Notifiche",
                    granted = notifGranted,
                    onRequest = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    },
                )
                PermissionRow(
                    title = "Sveglie esatte (promemoria puntuali)",
                    granted = exactGranted,
                    onRequest = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            runCatching {
                                context.startActivity(
                                    Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}")),
                                )
                            }
                        }
                    },
                )
            }
        }

        item {
            SectionCard(title = "Promemoria pasti") {
                Text(
                    "Se hai già registrato il pasto di quella fascia, il promemoria viene silenziato automaticamente.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                reminders.forEachIndexed { i, r ->
                    if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(r.slot.label, modifier = Modifier.weight(1f))
                        TextButton(onClick = { editingReminder = r }) { Text("%02d:%02d".format(r.hour, r.minute)) }
                        Switch(checked = r.enabled, onCheckedChange = { vm.updateReminder(r.copy(enabled = it)) })
                    }
                }
            }
        }

        item { PlanSettingsCard(settings, profile, onChange = vm::updateSettings) }

        item { WaterSettingsCard(settings, onChange = vm::updateSettings) }

        item {
            val exporting by vm.exporting.collectAsStateWithLifecycle()
            var exportError by remember { mutableStateOf(false) }
            SectionCard(title = "Esporta per medico o nutrizionista") {
                Text(
                    "Crea un riepilogo leggibile e i file CSV (pasti, totali giornalieri, peso, attività) da inviare via email, WhatsApp o Drive.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf<Pair<Int?, String>>(30 to "30 giorni", 90 to "90 giorni", null to "Tutto").forEach { (d, l) ->
                        OutlinedButton(enabled = !exporting, onClick = {
                            vm.export(d) { intent ->
                                exportError = intent == null
                                intent?.let { runCatching { context.startActivity(Intent.createChooser(it, "Condividi dati NutriTrack")) } }
                            }
                        }) { Text(l) }
                    }
                }
                if (exporting) Text("Preparo i file…", style = MaterialTheme.typography.bodySmall)
                if (exportError) Text("Esportazione non riuscita", color = NutriColors.Danger, style = MaterialTheme.typography.bodySmall)
            }
        }

        item {
            SectionCard(title = "Avvertenze") {
                Text(MEDICAL_NOTICE_FULL, style = MaterialTheme.typography.bodySmall)
            }
        }

        item {
            SectionCard(title = "App") {
                Text("Versione installata ${mainVm.installedVersion}")
                OutlinedButton(onClick = { mainVm.checkForUpdates(manual = true) }) { Text("Controlla aggiornamenti") }
            }
        }
        item { UpdateBanner(update, mainVm, showStatusWhenIdle = true) }
    }

    editingReminder?.let { r ->
        TimeDialog(r.hour, r.minute, onDismiss = { editingReminder = null }) { h, m ->
            vm.updateReminder(r.copy(hour = h, minute = m, enabled = true))
            editingReminder = null
        }
    }
}

@Composable
private fun PermissionRow(title: String, granted: Boolean, onRequest: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title)
            Text(
                if (granted) "Concesso" else "Non concesso",
                color = if (granted) NutriColors.Accent else NutriColors.Surplus,
                style = MaterialTheme.typography.labelMedium,
            )
        }
        if (!granted) Button(onClick = onRequest) { Text("Concedi") }
    }
}

@Composable
private fun TargetsCard(profile: UserProfile, onSave: (TargetOverrides) -> Unit) {
    val auto = NutritionCalculator.computeTargets(profile.copy(overrides = TargetOverrides()))
    val o = profile.overrides
    var kcal by remember(o) { mutableStateOf(o.kcal?.toString() ?: "") }
    var protein by remember(o) { mutableStateOf(o.proteinG?.toString() ?: "") }
    var carbs by remember(o) { mutableStateOf(o.carbsG?.toString() ?: "") }
    var fat by remember(o) { mutableStateOf(o.fatG?.toString() ?: "") }
    var fiber by remember(o) { mutableStateOf(o.fiberG?.toString() ?: "") }
    var water by remember(o) { mutableStateOf(o.waterMl?.toString() ?: "") }

    SectionCard(title = "Target giornalieri") {
        Text(
            "BMR ${auto.bmr.roundToInt()} kcal (${if (auto.usedKatchMcArdle) "Katch-McArdle" else "Mifflin-St Jeor"}) · " +
                "TDEE ${auto.tdee.roundToInt()} kcal",
            style = MaterialTheme.typography.bodyMedium,
        )
        Text(
            "Lascia vuoto per usare il valore calcolato. Se imposti solo le kcal, i carboidrati si adattano.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            NumberField(kcal, { kcal = it.filter(Char::isDigit) }, "Kcal", Modifier.weight(1f), decimal = false, supportingText = "auto ${auto.kcal}")
            NumberField(protein, { protein = it.filter(Char::isDigit) }, "Proteine", Modifier.weight(1f), "g", false, "auto ${auto.proteinG}")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            NumberField(carbs, { carbs = it.filter(Char::isDigit) }, "Carboidrati", Modifier.weight(1f), "g", false, "auto ${auto.carbsG}")
            NumberField(fat, { fat = it.filter(Char::isDigit) }, "Grassi", Modifier.weight(1f), "g", false, "auto ${auto.fatG}")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            NumberField(fiber, { fiber = it.filter(Char::isDigit) }, "Fibre", Modifier.weight(1f), "g", false, "auto ${auto.fiberG}")
            NumberField(water, { water = it.filter(Char::isDigit) }, "Acqua", Modifier.weight(1f), "ml", false, "auto ${auto.waterMl}")
        }
        val p = protein.toIntOrNull()
        val c = carbs.toIntOrNull()
        val f = fat.toIntOrNull()
        val k = kcal.toIntOrNull()
        if (p != null && c != null && f != null) {
            val fromMacros = p * 4 + c * 4 + f * 9
            Text(
                "Kcal dai macro impostati: $fromMacros" + (k?.let { " (target $it)" } ?: ""),
                style = MaterialTheme.typography.labelMedium,
                color = if (k != null && kotlin.math.abs(fromMacros - k) > 100) NutriColors.Surplus else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                onSave(
                    TargetOverrides(
                        kcal = kcal.toIntOrNull()?.takeIf { it in 800..8000 },
                        proteinG = protein.toIntOrNull(),
                        carbsG = carbs.toIntOrNull(),
                        fatG = fat.toIntOrNull(),
                        fiberG = fiber.toIntOrNull(),
                        waterMl = water.toIntOrNull()?.takeIf { it >= 500 },
                    ),
                )
            }) { Text("Salva") }
            OutlinedButton(onClick = { onSave(TargetOverrides()) }, enabled = !o.isEmpty) { Text("Ripristina automatici") }
        }
    }
}

@Composable
private fun PlanSettingsCard(s: AppSettings, profile: UserProfile?, onChange: (AppSettings) -> Unit) {
    var editTime by remember { mutableStateOf(false) }
    SectionCard(title = "Piano e budget") {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("\"Domani che giornata è?\"")
                Text(
                    "Una domanda la sera, rispondi dalla notifica",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            TextButton(onClick = { editTime = true }) { Text("%02d:%02d".format(s.eveningHour, s.eveningMinute)) }
            Switch(checked = s.eveningEnabled, onCheckedChange = { onChange(s.copy(eveningEnabled = it)) })
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        val allowed = profile == null || WeeklyBudget.applies(profile)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Budget settimanale")
                Text(
                    if (allowed) {
                        "Se un giorno sfori, recuperi un po' alla volta nei ${WeeklyBudget.SPREAD_DAYS} giorni dopo: " +
                            "mai più di ${WeeklyBudget.MAX_CUT_KCAL.roundToInt()} kcal al giorno e mai sotto il minimo di sicurezza"
                    } else {
                        "Non attivo con gravidanza, allattamento, diabete o obiettivo di aumento: l'obiettivo resta sempre pieno"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = s.weeklyBudgetEnabled && allowed, enabled = allowed,
                onCheckedChange = { onChange(s.copy(weeklyBudgetEnabled = it)) },
            )
        }
    }
    if (editTime) {
        TimeDialog(s.eveningHour, s.eveningMinute, onDismiss = { editTime = false }) { h, m ->
            onChange(s.copy(eveningHour = h, eveningMinute = m, eveningEnabled = true))
            editTime = false
        }
    }
}

@Composable
private fun WaterSettingsCard(s: AppSettings, onChange: (AppSettings) -> Unit) {
    SectionCard(title = "Acqua") {
        Text("Bicchiere", style = MaterialTheme.typography.labelLarge)
        ChipSelector(listOf(100, 150, 200, 250, 330, 500), s.glassMl, { "$it ml" }) { onChange(s.copy(glassMl = it)) }
        Text(
            "È la quantità proposta dal promemoria e dal widget. Dalla schermata Oggi puoi registrare qualsiasi quantità, anche un sorso.",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Promemoria per bere")
                Text(
                    "Solo se sei indietro rispetto alla tabella di marcia",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(checked = s.waterRemindersEnabled, onCheckedChange = { onChange(s.copy(waterRemindersEnabled = it)) })
        }
        if (s.waterRemindersEnabled) {
            Text("Ogni", style = MaterialTheme.typography.labelLarge)
            ChipSelector(listOf(30, 60, 90, 120), s.waterIntervalMin, { if (it < 60) "$it min" else "${it / 60.0} h".replace(".0", "") }) {
                onChange(s.copy(waterIntervalMin = it))
            }
            Text("Dalle ore", style = MaterialTheme.typography.labelLarge)
            ChipSelector((6..12).toList(), s.waterStartHour, { "$it:00" }) { onChange(s.copy(waterStartHour = it)) }
            Text("Fino alle ore", style = MaterialTheme.typography.labelLarge)
            ChipSelector((18..23).toList(), s.waterEndHour, { "$it:00" }) { onChange(s.copy(waterEndHour = it)) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeDialog(hour: Int, minute: Int, onDismiss: () -> Unit, onConfirm: (Int, Int) -> Unit) {
    val state = rememberTimePickerState(initialHour = hour, initialMinute = minute, is24Hour = true)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Orario promemoria") },
        text = { TimePicker(state = state) },
        confirmButton = { Button(onClick = { onConfirm(state.hour, state.minute) }) { Text("OK") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annulla") } },
    )
}

