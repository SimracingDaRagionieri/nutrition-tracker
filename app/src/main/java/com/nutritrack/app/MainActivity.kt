package com.nutritrack.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf
import com.nutritrack.app.domain.model.MealSlot
import com.nutritrack.app.ui.navigation.NutriNavHost
import com.nutritrack.app.ui.theme.NutriTheme

class MainActivity : ComponentActivity() {

    /** Fascia aperta da una notifica (porta direttamente all'inserimento del pasto). */
    private val pendingSlot = mutableStateOf<MealSlot?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        handleIntent(intent)
        setContent {
            NutriTheme {
                NutriNavHost(
                    container = (application as NutriApp).container,
                    pendingSlot = pendingSlot.value,
                    onPendingSlotConsumed = { pendingSlot.value = null },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        val name = intent?.getStringExtra(EXTRA_OPEN_SLOT) ?: return
        pendingSlot.value = MealSlot.entries.firstOrNull { it.name == name }
        intent.removeExtra(EXTRA_OPEN_SLOT)
    }

    companion object {
        const val EXTRA_OPEN_SLOT = "open_slot"
    }
}
