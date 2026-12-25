package com.nutritrack.app.notifications

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.nutritrack.app.NutriApp
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.LocalTime

/**
 * Promemoria acqua "intelligente": notifica solo nella fascia oraria scelta e solo se
 * l'acqua bevuta è indietro rispetto alla tabella di marcia lineare della giornata.
 */
class WaterReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val container = (applicationContext as NutriApp).container
        val settings = container.settingsRepository.settings()
        if (!settings.waterRemindersEnabled) return Result.success()

        val now = LocalTime.now()
        val start = LocalTime.of(settings.waterStartHour.coerceIn(0, 23), 0)
        val end = LocalTime.of(settings.waterEndHour.coerceIn(0, 23), 59)
        if (now.isBefore(start) || now.isAfter(end)) return Result.success()

        val today = LocalDate.now()
        val summary = container.dailySummary(today).first() ?: return Result.success()
        if (summary.holiday != null) return Result.success()
        val target = summary.targets.waterMl
        val drunk = summary.waterMl
        if (drunk >= target) return Result.success()

        val totalMinutes = (end.toSecondOfDay() - start.toSecondOfDay()) / 60.0
        val elapsed = (now.toSecondOfDay() - start.toSecondOfDay()) / 60.0
        val expected = target * (elapsed / totalMinutes).coerceIn(0.0, 1.0)
        // Tolleranza di mezzo bicchiere
        if (drunk + settings.glassMl / 2 >= expected) return Result.success()

        NotificationHelper.showWaterReminder(applicationContext, drunk, target, settings.glassMl)
        return Result.success()
    }

    companion object {
        const val WORK_NAME = "water_reminder"
    }
}
