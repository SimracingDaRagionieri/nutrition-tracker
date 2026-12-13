package com.nutritrack.app.domain.model

import java.time.LocalDate

data class UserProfile(
    val sex: Sex,
    val age: Int,
    val heightCm: Double,
    val weightKg: Double,
    val bodyFatPct: Double?,
    val activityLevel: ActivityLevel,
    val goal: Goal,
    val goalAdjustmentKcal: Int,
    val overrides: TargetOverrides = TargetOverrides(),
    val healthConnectEnabled: Boolean = false,
)

/** Valori impostati manualmente dall'utente: se null si usa il valore calcolato. */
data class TargetOverrides(
    val kcal: Int? = null,
    val proteinG: Int? = null,
    val carbsG: Int? = null,
    val fatG: Int? = null,
    val fiberG: Int? = null,
    val waterMl: Int? = null,
) {
    val isEmpty: Boolean
        get() = kcal == null && proteinG == null && carbsG == null && fatG == null && fiberG == null && waterMl == null
}

data class MacroTotals(
    val kcal: Double = 0.0,
    val protein: Double = 0.0,
    val carbs: Double = 0.0,
    val fat: Double = 0.0,
    val fiber: Double = 0.0,
) {
    operator fun plus(o: MacroTotals) = MacroTotals(
        kcal + o.kcal, protein + o.protein, carbs + o.carbs, fat + o.fat, fiber + o.fiber,
    )

    operator fun minus(o: MacroTotals) = MacroTotals(
        kcal - o.kcal, protein - o.protein, carbs - o.carbs, fat - o.fat, fiber - o.fiber,
    )

    fun scaled(f: Double) = MacroTotals(kcal * f, protein * f, carbs * f, fat * f, fiber * f)

    companion object {
        val ZERO = MacroTotals()
    }
}

data class NutritionTargets(
    val bmr: Double,
    val tdee: Double,
    val kcal: Int,
    val proteinG: Int,
    val carbsG: Int,
    val fatG: Int,
    val fiberG: Int,
    val waterMl: Int,
    val usedKatchMcArdle: Boolean,
    /** true se il target è stato alzato al minimo di sicurezza. */
    val clampedToFloor: Boolean,
) {
    val asMacros: MacroTotals
        get() = MacroTotals(kcal.toDouble(), proteinG.toDouble(), carbsG.toDouble(), fatG.toDouble(), fiberG.toDouble())
}

/** Alimento con valori per 100 g (o 100 ml). */
data class FoodItem(
    val id: Long,
    val name: String,
    val brand: String?,
    val barcode: String?,
    val kcal100: Double,
    val protein100: Double,
    val carbs100: Double,
    val fat100: Double,
    val fiber100: Double,
    val servingG: Double?,
    val isCustom: Boolean,
    val isFavorite: Boolean,
) {
    fun macrosFor(grams: Double): MacroTotals = MacroTotals(
        kcal = kcal100 * grams / 100.0,
        protein = protein100 * grams / 100.0,
        carbs = carbs100 * grams / 100.0,
        fat = fat100 * grams / 100.0,
        fiber = fiber100 * grams / 100.0,
    )

    val displayName: String get() = if (brand.isNullOrBlank()) name else "$name · $brand"
}

data class MealEntry(
    val id: Long,
    val date: LocalDate,
    val slot: MealSlot,
    val foodId: Long?,
    val name: String,
    val grams: Double,
    val macros: MacroTotals,
)

data class ActivityEntry(
    val id: Long,
    val date: LocalDate,
    val type: SportType,
    val durationMin: Int,
    val intensity: Intensity,
    /** Kcal nette aggiunte al bilancio (già depurate della quota a riposo per il metodo MET). */
    val kcal: Double,
    val source: ActivitySource,
)

data class WeightEntry(val date: LocalDate, val weightKg: Double)

data class WeightTrendPoint(val date: LocalDate, val weightKg: Double, val movingAverage: Double)

data class HealthDaily(val date: LocalDate, val steps: Long, val activeKcal: Double)

data class MacroProgress(val label: String, val consumed: Double, val target: Double, val unit: String = "g") {
    val remaining: Double get() = target - consumed
    val fraction: Float get() = if (target <= 0) 0f else (consumed / target).toFloat()
    val isExceeded: Boolean get() = consumed > target
}

data class DailyEnergy(
    val baseTargetKcal: Int,
    val tdee: Double,
    val exerciseKcal: Double,
    val stepsBonusKcal: Double,
    val consumedKcal: Double,
    val status: EnergyStatus,
) {
    val dynamicTargetKcal: Double get() = baseTargetKcal + exerciseKcal + stepsBonusKcal
    val dynamicTdee: Double get() = tdee + exerciseKcal + stepsBonusKcal
    /** Negativo = deficit reale rispetto al dispendio totale del giorno. */
    val netBalanceVsTdee: Double get() = consumedKcal - dynamicTdee
    val remainingToTarget: Double get() = dynamicTargetKcal - consumedKcal
}

data class DailyTargets(
    val kcal: Double,
    val protein: Double,
    val carbs: Double,
    val fat: Double,
    val fiber: Double,
    val waterMl: Int,
) {
    val asMacros: MacroTotals get() = MacroTotals(kcal, protein, carbs, fat, fiber)
}

data class GapSuggestion(val items: List<Pair<FoodItem, Double>>, val totals: MacroTotals, val score: Double)

data class RecipeItem(val foodId: Long?, val name: String, val grams: Double, val macros: MacroTotals)

data class Recipe(val id: Long, val name: String, val defaultSlot: MealSlot?, val items: List<RecipeItem>) {
    val totals: MacroTotals get() = items.fold(MacroTotals.ZERO) { acc, i -> acc + i.macros }
}

data class MealReminder(val slot: MealSlot, val hour: Int, val minute: Int, val enabled: Boolean)

data class AppSettings(
    val glassMl: Int = 250,
    val waterRemindersEnabled: Boolean = true,
    val waterIntervalMin: Int = 90,
    val waterStartHour: Int = 9,
    val waterEndHour: Int = 21,
)
