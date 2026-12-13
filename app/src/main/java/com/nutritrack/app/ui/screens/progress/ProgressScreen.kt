package com.nutritrack.app.ui.screens.progress

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.nutritrack.app.di.AppContainer
import com.nutritrack.app.domain.engine.WeightTrend
import com.nutritrack.app.domain.model.WeightTrendPoint
import com.nutritrack.app.ui.components.SectionCard
import com.nutritrack.app.ui.components.StatBlock
import com.nutritrack.app.ui.components.WeightChart
import com.nutritrack.app.ui.navigation.containerViewModel
import com.nutritrack.app.ui.screens.dashboard.WeightDialog
import com.nutritrack.app.ui.theme.NutriColors
import com.nutritrack.app.util.label
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

class ProgressViewModel(private val c: AppContainer) : ViewModel() {
    val points: StateFlow<List<WeightTrendPoint>> = c.bodyRepository.observeWeights()
        .map { WeightTrend.movingAverage(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun add(kg: Double) = viewModelScope.launch {
        if (kg in 25.0..350.0) c.bodyRepository.addWeight(LocalDate.now(), kg)
    }

    fun delete(date: LocalDate) = viewModelScope.launch { c.bodyRepository.deleteWeight(date) }
}

@Composable
fun ProgressScreen(contentPadding: PaddingValues) {
    val vm = containerViewModel { ProgressViewModel(it) }
    val points by vm.points.collectAsStateWithLifecycle()
    var rangeDays by rememberSaveable { mutableIntStateOf(30) }
    var showDialog by rememberSaveable { mutableStateOf(false) }

    val from = LocalDate.now().minusDays(rangeDays.toLong() - 1)
    val visible = if (rangeDays == 0) points else points.filter { !it.date.isBefore(from) }
    val rate = WeightTrend.weeklyRate(points)

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp, end = 16.dp,
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 16.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { Text("Progressi", style = MaterialTheme.typography.headlineSmall) }
        item {
            SectionCard(title = "Peso e trend") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    StatBlock(points.lastOrNull()?.let { "%.1f".format(it.weightKg) } ?: "–", "Ultimo (kg)")
                    StatBlock(points.lastOrNull()?.let { "%.1f".format(it.movingAverage) } ?: "–", "Media 7 gg", NutriColors.Accent)
                    StatBlock(
                        rate?.let { (if (it > 0) "+" else "") + "%.2f".format(it) } ?: "–",
                        "kg/settimana",
                        when {
                            rate == null -> MaterialTheme.colorScheme.onSurface
                            rate < 0 -> NutriColors.Deficit
                            else -> NutriColors.Surplus
                        },
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(14 to "14 gg", 30 to "30 gg", 90 to "90 gg", 0 to "Tutto").forEach { (d, l) ->
                        FilterChip(selected = rangeDays == d, onClick = { rangeDays = d }, label = { Text(l) })
                    }
                }
                WeightChart(visible, height = 220.dp)
                Button(onClick = { showDialog = true }, modifier = Modifier.fillMaxWidth()) { Text("Registra peso di oggi") }
            }
        }
        item { Text("Storico", style = MaterialTheme.typography.titleMedium) }
        items(points.reversed(), key = { it.date.toEpochDay() }) { p ->
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(p.date.label(), style = MaterialTheme.typography.bodyLarge)
                    Text(
                        "media 7 gg: %.1f kg".format(p.movingAverage),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text("%.1f kg".format(p.weightKg), style = MaterialTheme.typography.titleMedium)
                IconButton(onClick = { vm.delete(p.date) }) { Icon(Icons.Filled.Delete, "Elimina") }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }

    if (showDialog) {
        WeightDialog(
            initial = points.lastOrNull()?.weightKg,
            onDismiss = { showDialog = false },
            onConfirm = {
                vm.add(it)
                showDialog = false
            },
        )
    }
}
