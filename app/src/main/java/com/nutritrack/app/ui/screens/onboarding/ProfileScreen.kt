package com.nutritrack.app.ui.screens.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nutritrack.app.domain.model.ActivityLevel
import com.nutritrack.app.domain.model.Allergen
import com.nutritrack.app.domain.model.DiabetesType
import com.nutritrack.app.domain.model.PregnancyStatus
import com.nutritrack.app.domain.model.Goal
import com.nutritrack.app.domain.model.Sex
import com.nutritrack.app.ui.components.ChipSelector
import com.nutritrack.app.ui.components.MedicalNotice
import com.nutritrack.app.ui.components.MultiChipSelector
import com.nutritrack.app.ui.components.NumberField
import com.nutritrack.app.ui.components.SectionCard
import com.nutritrack.app.ui.components.StatBlock
import com.nutritrack.app.ui.navigation.containerViewModel
import com.nutritrack.app.ui.theme.NutriColors
import kotlin.math.roundToInt

/** Onboarding (primo avvio) e modifica del profilo. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(onDone: () -> Unit, onBack: (() -> Unit)?) {
    val vm = containerViewModel { ProfileViewModel(it) }
    val form by vm.form.collectAsStateWithLifecycle()
    if (!form.loaded) return
    val preview = vm.preview()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (form.isNew) "Benvenuto in NutriTrack" else "Profilo") },
                navigationIcon = {
                    if (onBack != null) {
                        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Indietro") }
                    }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (form.isNew) {
                Text(
                    "Inserisci i tuoi dati: calcolo metabolismo basale, fabbisogno giornaliero e macro. " +
                        "Potrai modificare tutto in seguito.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            SectionCard(title = "Dati personali") {
                ChipSelector(Sex.entries, form.sex, { it.label }) { s -> vm.update { it.copy(sex = s) } }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    NumberField(form.age, { v -> vm.update { it.copy(age = v) } }, "Età", Modifier.weight(1f), "anni", decimal = false)
                    NumberField(form.height, { v -> vm.update { it.copy(height = v) } }, "Altezza", Modifier.weight(1f), "cm")
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    NumberField(form.weight, { v -> vm.update { it.copy(weight = v) } }, "Peso", Modifier.weight(1f), "kg")
                    NumberField(
                        form.bodyFat, { v -> vm.update { it.copy(bodyFat = v) } }, "Massa grassa", Modifier.weight(1f), "%",
                        supportingText = "Opzionale",
                    )
                }
                Text(
                    if (form.bodyFat.isBlank()) "Formula: Mifflin-St Jeor" else "Formula: Katch-McArdle (usa la massa magra)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            SectionCard(title = "Attività quotidiana (senza sport)") {
                ActivityLevel.entries.forEach { level ->
                    RadioRow(
                        selected = form.activityLevel == level,
                        title = level.label,
                        subtitle = level.description,
                        onClick = { vm.update { it.copy(activityLevel = level) } },
                    )
                }
                Text(
                    "Gli allenamenti si registrano a parte ogni giorno e si sommano al target.",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            SectionCard(title = "Obiettivo") {
                Goal.entries.forEach { goal ->
                    RadioRow(
                        selected = form.goal == goal,
                        title = goal.label,
                        subtitle = goal.description,
                        onClick = { vm.setGoal(goal) },
                    )
                }
                if (form.goal.adjustments.size > 1) {
                    Text("Intensità", style = MaterialTheme.typography.labelLarge)
                    ChipSelector(form.goal.adjustments, form.adjustment, { (if (it > 0) "+" else "") + "$it kcal" }) { a ->
                        vm.update { it.copy(adjustment = a) }
                    }
                }
            }

            SectionCard(title = "Peso obiettivo") {
                NumberField(
                    form.targetWeight, { v -> vm.update { it.copy(targetWeight = v) } }, "Peso obiettivo", Modifier.fillMaxWidth(), "kg",
                    supportingText = "Opzionale: serve per stimare quando lo raggiungerai",
                )
            }

            ConditionsSection(form, vm)

            if (preview != null) {
                SectionCard(title = "Il tuo fabbisogno") {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        StatBlock(preview.bmr.roundToInt().toString(), "BMR")
                        StatBlock(preview.tdee.roundToInt().toString(), "TDEE")
                        StatBlock(preview.kcal.toString(), "Target kcal", NutriColors.Accent)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        StatBlock("${preview.proteinG} g", "Proteine", NutriColors.Protein)
                        StatBlock("${preview.carbsG} g", "Carboidrati", NutriColors.Carbs)
                        StatBlock("${preview.fatG} g", "Grassi", NutriColors.Fat)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        StatBlock("${preview.fiberG} g", "Fibre", NutriColors.Fiber)
                        StatBlock("%.1f L".format(preview.waterMl / 1000.0), "Acqua", NutriColors.Water)
                    }
                    preview.adaptations.forEach {
                        Text("• $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (preview.clampedToFloor) {
                        Text(
                            "Il target è stato alzato al minimo di sicurezza (non sotto il metabolismo basale).",
                            color = NutriColors.Surplus,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    if (!form.overrides.isEmpty) {
                        Text(
                            "Alcuni valori sono impostati manualmente (Impostazioni › Target).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                form.errors.forEach { Text("• $it", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }

            Button(onClick = { vm.save(onDone) }, enabled = preview != null, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                Text(if (form.isNew) "Inizia" else "Salva")
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun ConditionsSection(form: ProfileForm, vm: ProfileViewModel) {
    val c = form.conditions
    SectionCard(title = "Condizioni particolari") {
        MedicalNotice()
        if (form.sex == Sex.FEMALE) {
            Text("Gravidanza / allattamento", style = MaterialTheme.typography.labelLarge)
            ChipSelector(PregnancyStatus.entries, c.pregnancy, { it.label }) { p -> vm.updateConditions { it.copy(pregnancy = p) } }
            if (c.pregnancy.isActive) {
                Text(
                    "L'obiettivo di dimagrimento viene sospeso: niente deficit calorico.",
                    style = MaterialTheme.typography.bodySmall,
                    color = NutriColors.Surplus,
                )
            }
        }
        Text("Diabete", style = MaterialTheme.typography.labelLarge)
        ChipSelector(DiabetesType.entries, c.diabetes, { it.label }) { d -> vm.updateConditions { it.copy(diabetes = d) } }
        SwitchRow("Ipertensione", "Limite di sale 5 g/giorno", c.hypertension) { v -> vm.updateConditions { it.copy(hypertension = v) } }
        SwitchRow("Malattia renale", "Sale e proteine limitati", c.kidneyDisease) { v -> vm.updateConditions { it.copy(kidneyDisease = v) } }
        Text("Allergie e intolleranze", style = MaterialTheme.typography.labelLarge)
        MultiChipSelector(Allergen.entries, c.allergens, { it.label }) { a ->
            vm.updateConditions { it.copy(allergens = if (a in it.allergens) it.allergens - a else it.allergens + a) }
        }
        if (c.allergens.isNotEmpty()) {
            Text(
                "Ti avviso quando un alimento le contiene e le escludo dai suggerimenti.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SwitchRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun RadioRow(selected: Boolean, title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .selectable(selected = selected, onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
