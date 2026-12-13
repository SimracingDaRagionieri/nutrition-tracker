package com.nutritrack.app.health

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.nutritrack.app.ui.theme.NutriTheme

/** Schermata richiesta da Health Connect per spiegare l'uso dei dati. */
class PermissionsRationaleActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            NutriTheme {
                Surface(Modifier.fillMaxSize()) {
                    Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Text("Uso dei dati di Health Connect", style = MaterialTheme.typography.headlineSmall)
                        Text(
                            "NutriTrack legge solo i passi e le calorie attive del giorno per aggiornare il tuo " +
                                "bilancio energetico. I dati restano sul dispositivo, non vengono inviati a nessun " +
                                "server e non vengono scritti in Health Connect.",
                        )
                        Text(
                            "Per evitare doppi conteggi, i passi già compresi nel tuo livello di attività e quelli " +
                                "stimati per gli allenamenti registrati a mano non vengono sommati di nuovo.",
                        )
                        Button(onClick = { finish() }) { Text("Ho capito") }
                    }
                }
            }
        }
    }
}
