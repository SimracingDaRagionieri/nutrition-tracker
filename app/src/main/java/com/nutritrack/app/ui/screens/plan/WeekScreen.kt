package com.nutritrack.app.ui.screens.plan

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nutritrack.app.domain.engine.DayPlanner
import com.nutritrack.app.domain.model.DayType
import com.nutritrack.app.domain.model.WeekDay
import com.nutritrack.app.domain.model.WeekMeal
import com.nutritrack.app.ui.MainViewModel
import com.nutritrack.app.ui.ProfileState
import com.nutritrack.app.ui.components.ChipSelector
import com.nutritrack.app.ui.components.SectionCard
import com.nutritrack.app.ui.navigation.containerViewModel
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

/** Settimana tipo: si imposta una volta, poi ogni giorno parte già pronto. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeekScreen(mainVm: MainViewModel, onBack: () -> Unit) {
    val vm = containerViewModel { WeekViewModel(it) }
    val week by vm.week.collectAsStateWithLifecycle()
    val holidays by mainVm.holidays.collectAsStateWithLifecycle()
    val usage by mainVm.usage.collectAsStateWithLifecycle()
    val profileState by mainVm.profileState.collectAsStateWithLifecycle()
    val profile = (profileState as? ProfileState.Ready)?.profile ?: return
    var sportFor by remember { mutableStateOf<WeekDay?>(null) }
    var mealFor by remember { mutableStateOf<WeekDay?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settimana tipo") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Indietro") } },
            )
        },
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 8.dp, bottom = padding.calculateBottomPadding() + 16.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Text(
                    "Imposta com'è di solito la tua settimana: da oggi in poi ogni giorno parte così. " +
                        "I giorni che cambi a mano nella schermata Oggi restano come li hai messi.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            item(key = "holidays") { HolidaysCard(holidays, mainVm) }
            items(week, key = { it.day.value }) { d ->
                SectionCard(title = d.day.getDisplayName(TextStyle.FULL, Locale.ITALIAN).replaceFirstChar { it.uppercase() }) {
                    ChipSelector(DayType.entries, d.type, { it.label }) { t ->
                        if (t == DayType.SPORT) sportFor = d else vm.save(d.copy(type = t, sport = null))
                    }
                    d.sport?.let { sp ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "${sp.type.label}, ${sp.durationMin} min: +${DayPlanner.sportKcal(sp, profile.weightKg).roundToInt()} kcal",
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(onClick = { sportFor = d }) { Icon(Icons.Filled.Edit, "Modifica allenamento") }
                        }
                    }
                    d.meals.forEachIndexed { i, m ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(m.kind.label)
                                Text(
                                    "${m.slot.label}, circa ${m.macros.kcal.roundToInt()} kcal",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(onClick = { vm.save(d.copy(meals = d.meals.filterIndexed { j, _ -> j != i })) }) {
                                Icon(Icons.Filled.Delete, "Togli ${m.kind.label}")
                            }
                        }
                    }
                    TextButton(onClick = { mealFor = d }) { Text("Aggiungi un pasto fuori fisso") }
                }
            }
        }
    }

    sportFor?.let { d ->
        SportDialog(initial = d.sport, usage = usage, weightKg = profile.weightKg, onDismiss = { sportFor = null }) {
            vm.save(d.copy(type = DayType.SPORT, sport = it))
            sportFor = null
        }
    }
    mealFor?.let { d ->
        EatingOutDialog(
            date = null, usage = usage, conditions = profile.conditions, editing = null, onDismiss = { mealFor = null },
            onConfirm = { kind, slot, macros, _ ->
                vm.save(d.copy(meals = d.meals + WeekMeal(slot, kind, macros)))
                mealFor = null
            },
        )
    }
}
