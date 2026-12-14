package com.nutritrack.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.nutritrack.app.ui.MainViewModel
import com.nutritrack.app.ui.UpdateState
import com.nutritrack.app.ui.theme.NutriColors
import kotlin.math.roundToInt

/** Banner aggiornamento: Disponibile → Download con avanzamento → Installa. */
@Composable
fun UpdateBanner(state: UpdateState, vm: MainViewModel, showStatusWhenIdle: Boolean = false) {
    val context = LocalContext.current
    fun install(s: UpdateState.Ready) {
        val intent = if (vm.canInstallPackages()) vm.installIntent(s.version) else vm.unknownSourcesIntent()
        runCatching { context.startActivity(intent) }
    }
    when (state) {
        is UpdateState.Available -> SectionCard(
            title = "Nuova versione ${state.version.versionName}",
            action = { Icon(Icons.Filled.SystemUpdate, null, tint = NutriColors.Accent) },
        ) {
            state.version.notes?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            Text("I tuoi dati restano dove sono.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Button(onClick = vm::downloadUpdate, modifier = Modifier.fillMaxWidth()) { Text("Scarica aggiornamento") }
        }
        is UpdateState.Downloading -> SectionCard(title = "Download ${state.version.versionName}…") {
            LinearProgressIndicator(progress = { state.progress }, modifier = Modifier.fillMaxWidth())
            Text("${(state.progress * 100).roundToInt()}% · puoi continuare a usare l'app", style = MaterialTheme.typography.bodySmall)
        }
        is UpdateState.Ready -> SectionCard(
            title = "Aggiornamento pronto",
            action = { Icon(Icons.Filled.SystemUpdate, null, tint = NutriColors.Accent) },
        ) {
            Text(
                if (vm.canInstallPackages()) "Versione ${state.version.versionName} scaricata."
                else "Consenti a NutriTrack di installare app (una volta sola), poi torna qui e premi di nuovo Installa.",
                style = MaterialTheme.typography.bodySmall,
            )
            Button(onClick = { install(state) }, modifier = Modifier.fillMaxWidth()) { Text("Installa") }
        }
        is UpdateState.Failed -> SectionCard(title = "Aggiornamento") {
            Text(state.message, color = NutriColors.Surplus, style = MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { if (state.version != null) vm.downloadUpdate() else vm.checkForUpdates(manual = true) }) {
                    Text("Riprova")
                }
            }
        }
        UpdateState.Checking -> if (showStatusWhenIdle) Text("Controllo aggiornamenti…", style = MaterialTheme.typography.bodySmall)
        UpdateState.UpToDate -> if (showStatusWhenIdle) Text("Hai l'ultima versione.", style = MaterialTheme.typography.bodySmall, color = NutriColors.Accent)
        UpdateState.Idle -> Unit
    }
}
