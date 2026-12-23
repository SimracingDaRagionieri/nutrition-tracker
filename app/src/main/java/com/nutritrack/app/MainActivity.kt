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
import java.time.LocalDate

class MainActivity : ComponentActivity() {

    /** Fascia aperta da una notifica (porta direttamente all'inserimento del pasto). */
    private val pendingSlot = mutableStateOf<MealSlot?>(null)

    /** Giorno aperto dal promemoria serale. */
    private val pendingDay = mutableStateOf<LocalDate?>(null)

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
                    pendingDay = pendingDay.value,
                    onPendingDayConsumed = { pendingDay.value = null },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent?.hasExtra(EXTRA_OPEN_DAY) == true) {
            pendingDay.value = LocalDate.ofEpochDay(intent.getLongExtra(EXTRA_OPEN_DAY, 0L))
            intent.removeExtra(EXTRA_OPEN_DAY)
        }
        val name = intent?.getStringExtra(EXTRA_OPEN_SLOT) ?: return
        pendingSlot.value = MealSlot.entries.firstOrNull { it.name == name }
        intent.removeExtra(EXTRA_OPEN_SLOT)
    }

    companion object {
        const val EXTRA_OPEN_SLOT = "open_slot"
        const val EXTRA_OPEN_DAY = "open_day"
    }
}
