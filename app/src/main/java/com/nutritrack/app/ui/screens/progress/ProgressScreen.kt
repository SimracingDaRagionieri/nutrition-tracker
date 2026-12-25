package com.nutritrack.app.ui.screens.progress

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.nutritrack.app.di.AppContainer
import com.nutritrack.app.domain.engine.WeightForecast
import com.nutritrack.app.domain.engine.WeightForecaster
import com.nutritrack.app.domain.engine.WeightTrend
import com.nutritrack.app.domain.model.EnergyStatus
import com.nutritrack.app.domain.model.UserProfile
import com.nutritrack.app.domain.model.WeightTrendPoint
import com.nutritrack.app.domain.usecase.PeriodReport
import com.nutritrack.app.ui.components.LinearBar
import com.nutritrack.app.ui.components.SectionCard
import com.nutritrack.app.ui.components.StatBlock
import com.nutritrack.app.ui.components.WeightChart
import com.nutritrack.app.ui.navigation.containerViewModel
import com.nutritrack.app.ui.screens.dashboard.WeightDialog
import com.nutritrack.app.ui.screens.dashboard.statusColor
import com.nutritrack.app.ui.theme.NutriColors
import com.nutritrack.app.util.label
import com.nutritrack.app.util.short
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@OptIn(ExperimentalCoroutinesApi::class)
class ProgressViewModel(private val c: AppContainer) : ViewModel() {
    val points: StateFlow<List<WeightTrendPoint>> = c.bodyRepository.observeWeights()
        .map { WeightTrend.movingAverage(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val profile: StateFlow<UserProfile?> = c.profileRepository.observeProfile()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val forecast: StateFlow<WeightForecast?> = combine(
        c.bodyRepository.observeWeights(), c.profileRepository.observeProfile(), c.planRepository.observeHolidays(),
    ) { all, p, holidays ->
        // Le pesate durante una festa (sale, orari) falserebbero la tendenza.
        val w = all.filter { e -> holidays.none { e.date in it } }
        if (p == null || p.conditions.pregnancy.isActive) null else WeightForecaster.forecast(w, p.targetWeightKg)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** 0 = ultimi 7 giorni, 1 = i 7 precedenti, ... */
    private val _weekOffset = MutableStateFlow(0)
    val weekOffset: StateFlow<Int> = _weekOffset.asStateFlow()

    val report: StateFlow<PeriodReport?> = combine(_weekOffset, c.dailySummary(LocalDate.now())) { off, _ -> off }
        .mapLatest { off ->
            val to = LocalDate.now().minusDays(7L * off)
            c.periodReport(to.minusDays(6), to)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun prevWeek() { _weekOffset.value += 1 }
    fun nextWeek() { if (_weekOffset.value > 0) _weekOffset.value -= 1 }

    fun add(kg: Double) = viewModelScope.launch {
        if (kg in 25.0..350.0) c.bodyRepository.addWeight(LocalDate.now(), kg)
    }

    fun delete(date: LocalDate) = viewModelScope.launch { c.bodyRepository.deleteWeight(date) }
}

@Composable
fun ProgressScreen(contentPadding: PaddingValues) {
    val vm = containerViewModel { ProgressViewModel(it) }
    val points by vm.points.collectAsStateWithLifecycle()
    val forecast by vm.forecast.collectAsStateWithLifecycle()
    val profile by vm.profile.collectAsStateWithLifecycle()
    val report by vm.report.collectAsStateWithLifecycle()
    val weekOffset by vm.weekOffset.collectAsStateWithLifecycle()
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
            report?.let { WeeklyCard(it, weekOffset, vm::prevWeek, vm::nextWeek) }
        }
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
                WeightChart(visible, height = 220.dp, forecast = forecast, targetKg = profile?.targetWeightKg)
                ForecastText(forecast, profile)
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

private val dayFmt = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.ITALIAN)

@Composable
private fun ForecastText(f: WeightForecast?, profile: UserProfile?) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    when {
        profile?.conditions?.pregnancy?.isActive == true -> Text(
            "In gravidanza e allattamento non mostro previsioni: l'aumento di peso va seguito con il medico.",
            style = MaterialTheme.typography.bodySmall, color = muted,
        )
        f == null -> Text(
            "Previsione disponibile con almeno 4 pesate distribuite su una settimana.",
            style = MaterialTheme.typography.bodySmall, color = muted,
        )
        else -> Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                "Se continui così: %.1f kg tra %d settimane (%s%.2f kg/settimana)".format(
                    f.projected, f.horizonDays / 7, if (f.weeklyKg > 0) "+" else "", f.weeklyKg,
                ),
                style = MaterialTheme.typography.bodyMedium,
            )
            val target = profile?.targetWeightKg
            if (target != null) {
                Text(
                    f.targetDate?.let { "Obiettivo %.1f kg stimato per il %s".format(target, it.format(dayFmt)) }
                        ?: "Con l'andamento attuale non ti stai avvicinando all'obiettivo di %.1f kg.".format(target),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (f.targetDate != null) NutriColors.Accent else NutriColors.Surplus,
                )
            }
            if (f.weeklyPercent < -1.0) {
                Text(
                    "Stai perdendo più dell'1% del peso a settimana: un ritmo così rapido rischia di farti perdere massa muscolare.",
                    style = MaterialTheme.typography.bodySmall, color = NutriColors.Surplus,
                )
            }
            Text("Stima basata sulle pesate delle ultime 3 settimane.", style = MaterialTheme.typography.labelSmall, color = muted)
        }
    }
}

