package com.nutritrack.app.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.nutritrack.app.NutriApp
import com.nutritrack.app.domain.model.ChoiceGroup
import com.nutritrack.app.domain.model.ChoiceUsage
import com.nutritrack.app.domain.model.DayPlan
import com.nutritrack.app.domain.model.DayType
import com.nutritrack.app.domain.model.Intensity
import com.nutritrack.app.domain.model.PlannedSport
import com.nutritrack.app.domain.model.SportType
import com.nutritrack.app.domain.model.byFrequency
import com.nutritrack.app.widget.TodayWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate

/** Azione rapida da notifica e widget: "+1 bicchiere" senza aprire l'app. */
class QuickActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_SET_DAY) return setDay(context, intent)
        if (intent.action != ACTION_ADD_WATER) return
        val ml = intent.getIntExtra(EXTRA_ML, 250)
        val pending = goAsync()
        val container = (context.applicationContext as NutriApp).container
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                container.bodyRepository.addWater(LocalDate.now(), ml)
                container.usageRepository.markUsed(ChoiceGroup.WATER, ml.toString())
                NotificationHelper.cancelWater(context)
                TodayWidget.refresh(context, container)
            } finally {
                pending.finish()
            }
        }
    }

    /** Risposta alla domanda serale: salva il tipo di giornata e mostra il fabbisogno che ne risulta. */
    private fun setDay(context: Context, intent: Intent) {
        val date = LocalDate.ofEpochDay(intent.getLongExtra(EXTRA_DAY, 0L).takeIf { it > 0 } ?: return)
        val type = DayType.of(intent.getStringExtra(EXTRA_TYPE))
        val pending = goAsync()
        val container = (context.applicationContext as NutriApp).container
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val sport = if (type != DayType.SPORT) null
                else container.planRepository.observePlan(date).first()?.sport ?: usualSport(container.usageRepository.observe().first())
                container.planRepository.savePlan(DayPlan(date, type, sport))
                container.dailySummary(date).first()?.let { NotificationHelper.showEveningDone(context, it) }
                TodayWidget.refresh(context, container)
            } finally {
                pending.finish()
            }
        }
    }

    /** Lo sport registrato più spesso; null se non se ne è mai registrato uno. */
    private fun usualSport(usage: List<ChoiceUsage>): PlannedSport? {
        if (usage.none { it.group == ChoiceGroup.SPORT }) return null
        return PlannedSport(SportType.entries.byFrequency(usage, ChoiceGroup.SPORT) { it.name }.first(), Intensity.MODERATE, 60)
    }

    companion object {
        const val ACTION_SET_DAY = "com.nutritrack.app.action.SET_DAY"
        const val EXTRA_DAY = "day"
        const val EXTRA_TYPE = "type"
        const val ACTION_ADD_WATER = "com.nutritrack.app.action.ADD_WATER"
        const val EXTRA_ML = "ml"
    }
}
