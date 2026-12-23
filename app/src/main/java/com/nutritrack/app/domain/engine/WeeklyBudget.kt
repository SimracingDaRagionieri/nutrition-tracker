package com.nutritrack.app.domain.engine

import com.nutritrack.app.domain.model.DailyTargets
import com.nutritrack.app.domain.model.Goal
import com.nutritrack.app.domain.model.UserProfile
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.max
import kotlin.math.min

/**
 * Budget settimanale: ciò che si mangia oltre il target si recupera a piccole quote nei giorni dopo.
 * Il recupero è limitato e non porta mai sotto il minimo di sicurezza (metabolismo basale).
 */
object WeeklyBudget {
    /** Giorni su cui si spalma uno sforo. */
    const val SPREAD_DAYS = 5
    const val MAX_CUT_KCAL = 300.0
    private const val MAX_CUT_SHARE = 0.12

    /** Bilancio di un giorno già passato (o previsto) rispetto al target pieno, senza recuperi. */
    data class DayBalance(val date: LocalDate, val eatenKcal: Double, val targetKcal: Double)

    data class Recovery(val kcal: Double, val from: List<LocalDate>) {
        companion object {
            val NONE = Recovery(0.0, emptyList())
        }
    }

    /** Con gravidanza, allattamento o diabete non si compensa: gli obiettivi restano quelli pieni. */
    fun applies(profile: UserProfile): Boolean =
        !profile.conditions.pregnancy.isActive && !profile.conditions.hasDiabetes && profile.goal != Goal.BULK

    /**
     * @param targetKcal target pieno del giorno [date]
     * @param floorKcal minimo di sicurezza
     */
    fun recovery(date: LocalDate, targetKcal: Double, floorKcal: Double, previous: List<DayBalance>): Recovery {
        val sources = previous.mapNotNull { d ->
            val age = ChronoUnit.DAYS.between(d.date, date)
            val excess = d.eatenKcal - d.targetKcal
            // Uno sforo dentro la tolleranza del giorno non è uno sforo.
            if (age !in 1..SPREAD_DAYS || excess <= EnergyBalanceEngine.tolerance(d.targetKcal)) null else d.date to excess / SPREAD_DAYS
        }
        val first = sources.minOfOrNull { it.first } ?: return Recovery.NONE
        // Se nel frattempo si è già mangiato meno, si recupera soltanto ciò che manca davvero.
        val stillOver = previous.filter { !it.date.isBefore(first) && it.date.isBefore(date) }.sumOf { it.eatenKcal - it.targetKcal }
        val wanted = min(sources.sumOf { it.second }, max(0.0, stillOver))
        val cut = min(min(wanted, MAX_CUT_KCAL), min(targetKcal * MAX_CUT_SHARE, max(0.0, targetKcal - floorKcal)))
        return if (cut < 20) Recovery.NONE else Recovery(cut, sources.map { it.first })
    }

    /** Il taglio cade su carboidrati e grassi: le proteine restano piene per proteggere la massa magra. */
    fun cut(t: DailyTargets, kcal: Double): DailyTargets {
        if (kcal <= 0) return t
        val fatCut = min(kcal * 0.35 / NutritionCalculator.KCAL_FAT, t.fat * 0.2)
        val carbCut = (kcal - fatCut * NutritionCalculator.KCAL_FAT) / NutritionCalculator.KCAL_CARBS
        return t.copy(kcal = t.kcal - kcal, fat = t.fat - fatCut, carbs = max(0.0, t.carbs - carbCut))
    }
}
