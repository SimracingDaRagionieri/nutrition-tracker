package com.nutritrack.app.ui.screens.plan

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.nutritrack.app.domain.engine.MenuMeal
import com.nutritrack.app.domain.model.DayType
import com.nutritrack.app.domain.usecase.DailySummary
import com.nutritrack.app.ui.MainViewModel
import com.nutritrack.app.ui.theme.NutriColors
import com.nutritrack.app.ui.components.SectionCard
import kotlin.math.roundToInt

/** Ricette consigliate per ciò che resta della giornata, con porzioni già su misura. */
@Composable
fun MenuCard(s: DailySummary, menu: List<MenuMeal>, vm: MainViewModel, onShopping: () -> Unit) {
    SectionCard(
        title = "Menù consigliato",
        action = { Icon(Icons.Filled.Restaurant, null, tint = NutriColors.Accent) },
    ) {
        Text(
            intro(s),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        menu.forEach { m ->
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            MenuRow(m, onChange = { vm.changeMenuMeal(m) }, onSave = { vm.saveMenuMeal(m) }, onAdd = { vm.addMenuMeal(m) })
        }
        if (s.reserved.kcal > 0 && s.restKcal < s.menuBudget.kcal - 1) {
            Text(
                "Il pasto fuori occupa quasi tutta la giornata. Non saltare gli altri pasti: resta leggero e accetta qualche caloria in più per oggi.",
                style = MaterialTheme.typography.bodySmall,
                color = NutriColors.Surplus,
            )
        }
        OutlinedButton(onClick = onShopping, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Filled.ShoppingCart, null)
            Text("  Lista della spesa")
        }
    }
}

private fun intro(s: DailySummary): String {
    val rest = s.menuBudget.kcal.roundToInt()
    val out = s.plannedMeals.joinToString(" e ") { it.name.lowercase() }
    return when {
        s.reserved.kcal > 0 -> "Con $out già in conto, ecco come usare circa $rest kcal negli altri pasti."
        s.dayType == DayType.SPORT -> "Giornata di sport: più carboidrati per rendere e recuperare. Restano $rest kcal."
        s.dayType == DayType.SEDENTARY -> "Giornata tranquilla: porzioni più leggere, proteine alte. Restano $rest kcal."
        else -> "Porzioni su misura per le $rest kcal che restano."
    }
}

@Composable
private fun MenuRow(m: MenuMeal, onChange: () -> Unit, onSave: () -> Unit, onAdd: () -> Unit) {
    var open by rememberSaveable(m.slot, m.key) { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().clickable { open = !open }, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            m.slot.label + if (m.mine) " · uno dei tuoi pasti" else "",
            style = MaterialTheme.typography.labelMedium,
            color = NutriColors.Accent,
        )
        Text(m.name, style = MaterialTheme.typography.titleMedium)
        Text(
            m.items.joinToString(", ") { "${it.name.substringBefore(" (")} ${it.grams.roundToInt()} g" },
            style = MaterialTheme.typography.bodySmall,
            maxLines = if (open) Int.MAX_VALUE else 2,
        )
        if (open && m.method != null) Text(m.method, style = MaterialTheme.typography.bodyMedium)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "${m.totals.kcal.roundToInt()} kcal · P ${m.totals.protein.roundToInt()} · C ${m.totals.carbs.roundToInt()} · G ${m.totals.fat.roundToInt()}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            if (!m.mine) IconButton(onClick = onSave) { Icon(Icons.Filled.BookmarkBorder, "Salva ${m.name} tra i tuoi pasti") }
            if (m.nextKey != null) IconButton(onClick = onChange) { Icon(Icons.Filled.Refresh, "Cambia ricetta per ${m.slot.label}") }
            FilledTonalButton(onClick = onAdd) { Text("Aggiungi") }
        }
        if (!open && m.method != null) {
            Text("Tocca per la preparazione", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
