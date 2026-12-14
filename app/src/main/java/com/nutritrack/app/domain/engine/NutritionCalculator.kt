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

    /** Calcolo automatico + adattamenti per condizioni particolari + override manuali dell'utente. */
    fun computeTargets(profile: UserProfile): NutritionTargets {
        val cond = profile.conditions
        val preg = cond.pregnancy
        val notes = mutableListOf<String>()
        val usedKatch = profile.bodyFatPct?.let { it in 3.0..70.0 } ?: false
        val bmr = bmr(profile)
        val tdee = bmr * profile.activityLevel.factor

        // Gravidanza e allattamento: mai deficit calorico, si aggiunge il fabbisogno extra.
        val adjustment = if (preg.isActive) {
            notes += "${preg.label}: nessun deficit calorico" +
                (if (preg.extraKcal > 0) ", +${preg.extraKcal} kcal" else "") +
                ", +${preg.extraProteinG} g di proteine, +${preg.extraWaterMl} ml di acqua."
            preg.extraKcal
        } else {
            profile.goalAdjustmentKcal
        }
        val rawTarget = tdee + adjustment
        val floor = minimumKcal(profile, bmr)
        val clamped = rawTarget < floor
        val autoKcal = max(rawTarget, floor)

        val o = profile.overrides
        val kcal = (o.kcal?.toDouble() ?: autoKcal)

        val refW = referenceWeight(profile)
        var autoProtein = when {
            preg.isActive -> 1.2 * refW + preg.extraProteinG
            else -> profile.goal.proteinPerKg * refW
        }
        if (cond.kidneyDisease && !preg.isActive) {
            // KDIGO: nella malattia renale cronica (non in dialisi) circa 0,8 g/kg.
            autoProtein = min(autoProtein, 0.8 * refW)
            notes += "Malattia renale: proteine limitate a circa 0,8 g/kg (verifica con il nefrologo)."
        }
        var protein = o.proteinG?.toDouble() ?: autoProtein
        val fatShareMin = if (preg.isActive) 0.25 else 0.20
        var fat = o.fatG?.toDouble() ?: max(profile.goal.fatPerKg * refW, kcal * fatShareMin / KCAL_FAT)
        var carbs = o.carbsG?.toDouble() ?: ((kcal - protein * KCAL_PROTEIN - fat * KCAL_FAT) / KCAL_CARBS)

        // Carboidrati minimi: 130 g (fabbisogno cerebrale; 175 g in gravidanza).
        val minCarbs = if (preg.isPregnant) 175.0 else if (cond.hasDiabetes) 130.0 else 50.0
        if (o.carbsG == null && carbs < minCarbs) {
            if (o.fatG == null) {
                fat = kcal * fatShareMin / KCAL_FAT
                carbs = (kcal - protein * KCAL_PROTEIN - fat * KCAL_FAT) / KCAL_CARBS
            }
            if (carbs < minCarbs && o.proteinG == null && !preg.isActive) {
                protein = max(1.6 * refW, protein - (minCarbs - carbs))
                if (cond.kidneyDisease) protein = min(protein, 0.8 * refW)
                carbs = (kcal - protein * KCAL_PROTEIN - fat * KCAL_FAT) / KCAL_CARBS
            }
            carbs = max(0.0, carbs)
        }

        val fiberMin = if (cond.hasDiabetes) 30.0 else 25.0
        if (cond.hasDiabetes) {
            notes += "Diabete: fibre almeno 30 g, zuccheri semplici sotto il 10% delle kcal, carboidrati distribuiti nei pasti. Il piano dei carboidrati va concordato con il diabetologo."
        }
        val fiber = o.fiberG?.toDouble() ?: max(fiberMin, kcal / 1000.0 * 14.0)
        val water = o.waterMl?.toDouble() ?: (profile.weightKg * 35.0 + preg.extraWaterMl)
        val sugarsMax = kcal * 0.10 / KCAL_CARBS
        val saltMax = 5.0
        if (cond.limitSalt) {
            notes += "Sale massimo 5 g al giorno (circa 2 g di sodio): attenzione a salumi, formaggi stagionati, piatti pronti."
        }
        if (cond.allergens.isNotEmpty()) {
            notes += "Ti avviso quando un alimento contiene: " + cond.allergens.joinToString { it.label.lowercase() } +
                ". Controlla sempre l'etichetta: i dati online possono essere incompleti."
        }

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
            sugarsMaxG = sugarsMax.roundToInt(),
            saltMaxG = saltMax,
            adaptations = notes,
        )
    }

    private fun roundTo(v: Double, step: Int): Int = ((v / step).roundToInt() * step)
}
