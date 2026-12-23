package com.nutritrack.app.domain.engine

import com.nutritrack.app.domain.model.ActivityEntry
import com.nutritrack.app.domain.model.ActivityLevel
import com.nutritrack.app.domain.model.ActivitySource
import com.nutritrack.app.domain.model.DayPlan
import com.nutritrack.app.domain.model.DayType
import com.nutritrack.app.domain.model.HealthConditions
import com.nutritrack.app.domain.model.MacroTotals
import com.nutritrack.app.domain.model.MealEntry
import com.nutritrack.app.domain.model.MealSlot
import com.nutritrack.app.domain.model.PlannedMeal
import com.nutritrack.app.domain.model.PlannedSport
import com.nutritrack.app.domain.model.UserProfile
import java.time.LocalDate
import kotlin.math.max

/** Regole del piano giornaliero: funzioni pure, senza doppi conteggi tra previsto e registrato. */
object DayPlanner {

    fun sportKcal(s: PlannedSport, weightKg: Double): Double =
        s.manualKcal ?: ActivityCalculator.netKcal(s.type, s.intensity, s.durationMin, weightKg)

    /** Giornata sedentaria: per quel giorno il livello di attività scende al minimo, passi compresi. */
    fun effectiveProfile(profile: UserProfile, plan: DayPlan?): UserProfile =
        if (plan?.type == DayType.SEDENTARY) profile.copy(activityLevel = ActivityLevel.SEDENTARY) else profile

    data class Exercise(
        /** Kcal da sommare al target. */
        val kcal: Double,
        /** Parte di [kcal] solo prevista, non ancora registrata. */
        val pendingKcal: Double,
        /** Attività (registrate + prevista) i cui passi non vanno contati di nuovo. */
        val forSteps: List<ActivityEntry>,
        /** Attività su cui calcolare l'acqua extra. */
        val forWater: List<ActivityEntry>,
        val pending: PlannedSport?,
    )

    /**
     * Lo sport previsto vale finché non viene registrato. Non si somma mai a quello registrato:
     * si tiene il maggiore dei due, così sostituire l'allenamento con un altro non gonfia il target.
     * Nei giorni passati conta solo ciò che è stato fatto davvero.
     */
    fun exercise(plan: DayPlan?, logged: List<ActivityEntry>, weightKg: Double, date: LocalDate, today: LocalDate): Exercise {
        val done = logged.sumOf { it.kcal }
        val sport = plan?.takeIf { it.type == DayType.SPORT }?.sport
        if (sport == null || date.isBefore(today) || logged.any { it.type == sport.type }) {
            return Exercise(done, 0.0, logged, logged, null)
        }
        val planned = ActivityEntry(
            id = 0, date = date, type = sport.type, durationMin = sport.durationMin, intensity = sport.intensity,
            kcal = sportKcal(sport, weightKg),
            source = if (sport.manualKcal != null) ActivitySource.MANUAL else ActivitySource.MET,
        )
        if (planned.kcal <= done) return Exercise(done, 0.0, logged, logged, null)
        return Exercise(planned.kcal, planned.kcal - done, logged + planned, listOf(planned), sport)
    }

    /**
     * Macro ancora riservati ai pasti fuori. Se in quella fascia si registra già qualcosa a mano,
     * la riserva cala della stessa quota, così lo stesso pasto non pesa due volte.
     */
    fun reserved(planned: List<PlannedMeal>, entries: List<MealEntry>, date: LocalDate, today: LocalDate): MacroTotals {
        if (date.isBefore(today)) return MacroTotals.ZERO
        return planned.groupBy { it.slot }.entries.fold(MacroTotals.ZERO) { acc, (slot, meals) ->
            val total = meals.fold(MacroTotals.ZERO) { a, m -> a + m.macros }
            val eaten = entries.filter { it.slot == slot }.sumOf { it.macros.kcal }
            val left = if (total.kcal <= 0) 0.0 else (1.0 - eaten / total.kcal).coerceIn(0.0, 1.0)
            acc + total.scaled(left)
        }
    }

    /**
     * Kcal su cui proporre gli altri pasti. Un pasto fuori molto abbondante può azzerare il resto:
     * non si suggerisce mai il digiuno, resta sempre una quota minima (più alta con diabete o gravidanza).
     */
    fun budgetForMenu(rest: MacroTotals, reservedKcal: Double, consumedKcal: Double, targetKcal: Double, c: HealthConditions): Double {
        if (reservedKcal <= 0) return rest.kcal
        val share = if (c.hasDiabetes || c.pregnancy.isActive) 0.5 else 0.25
        return max(rest.kcal, targetKcal * share - consumedKcal)
    }

    /** Fasce ancora da riempire: né registrate, né prenotate, né ormai passate (se è oggi). */
    fun openSlots(
        entries: List<MealEntry>, planned: List<PlannedMeal>, date: LocalDate, today: LocalDate, hour: Int,
    ): List<MealSlot> {
        if (date.isBefore(today)) return emptyList()
        val busy = entries.map { it.slot }.toSet() + planned.map { it.slot }
        return MealSlot.entries.filter { s ->
            s != MealSlot.EXTRA && s !in busy && (date.isAfter(today) || hour < lastHour(s))
        }
    }

    private fun lastHour(s: MealSlot): Int = when (s) {
        MealSlot.BREAKFAST -> 11
        MealSlot.MORNING_SNACK -> 13
        MealSlot.LUNCH -> 16
        MealSlot.AFTERNOON_SNACK -> 20
        MealSlot.DINNER, MealSlot.EXTRA -> 24
    }
}
