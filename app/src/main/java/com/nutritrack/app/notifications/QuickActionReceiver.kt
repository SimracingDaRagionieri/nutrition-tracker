package com.nutritrack.app.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.nutritrack.app.NutriApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.LocalDate

/** Azione rapida dalla notifica: "+1 bicchiere" senza aprire l'app. */
class QuickActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_ADD_WATER) return
        val ml = intent.getIntExtra(EXTRA_ML, 250)
        val pending = goAsync()
        val container = (context.applicationContext as NutriApp).container
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                container.bodyRepository.addWater(LocalDate.now(), ml)
                NotificationHelper.cancelWater(context)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_ADD_WATER = "com.nutritrack.app.action.ADD_WATER"
        const val EXTRA_ML = "ml"
    }
}
