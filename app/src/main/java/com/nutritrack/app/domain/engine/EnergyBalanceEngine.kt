package com.nutritrack.app.domain.engine

import com.nutritrack.app.domain.model.ActivityEntry
import com.nutritrack.app.domain.model.DailyEnergy
import com.nutritrack.app.domain.model.DailyTargets
import com.nutritrack.app.domain.model.EnergyStatus
import com.nutritrack.app.domain.model.MacroProgress
import com.nutritrack.app.domain.model.MacroTotals
import com.nutritrack.app.domain.model.NutritionTargets
import kotlin.math.abs
import kotlin.math.max

object EnergyBalanceEngine {

    /** Ripartizione delle kcal da sport: prevalentemente carboidrati e proteine. */
    const val EXTRA_CARBS_SHARE = 0.70
    const val EXTRA_PROTEIN_SHARE = 0.20
    const val EXTRA_FAT_SHARE = 0.10

    fun dailyTargets(base: NutritionTargets, extraKcal: Double, activities: List<ActivityEntry>): DailyTargets {
        val extra = max(0.0, extraKcal)
        return DailyTargets(
            kcal = base.kcal + extra,
            protein = base.proteinG + extra * EXTRA_PROTEIN_SHARE / NutritionCalculator.KCAL_PROTEIN,
            carbs = base.carbsG + extra * EXTRA_CARBS_SHARE / NutritionCalculator.KCAL_CARBS,
            fat = base.fatG + extra * EXTRA_FAT_SHARE / NutritionCalculator.KCAL_FAT,
            fiber = base.fiberG.toDouble(),
            waterMl = base.waterMl + ActivityCalculator.extraWaterMl(activities),
        )
    }

    fun tolerance(targetKcal: Double): Double = max(100.0, targetKcal * 0.05)

    fun status(consumed: Double, target: Double): EnergyStatus {
        val tol = tolerance(target)
        return when {
            abs(consumed - target) <= tol -> EnergyStatus.ON_TARGET
            consumed < target -> EnergyStatus.DEFICIT
            else -> EnergyStatus.SURPLUS
        }
    }

    fun dailyEnergy(
        base: NutritionTargets,
        exerciseKcal: Double,
        stepsBonusKcal: Double,
        consumed: MacroTotals,
    ): DailyEnergy {
        val dynTarget = base.kcal + exerciseKcal + stepsBonusKcal
        return DailyEnergy(
            baseTargetKcal = base.kcal,
            tdee = base.tdee,
            exerciseKcal = exerciseKcal,
            stepsBonusKcal = stepsBonusKcal,
            consumedKcal = consumed.kcal,
            status = status(consumed.kcal, dynTarget),
        )
    }

    fun macroProgress(consumed: MacroTotals, targets: DailyTargets): List<MacroProgress> = listOf(
        MacroProgress("Proteine", consumed.protein, targets.protein),
        MacroProgress("Carboidrati", consumed.carbs, targets.carbs),
        MacroProgress("Grassi", consumed.fat, targets.fat),
        MacroProgress("Fibre", consumed.fiber, targets.fiber),
    )
}
