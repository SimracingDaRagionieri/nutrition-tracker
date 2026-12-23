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
    val conditions: HealthConditions = HealthConditions(),
    val targetWeightKg: Double? = null,
    val disclaimerAccepted: Boolean = false,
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
    val sugars: Double = 0.0,
    val salt: Double = 0.0,
) {
    operator fun plus(o: MacroTotals) = MacroTotals(
        kcal + o.kcal, protein + o.protein, carbs + o.carbs, fat + o.fat, fiber + o.fiber, sugars + o.sugars, salt + o.salt,
    )

    operator fun minus(o: MacroTotals) = MacroTotals(
        kcal - o.kcal, protein - o.protein, carbs - o.carbs, fat - o.fat, fiber - o.fiber, sugars - o.sugars, salt - o.salt,
    )

    fun scaled(f: Double) = MacroTotals(kcal * f, protein * f, carbs * f, fat * f, fiber * f, sugars * f, salt * f)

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
    /** Limite massimo di zuccheri semplici (g). */
    val sugarsMaxG: Int = 0,
    /** Limite massimo di sale (g). */
    val saltMaxG: Double = 5.0,
    /** Adattamenti applicati per le condizioni particolari, da mostrare all'utente. */
    val adaptations: List<String> = emptyList(),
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
    val sugars100: Double? = null,
    val salt100: Double? = null,
    /** null = allergeni non noti (es. prodotto senza dati in etichetta). */
    val allergens: Set<Allergen>? = null,
) {
    fun macrosFor(grams: Double): MacroTotals = MacroTotals(
        kcal = kcal100 * grams / 100.0,
        protein = protein100 * grams / 100.0,
        carbs = carbs100 * grams / 100.0,
        fat = fat100 * grams / 100.0,
        fiber = fiber100 * grams / 100.0,
        sugars = (sugars100 ?: 0.0) * grams / 100.0,
        salt = (salt100 ?: 0.0) * grams / 100.0,
    )

    /** Allergeni dell'utente contenuti in questo alimento. */
    fun conflicts(user: Set<Allergen>): Set<Allergen> = allergens.orEmpty().intersect(user)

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
) {
    /** Pasto fuori stimato nel suo insieme: si correggono le kcal, non i grammi. */
    val isEstimate: Boolean get() = grams <= 0.0
}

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

data class MacroProgress(
    val label: String,
    val consumed: Double,
    val target: Double,
    val unit: String = "g",
    /** true = è un limite massimo (zuccheri, sale), non un obiettivo da raggiungere. */
    val isLimit: Boolean = false,
) {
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
    /** Kcal tolte oggi per recuperare uno sforo dei giorni scorsi. */
    val recoveryKcal: Double = 0.0,
) {
    val dynamicTargetKcal: Double get() = baseTargetKcal + exerciseKcal + stepsBonusKcal - recoveryKcal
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
    val sugarsMax: Double = 0.0,
    val saltMax: Double = 5.0,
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
    /** Promemoria serale "Domani che giornata è?". */
    val eveningEnabled: Boolean = true,
    val eveningHour: Int = 21,
    val eveningMinute: Int = 0,
    /** Recupera gli sfori a piccole quote nei giorni dopo. */
    val weeklyBudgetEnabled: Boolean = true,
)
