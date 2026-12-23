package com.nutritrack.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import android.view.View
import android.widget.RemoteViews
import com.nutritrack.app.MainActivity
import com.nutritrack.app.NutriApp
import com.nutritrack.app.R
import com.nutritrack.app.di.AppContainer
import com.nutritrack.app.domain.engine.DayPlanner
import com.nutritrack.app.domain.engine.MenuPlanner
import com.nutritrack.app.domain.model.MealSlot
import com.nutritrack.app.domain.usecase.DailySummary
import com.nutritrack.app.notifications.QuickActionReceiver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/** Widget della schermata Home: si adatta all'altezza scelta nel launcher (una riga, medio, completo). */
class TodayWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = refresh(context)

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle?) = refresh(context)

    private fun refresh(context: Context) {
        val pending = goAsync()
        val container = (context.applicationContext as NutriApp).container
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                TodayWidget.refresh(context, container)
            } finally {
                pending.finish()
            }
        }
    }
}

/** Testi e numeri già pronti da mostrare. */
data class WidgetContent(
    val day: String,
    val main: String,
    val sub: String,
    val kcalPercent: Int,
    /** (testo, percentuale) di proteine, carboidrati e grassi. */
    val macros: List<Pair<String, Int>>,
    val menu: String?,
    val water: String,
    val glassMl: Int,
    val slot: MealSlot,
)

object TodayWidget {
    private const val MEDIUM_MIN_DP = 110
    private const val FULL_MIN_DP = 180

    private fun ids(context: Context): IntArray =
        AppWidgetManager.getInstance(context).getAppWidgetIds(ComponentName(context, TodayWidgetProvider::class.java))

    /** Finché l'app è viva il widget segue ogni modifica dei dati e il cambio di giorno. */
    @OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
    suspend fun keepUpdated(context: Context, c: AppContainer) {
        val today = flow {
            while (true) {
                emit(LocalDate.now())
                delay(60_000)
            }
        }.distinctUntilChanged()
        combine(today.flatMapLatest { c.dailySummary(it) }, c.settingsRepository.observeSettings()) { s, set -> s to set }
            .distinctUntilChanged()
            .debounce(400)
            .collectLatest { runCatching { refresh(context, c) } }
    }

    suspend fun refresh(context: Context, c: AppContainer) {
        val ids = ids(context)
        if (ids.isEmpty()) return
        val content = load(c)
        val manager = AppWidgetManager.getInstance(context)
        ids.forEach { id -> manager.updateAppWidget(id, views(context, content, manager.getAppWidgetOptions(id))) }
    }

    private suspend fun load(c: AppContainer): WidgetContent? {
        val s = c.dailySummary(LocalDate.now()).first() ?: return null
        val hour = LocalTime.now().hour
        val menu = MenuPlanner.plan(
            s.menuBudget, s.targets.kcal,
            DayPlanner.openSlots(s.entries.values.flatten(), s.plannedMeals, s.date, s.date, hour),
            MenuPlanner.candidates(c.foodRepository.observeAll().first(), c.diaryRepository.observeRecipes().first(), s.profile.conditions),
            s.date, s.profile.conditions,
        ).firstOrNull()
        return content(s, menu?.let { "${it.slot.label}: ${it.name}" }, c.settingsRepository.settings().glassMl, hour)
    }

    fun content(s: DailySummary, menu: String?, glassMl: Int, hour: Int): WidgetContent {
        val rest = s.restKcal.roundToInt()
        val out = s.plannedMeals.takeIf { s.reserved.kcal >= 1 }?.joinToString(" e ") { it.name }
        fun pct(v: Double, t: Double) = if (t <= 0) 0 else (v / t * 100).roundToInt().coerceIn(0, 100)
        fun macro(l: String, v: Double, t: Double) = "$l ${v.roundToInt()}/${t.roundToInt()}" to pct(v, t)
        return WidgetContent(
            day = "Oggi, giornata " + s.dayType.label.lowercase().let { if (it == "sport") "di sport" else it },
            main = if (rest >= 0) "${number(rest)} kcal restano" else "${number(abs(rest))} kcal di troppo",
            sub = when {
                out != null -> "Già in conto: $out"
                s.pendingSport != null -> "${s.pendingSport.type.label} previsto: +${s.pendingSportKcal.roundToInt()} kcal"
                else -> "${number(s.consumed.kcal.roundToInt())} di ${number(s.targets.kcal.roundToInt())} kcal"
            },
            // Anche le calorie prenotate riempiono la barra: quello che resta vuoto è davvero libero.
            kcalPercent = pct(s.consumed.kcal + s.reserved.kcal, s.targets.kcal),
            macros = listOf(
                macro("Prot", s.consumed.protein, s.targets.protein),
                macro("Carb", s.consumed.carbs, s.targets.carbs),
                macro("Grassi", s.consumed.fat, s.targets.fat),
            ),
            menu = menu,
            water = String.format(Locale.ITALY, "Acqua %.1f/%.1f L", s.waterMl / 1000.0, s.targets.waterMl / 1000.0),
            glassMl = glassMl,
            slot = when {
                hour < 11 -> MealSlot.BREAKFAST
                hour < 12 -> MealSlot.MORNING_SNACK
                hour < 16 -> MealSlot.LUNCH
                hour < 19 -> MealSlot.AFTERNOON_SNACK
                hour < 23 -> MealSlot.DINNER
                else -> MealSlot.EXTRA
            },
        )
    }

