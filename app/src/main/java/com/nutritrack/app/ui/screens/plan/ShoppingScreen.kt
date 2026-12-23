package com.nutritrack.app.ui.screens.plan

import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nutritrack.app.domain.engine.ShoppingList
import com.nutritrack.app.domain.model.Aisle
import com.nutritrack.app.domain.model.ShoppingItem
import com.nutritrack.app.ui.components.SectionCard
import com.nutritrack.app.ui.navigation.containerViewModel

/** Ingredienti del menù consigliato dei prossimi giorni, divisi per reparto. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShoppingScreen(onBack: () -> Unit) {
    val vm = containerViewModel { ShoppingViewModel(it) }
    val loaded by vm.items.collectAsStateWithLifecycle()
    val building by vm.building.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var custom by rememberSaveable { mutableStateOf("") }
    val items = loaded.orEmpty()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Lista della spesa") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Indietro") } },
                actions = {
                    IconButton(
                        onClick = {
                            val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, shareText(items))
                            runCatching { context.startActivity(Intent.createChooser(send, "Condividi la lista")) }
                        },
                        enabled = items.any { !it.checked },
                    ) { Icon(Icons.Filled.Share, "Condividi") }
                },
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
                SectionCard(title = if (items.none { !it.custom }) "Per quanti giorni?" else "Rifai la lista per") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(1 to "Oggi", 3 to "3 giorni", 7 to "7 giorni").forEach { (d, l) ->
                            FilledTonalButton(onClick = { vm.build(d) }, enabled = !building) { Text(l) }
                        }
                    }
                    Text(
                        "Uso il menù consigliato di quei giorni, senza i pasti fuori. Le ricette restano fissate, così menù e spesa coincidono.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Aisle.entries.forEach { aisle ->
                val group = items.filter { it.aisle == aisle }
                if (group.isNotEmpty()) {
                    item(key = aisle.name) {
                        SectionCard(title = aisle.label) {
                            group.forEach { i -> ItemRow(i) { vm.check(i, it) } }
                        }
                    }
                }
            }
            item(key = "custom") {
                SectionCard(title = "Aggiungi altro") {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            custom, { custom = it }, singleLine = true, label = { Text("Es. caffè") }, modifier = Modifier.weight(1f),
                        )
                        IconButton(
                            onClick = {
                                vm.add(custom)
                                custom = ""
                            },
                            enabled = custom.isNotBlank(),
                        ) { Icon(Icons.Filled.Add, "Aggiungi alla lista") }
                    }
                }
            }
            if (items.any { it.checked }) {
                item(key = "clear") {
                    TextButton(onClick = { vm.deleteChecked() }, modifier = Modifier.fillMaxWidth()) { Text("Togli gli articoli già presi") }
                }
            }
        }
    }
}

private val ShoppingItem.aisle: Aisle get() = if (custom) Aisle.OTHER else ShoppingList.aisle(name)

@Composable
private fun ItemRow(i: ShoppingItem, onCheck: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { onCheck(!i.checked) }, verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = i.checked, onCheckedChange = onCheck)
        Text(
            i.name.substringBefore(" ("),
            modifier = Modifier.weight(1f),
            textDecoration = if (i.checked) TextDecoration.LineThrough else null,
            color = if (i.checked) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
        )
        Text(ShoppingList.quantity(i.name, i.grams), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun shareText(items: List<ShoppingItem>): String = Aisle.entries.mapNotNull { a ->
    items.filter { it.aisle == a && !it.checked }.takeIf { it.isNotEmpty() }?.joinToString("\n", "${a.label}\n") {
        "- " + "${it.name.substringBefore(" (")} ${ShoppingList.quantity(it.name, it.grams)}".trim()
    }
}.joinToString("\n\n")
