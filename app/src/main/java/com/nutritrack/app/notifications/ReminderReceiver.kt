package com.nutritrack.app.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.nutritrack.app.NutriApp
import com.nutritrack.app.domain.model.MealSlot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.roundToInt

/**
 * Riceve la sveglia esatta di un pasto. Prima di notificare controlla in Room se per quella
 * fascia è già stato registrato qualcosa oggi: in tal caso il promemoria viene silenziato.
 * In ogni caso ripianifica la sveglia per il giorno successivo.
 */
class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_EVENING) return evening(context)
        if (intent.action != ACTION_MEAL) return
        val slot = intent.getStringExtra(EXTRA_SLOT)?.let { s -> MealSlot.entries.firstOrNull { it.name == s } } ?: return
        val pending = goAsync()
        val container = (context.applicationContext as NutriApp).container
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val today = LocalDate.now()
                val alreadyLogged = container.diaryRepository.hasEntries(today, slot)
                val summary = if (alreadyLogged) null else container.dailySummary(today).first()
                // In festa non si registra: niente promemoria.
                if (!alreadyLogged && summary?.holiday == null) {
                    val remaining = summary?.restKcal?.roundToInt()
                    val planned = summary?.plannedMeals?.filter { it.slot == slot }?.joinToString(" e ") { it.name }
                    NotificationHelper.showMealReminder(context, slot, remaining, planned?.takeIf { it.isNotEmpty() })
                }
                container.settingsRepository.reminder(slot)?.let { container.reminderScheduler.scheduleMeal(it) }
            } finally {
                pending.finish()
            }
        }
    }

    private fun evening(context: Context) {
        val pending = goAsync()
        val container = (context.applicationContext as NutriApp).container
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val settings = container.settingsRepository.settings()
                val tomorrow = LocalDate.now().plusDays(1)
                val onHoliday = container.planRepository.observeHolidays().first().any { LocalDate.now() in it || tomorrow in it }
                // In festa nessun promemoria; se domani è già stato deciso a mano non c'è niente da chiedere.
                if (settings.eveningEnabled && !onHoliday && !container.planRepository.isDecided(tomorrow)) {
                    container.dailySummary(tomorrow).first()?.let { NotificationHelper.showEvening(context, it) }
                }
                container.reminderScheduler.scheduleEvening(settings)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_EVENING = "com.nutritrack.app.action.EVENING_REMINDER"
        const val ACTION_MEAL = "com.nutritrack.app.action.MEAL_REMINDER"
        const val EXTRA_SLOT = "slot"
    }
}