    private fun number(v: Int) = String.format(Locale.ITALY, "%,d", v)

    private fun views(context: Context, content: WidgetContent?, options: Bundle): RemoteViews {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            return RemoteViews(
                mapOf(
                    SizeF(180f, 50f) to build(context, content, 50),
                    SizeF(180f, MEDIUM_MIN_DP.toFloat()) to build(context, content, MEDIUM_MIN_DP),
                    SizeF(180f, FULL_MIN_DP.toFloat()) to build(context, content, FULL_MIN_DP),
                ),
            )
        }
        val h = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0)
        return build(context, content, if (h > 0) h else FULL_MIN_DP)
    }

    fun build(context: Context, content: WidgetContent?, heightDp: Int): RemoteViews {
        val compact = heightDp < MEDIUM_MIN_DP
        val v = RemoteViews(context.packageName, if (compact) R.layout.widget_today_compact else R.layout.widget_today)
        v.setOnClickPendingIntent(R.id.widget_root, openApp(context, null))
        if (content == null) {
            v.setTextViewText(R.id.widget_main, "NutriTrack")
            v.setTextViewText(R.id.widget_sub, "Apri l'app per iniziare")
            v.setViewVisibility(R.id.widget_water, View.GONE)
            v.setViewVisibility(R.id.widget_add, View.GONE)
            if (!compact) {
                listOf(R.id.widget_day, R.id.widget_kcal_bar, R.id.widget_macros, R.id.widget_menu, R.id.widget_water_text)
                    .forEach { v.setViewVisibility(it, View.GONE) }
            }
            return v
        }
        v.setTextViewText(R.id.widget_main, content.main)
        v.setTextViewText(R.id.widget_sub, content.sub)
        v.setTextViewText(R.id.widget_water, "+${content.glassMl} ml")
        v.setOnClickPendingIntent(R.id.widget_water, addWater(context, content.glassMl))
        v.setOnClickPendingIntent(R.id.widget_add, openApp(context, content.slot))
        if (compact) return v

        val full = heightDp >= FULL_MIN_DP
        v.setTextViewText(R.id.widget_day, content.day)
        v.setViewVisibility(R.id.widget_day, if (full) View.VISIBLE else View.GONE)
        v.setProgressBar(R.id.widget_kcal_bar, 100, content.kcalPercent, false)
        v.setViewVisibility(R.id.widget_macros, if (full) View.VISIBLE else View.GONE)
        listOf(
            R.id.widget_protein_text to R.id.widget_protein_bar,
            R.id.widget_carbs_text to R.id.widget_carbs_bar,
            R.id.widget_fat_text to R.id.widget_fat_bar,
        ).zip(content.macros).forEach { (view, m) ->
            v.setTextViewText(view.first, m.first)
            v.setProgressBar(view.second, 100, m.second, false)
        }
        v.setTextViewText(R.id.widget_menu, content.menu.orEmpty())
        v.setViewVisibility(R.id.widget_menu, if (full && content.menu != null) View.VISIBLE else View.GONE)
        v.setTextViewText(R.id.widget_water_text, content.water)
        return v
    }

    private fun openApp(context: Context, slot: MealSlot?): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            // Azione propria: così non sovrascrive gli intent delle notifiche.
            action = "com.nutritrack.app.action.WIDGET_" + (slot?.name ?: "OPEN")
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            slot?.let { putExtra(MainActivity.EXTRA_OPEN_SLOT, it.name) }
        }
        return PendingIntent.getActivity(context, 300, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun addWater(context: Context, ml: Int): PendingIntent {
        val intent = Intent(context, QuickActionReceiver::class.java).apply {
            action = QuickActionReceiver.ACTION_ADD_WATER
            putExtra(QuickActionReceiver.EXTRA_ML, ml)
        }
        return PendingIntent.getBroadcast(context, 301, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }
}