@Composable
private fun WeeklyCard(r: PeriodReport, offset: Int, onPrev: () -> Unit, onNext: () -> Unit) {
    SectionCard(
        title = null,
        action = null,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onPrev) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Settimana precedente") }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Riepilogo settimanale", style = MaterialTheme.typography.titleMedium)
                Text("${r.from.short()} – ${r.to.short()}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = onNext, enabled = offset > 0) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Settimana successiva") }
        }
        if (r.daysLogged + r.holidayDays == 0) {
            Text("Nessun pasto registrato in questa settimana.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            return@SectionCard
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            StatBlock("${r.daysLogged}/7", "Giorni registrati")
            StatBlock("${r.daysOnTarget}", "In target", NutriColors.OnTarget)
            StatBlock(r.weightChange?.let { (if (it > 0) "+" else "") + "%.1f".format(it) } ?: "–", "Peso (kg)")
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            StatBlock("${r.avgKcal.roundToInt()}", (if (r.holidayDays > 0) "kcal medie (stima) / " else "kcal medie / ") + "${r.avgTargetKcal.roundToInt()}")
            StatBlock(
                if (r.daysLogged == 0) "–" else "${r.avgProtein.roundToInt()} g",
                if (r.daysLogged == 0) "Proteine" else "Proteine / ${r.avgTargetProtein.roundToInt()}", NutriColors.Protein,
            )
            StatBlock("%.1f L".format(r.avgWater / 1000), "Acqua media", NutriColors.Water)
        }
        // Barra per ogni giorno: kcal assunte rispetto al target, colorata per stato.
        r.days.forEach { d ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    d.date.format(DateTimeFormatter.ofPattern("EEE", Locale.ITALIAN)).replaceFirstChar { it.uppercase() },
                    modifier = Modifier.width(44.dp),
                    style = MaterialTheme.typography.labelMedium,
                )
                Column(Modifier.weight(1f)) {
                    LinearBar(
                        if (d.logged) (d.consumed.kcal / d.targetKcal).toFloat() else 0f,
                        if (d.estimated) NutriColors.Carbs else if (d.logged) statusColor(d.status) else MaterialTheme.colorScheme.outline,
                        height = 8.dp,
                    )
                }
                Text(
                    if (d.logged) (if (d.estimated) "~" else "") + "${d.consumed.kcal.roundToInt()}" else "–",
                    modifier = Modifier.width(56.dp),
                    textAlign = TextAlign.End,
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
        if (r.holidayDays > 0) {
            Text(
                (if (r.holidayDays == 1) "1 giorno di festa stimato" else "${r.holidayDays} giorni di festa stimati") + ": fuori dal budget, niente da recuperare.",
                style = MaterialTheme.typography.bodySmall,
                color = NutriColors.Carbs,
            )
        }
        val balance = r.balanceKcal()
        if (abs(balance) >= 50) {
            Text(
                "Budget della settimana: " + if (balance > 0) "${balance.roundToInt()} kcal oltre" else "${abs(balance).roundToInt()} kcal di margine",
                style = MaterialTheme.typography.titleSmall,
                color = if (balance > 0) NutriColors.Surplus else NutriColors.OnTarget,
            )
        }
        val deficitDays = r.days.count { it.logged && !it.estimated && it.status == EnergyStatus.DEFICIT }
        val surplusDays = r.days.count { it.logged && !it.estimated && it.status == EnergyStatus.SURPLUS }
        Text(
            buildString {
                append("Sotto target $deficitDays gg · sopra $surplusDays gg")
                if (r.totalExercise > 0) append(" · sport +${r.totalExercise.roundToInt()} kcal")
                val net = (r.avgKcal - r.avgTargetKcal)
                if (abs(net) > 50) append(" · media ${if (net > 0) "+" else ""}${net.roundToInt()} kcal/giorno rispetto al target")
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
