package com.nutritrack.app.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.nutritrack.app.NutriApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Le sveglie di AlarmManager si perdono al riavvio: qui vengono ripristinate. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val handled = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_LOCKED_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED",
        )
        if (intent.action !in handled) return
        val pending = goAsync()
        val container = (context.applicationContext as NutriApp).container
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                container.reminderScheduler.rescheduleAll(container.settingsRepository)
            } finally {
                pending.finish()
            }
        }
    }
}
