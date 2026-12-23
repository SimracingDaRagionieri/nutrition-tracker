package com.nutritrack.app.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.nutritrack.app.MainActivity
import com.nutritrack.app.R
import com.nutritrack.app.domain.model.DayType
import com.nutritrack.app.domain.model.MealSlot
import com.nutritrack.app.domain.usecase.DailySummary
import java.time.LocalDate
import kotlin.math.roundToInt

object NotificationHelper {
    const val CHANNEL_MEALS = "meal_reminders"
    const val CHANNEL_WATER = "water_reminders"
    const val CHANNEL_PLAN = "plan_reminders"
    private const val WATER_NOTIFICATION_ID = 9000
    private const val EVENING_NOTIFICATION_ID = 9100

    fun createChannels(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_MEALS, "Promemoria pasti", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Ricorda di registrare i pasti se non l'hai già fatto"
            },
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_WATER, "Promemoria acqua", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Ricorda di bere durante la giornata"
            },
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_PLAN, "Piano di domani", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "La sera chiede che giornata sarà domani"
            },
        )
    }

    fun canPost(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun openAppIntent(context: Context, slot: MealSlot?): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            slot?.let { putExtra(MainActivity.EXTRA_OPEN_SLOT, it.name) }
        }
        return PendingIntent.getActivity(
            context, slot?.ordinal ?: 100, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    fun showMealReminder(context: Context, slot: MealSlot, remainingKcal: Int?, plannedOut: String? = null) {
        if (!canPost(context)) return
        val text = buildString {
            if (plannedOut != null) {
                append("In programma: $plannedOut. Conferma o correggi la stima nell'app.")
            } else {
                append("Non hai ancora registrato: ${slot.label.lowercase()}.")
            }
            if (remainingKcal != null && remainingKcal > 0) append(" Per il resto della giornata restano circa $remainingKcal kcal.")
        }
        val n = NotificationCompat.Builder(context, CHANNEL_MEALS)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("${slot.label}: registra il pasto")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(openAppIntent(context, slot))
            .build()
        try {
            NotificationManagerCompat.from(context).notify(1000 + slot.ordinal, n)
        } catch (e: SecurityException) {
            // Permesso revocato nel frattempo: nessuna notifica.
        }
    }

    fun showWaterReminder(context: Context, drunkMl: Int, targetMl: Int, glassMl: Int) {
        if (!canPost(context)) return
        val addIntent = Intent(context, QuickActionReceiver::class.java).apply {
            action = QuickActionReceiver.ACTION_ADD_WATER
            putExtra(QuickActionReceiver.EXTRA_ML, glassMl)
        }
        val addPending = PendingIntent.getBroadcast(
            context, 200, addIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val text = "Finora %.1f L su %.1f L. Un bicchiere adesso?".format(drunkMl / 1000.0, targetMl / 1000.0)
        val n = NotificationCompat.Builder(context, CHANNEL_WATER)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("È ora di bere 💧")
            .setContentText(text)
            .setAutoCancel(true)
            .setContentIntent(openAppIntent(context, null))
            .addAction(0, "+$glassMl ml", addPending)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(WATER_NOTIFICATION_ID, n)
        } catch (e: SecurityException) {
            // Permesso revocato.
        }
    }

    fun cancelWater(context: Context) = NotificationManagerCompat.from(context).cancel(WATER_NOTIFICATION_ID)

    // ---- Promemoria serale ----
    private fun openDayIntent(context: Context, date: LocalDate): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            action = "com.nutritrack.app.action.OPEN_DAY"
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_OPEN_DAY, date.toEpochDay())
        }
        return PendingIntent.getActivity(context, 400, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    fun showEvening(context: Context, tomorrow: DailySummary) {
        val b = NotificationCompat.Builder(context, CHANNEL_PLAN)
            .setContentTitle("Domani che giornata è?")
            .setContentText(eveningText(tomorrow))
            .setStyle(NotificationCompat.BigTextStyle().bigText(eveningText(tomorrow)))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
        DayType.entries.forEach { t ->
            val intent = Intent(context, QuickActionReceiver::class.java).apply {
                action = QuickActionReceiver.ACTION_SET_DAY
                putExtra(QuickActionReceiver.EXTRA_DAY, tomorrow.date.toEpochDay())
                putExtra(QuickActionReceiver.EXTRA_TYPE, t.name)
            }
            b.addAction(
                0, t.label,
                PendingIntent.getBroadcast(context, 410 + t.ordinal, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE),
            )
        }
        postEvening(context, b, tomorrow.date)
    }

    fun eveningText(s: DailySummary): String {
        val kcal = s.targets.kcal.roundToInt()
        val out = s.plannedMeals.joinToString(" e ") { it.name.lowercase() }
        val sport = s.plan?.sport?.let { ", ${it.type.label.lowercase()} ${it.durationMin} min" }.orEmpty()
        return (if (s.plan == null) "Rispondi con un tocco e adatto calorie e menù." else "Per ora: ${s.dayType.label.lowercase()}$sport, $kcal kcal.") +
            if (out.isEmpty()) "" else " Già in conto: $out."
    }

    fun showEveningDone(context: Context, s: DailySummary) {
        val sport = s.plan?.sport
        val text = "Obiettivo ${s.targets.kcal.roundToInt()} kcal. " + when {
            s.dayType != DayType.SPORT -> "Tocca per vedere il menù."
            sport == null -> "Tocca per indicare lo sport e aggiungere le sue calorie."
            else -> "Ho messo ${sport.type.label.lowercase()}, ${sport.durationMin} min: tocca per cambiare."
        }
        val b = NotificationCompat.Builder(context, CHANNEL_PLAN)
            .setContentTitle("Domani: giornata " + if (s.dayType == DayType.SPORT) "di sport" else s.dayType.label.lowercase())
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setOnlyAlertOnce(true)
        postEvening(context, b, s.date)
    }

    private fun postEvening(context: Context, b: NotificationCompat.Builder, date: LocalDate) {
        if (!canPost(context)) return
        val n = b.setSmallIcon(R.drawable.ic_notification).setAutoCancel(true).setContentIntent(openDayIntent(context, date)).build()
        try {
            NotificationManagerCompat.from(context).notify(EVENING_NOTIFICATION_ID, n)
        } catch (e: SecurityException) {
            // Permesso revocato.
        }
    }
}
