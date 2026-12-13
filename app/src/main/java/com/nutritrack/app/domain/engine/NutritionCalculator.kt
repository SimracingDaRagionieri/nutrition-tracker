package com.nutritrack.app.domain.engine

import com.nutritrack.app.domain.model.NutritionTargets
import com.nutritrack.app.domain.model.Sex
import com.nutritrack.app.domain.model.UserProfile
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Motore di calcolo del fabbisogno.
 *
 * - BMR: Katch-McArdle se è nota la % di massa grassa, altrimenti Mifflin-St Jeor.
 * - TDEE: BMR × fattore di attività (NEAT di base; lo sport è aggiunto a parte, giorno per giorno).
 * - Proteine/grassi: in g/kg di un "peso di riferimento" (per evitare quote proteiche
 *   eccessive in caso di sovrappeso), carboidrati a completamento delle calorie.
 */
object NutritionCalculator {

    const val KCAL_PROTEIN = 4.0
    const val KCAL_CARBS = 4.0
    const val KCAL_FAT = 9.0
    const val KCAL_FIBER = 2.0

    fun leanBodyMass(weightKg: Double, bodyFatPct: Double): Double = weightKg * (1.0 - bodyFatPct / 100.0)

    fun bmrMifflinStJeor(sex: Sex, weightKg: Double, heightCm: Double, age: Int): Double {
        val base = 10.0 * weightKg + 6.25 * heightCm - 5.0 * age
        return if (sex == Sex.MALE) base + 5.0 else base - 161.0
    }

    fun bmrKatchMcArdle(weightKg: Double, bodyFatPct: Double): Double =
        370.0 + 21.6 * leanBodyMass(weightKg, bodyFatPct)

    fun bmr(profile: UserProfile): Double {
        val bf = profile.bodyFatPct
        return if (bf != null && bf in 3.0..70.0) {
            bmrKatchMcArdle(profile.weightKg, bf)
        } else {
            bmrMifflinStJeor(profile.sex, profile.weightKg, profile.heightCm, profile.age)
        }
    }

    fun tdee(profile: UserProfile): Double = bmr(profile) * profile.activityLevel.factor

    /**
     * Peso su cui calcolare proteine e grassi.
     * - Con BF% nota: massa magra riportata a una BF% "sana" (15% uomo, 25% donna), mai oltre il peso reale.
     * - Senza BF%: se BMI > 30 si usa il peso corrispondente a BMI 27.
     */
    fun referenceWeight(profile: UserProfile): Double {
        val bf = profile.bodyFatPct
        if (bf != null && bf in 3.0..70.0) {
            val healthyBf = if (profile.sex == Sex.MALE) 0.15 else 0.25
            val adjusted = leanBodyMass(profile.weightKg, bf) / (1.0 - healthyBf)
            return min(profile.weightKg, adjusted)
        }
        val hM = profile.heightCm / 100.0
        val bmi = profile.weightKg / (hM * hM)
        return if (bmi > 30.0) 27.0 * hM * hM else profile.weightKg
    }

    fun minimumKcal(profile: UserProfile, bmr: Double): Double {
        val sexFloor = if (profile.sex == Sex.MALE) 1500.0 else 1200.0
        return max(sexFloor, bmr)
    }

    /** Calcolo automatico + applicazione degli override manuali dell'utente. */
    fun computeTargets(profile: UserProfile): NutritionTargets {
        val usedKatch = profile.bodyFatPct?.let { it in 3.0..70.0 } ?: false
        val bmr = bmr(profile)
        val tdee = bmr * profile.activityLevel.factor
        val rawTarget = tdee + profile.goalAdjustmentKcal
        val floor = minimumKcal(profile, bmr)
        val clamped = rawTarget < floor
        val autoKcal = max(rawTarget, floor)

        val o = profile.overrides
        val kcal = (o.kcal?.toDouble() ?: autoKcal)

        val refW = referenceWeight(profile)
        var protein = o.proteinG?.toDouble() ?: (profile.goal.proteinPerKg * refW)
        var fat = o.fatG?.toDouble() ?: max(profile.goal.fatPerKg * refW, kcal * 0.20 / KCAL_FAT)
        var carbs = o.carbsG?.toDouble() ?: ((kcal - protein * KCAL_PROTEIN - fat * KCAL_FAT) / KCAL_CARBS)

        // Se il target calorico è molto basso i carboidrati possono diventare troppo pochi:
        // si riducono i grassi fino al 20% delle kcal e, se serve, le proteine fino a 1.6 g/kg.
        if (o.carbsG == null && carbs < 50.0) {
            if (o.fatG == null) {
                fat = kcal * 0.20 / KCAL_FAT
                carbs = (kcal - protein * KCAL_PROTEIN - fat * KCAL_FAT) / KCAL_CARBS
            }
            if (carbs < 50.0 && o.proteinG == null) {
                protein = max(1.6 * refW, protein - (50.0 - carbs))
                carbs = (kcal - protein * KCAL_PROTEIN - fat * KCAL_FAT) / KCAL_CARBS
            }
            carbs = max(0.0, carbs)
        }

        val fiber = o.fiberG?.toDouble() ?: max(25.0, kcal / 1000.0 * 14.0)
        val water = o.waterMl?.toDouble() ?: (profile.weightKg * 35.0)

        return NutritionTargets(
            bmr = bmr,
            tdee = tdee,
            kcal = kcal.roundToInt(),
            proteinG = protein.roundToInt(),
            carbsG = carbs.roundToInt(),
            fatG = fat.roundToInt(),
            fiberG = fiber.roundToInt(),
            waterMl = roundTo(water, 50),
            usedKatchMcArdle = usedKatch,
            clampedToFloor = clamped && o.kcal == null,
        )
    }

    private fun roundTo(v: Double, step: Int): Int = ((v / step).roundToInt() * step)
}
