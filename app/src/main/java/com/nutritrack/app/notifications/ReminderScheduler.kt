package com.nutritrack.app.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.nutritrack.app.domain.model.AppSettings
import com.nutritrack.app.domain.model.MealReminder
import com.nutritrack.app.domain.model.MealSlot
import com.nutritrack.app.domain.repository.SettingsRepository
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.util.concurrent.TimeUnit

/**
 * Pianifica i promemoria:
 * - pasti: AlarmManager con sveglie esatte (setExactAndAllowWhileIdle), una per fascia, ripianificata
 *   ogni volta che scatta e al riavvio del dispositivo (BootReceiver);
 * - acqua: WorkManager periodico (min 15 minuti), che decide da sé se notificare.
 */
class ReminderScheduler(private val context: Context) {

    private val alarmManager = context.getSystemService(AlarmManager::class.java)

    fun canScheduleExact(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()

    private fun pendingIntent(slot: MealSlot, flags: Int): PendingIntent? {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ReminderReceiver.ACTION_MEAL
            putExtra(ReminderReceiver.EXTRA_SLOT, slot.name)
        }
        return PendingIntent.getBroadcast(context, slot.ordinal, intent, flags or PendingIntent.FLAG_IMMUTABLE)
    }

    fun nextTrigger(hour: Int, minute: Int, now: LocalDateTime = LocalDateTime.now()): LocalDateTime {
        val today = now.toLocalDate().atTime(LocalTime.of(hour, minute))
        return if (today.isAfter(now.plusSeconds(5))) today else today.plusDays(1)
    }

    fun scheduleMeal(reminder: MealReminder) {
        cancelMeal(reminder.slot)
        if (!reminder.enabled) return
        val pi = pendingIntent(reminder.slot, PendingIntent.FLAG_UPDATE_CURRENT) ?: return
        setAlarm(reminder.hour, reminder.minute, pi)
    }

    /** "Domani che giornata è?", ogni sera. */
    fun scheduleEvening(s: AppSettings) {
        val pi = PendingIntent.getBroadcast(
            context, EVENING_REQUEST, Intent(context, ReminderReceiver::class.java).setAction(ReminderReceiver.ACTION_EVENING),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        alarmManager.cancel(pi)
        if (s.eveningEnabled) setAlarm(s.eveningHour, s.eveningMinute, pi)
    }

    private fun setAlarm(hour: Int, minute: Int, pi: PendingIntent) {
        val triggerAt = nextTrigger(hour, minute).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        try {
            if (canScheduleExact()) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
            }
        } catch (e: SecurityException) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
        }
    }

    fun cancelMeal(slot: MealSlot) {
        pendingIntent(slot, PendingIntent.FLAG_NO_CREATE)?.let {
            alarmManager.cancel(it)
            it.cancel()
        }
    }

    fun scheduleWater(settings: AppSettings) {
        val wm = WorkManager.getInstance(context)
        if (!settings.waterRemindersEnabled) {
            wm.cancelUniqueWork(WaterReminderWorker.WORK_NAME)
            return
        }
        val interval = settings.waterIntervalMin.coerceAtLeast(15).toLong()
        val request = PeriodicWorkRequestBuilder<WaterReminderWorker>(interval, TimeUnit.MINUTES)
            .addTag(WaterReminderWorker.WORK_NAME)
            .build()
        wm.enqueueUniquePeriodicWork(WaterReminderWorker.WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
    }

    suspend fun rescheduleAll(settingsRepository: SettingsRepository) {
        settingsRepository.ensureDefaults()
        settingsRepository.reminders().forEach { scheduleMeal(it) }
        val settings = settingsRepository.settings()
        scheduleWater(settings)
        scheduleEvening(settings)
    }

    private companion object {
        const val EVENING_REQUEST = 50
    }
}
