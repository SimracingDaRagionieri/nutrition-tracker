package com.nutritrack.app.domain.engine

import com.nutritrack.app.domain.model.ActivityEntry
import com.nutritrack.app.domain.model.ActivityLevel
import com.nutritrack.app.domain.model.Intensity
import com.nutritrack.app.domain.model.SportType
import kotlin.math.max

object ActivityCalculator {

    /** Kcal lorde: MET × kg × ore. */
    fun grossKcal(type: SportType, intensity: Intensity, durationMin: Int, weightKg: Double): Double =
        type.met(intensity) * weightKg * durationMin / 60.0

    /**
     * Kcal nette: (MET − 1) × kg × ore. Si toglie 1 MET perché il dispendio a riposo
     * di quel tempo è già incluso nel TDEE (evita il doppio conteggio).
     */
    fun netKcal(type: SportType, intensity: Intensity, durationMin: Int, weightKg: Double): Double =
        max(0.0, (type.met(intensity) - 1.0) * weightKg * durationMin / 60.0)

    /** Kcal nette per passo (≈0.04 kcal a 70 kg). */
    fun kcalPerStep(weightKg: Double): Double = 0.00057 * weightKg

    /**
     * Bonus calorico dai passi letti da Health Connect, con logica anti-doppio conteggio:
     * 1. si tolgono i passi già "compresi" nel livello di attività scelto nel profilo;
     * 2. si tolgono i passi stimati delle attività già registrate (corsa, camminata, ...).
     */
    fun stepsBonusKcal(
        steps: Long,
        activityLevel: ActivityLevel,
        loggedActivities: List<ActivityEntry>,
        weightKg: Double,
    ): Double {
        val stepsInWorkouts = loggedActivities.sumOf { it.type.stepsPerMinute.toLong() * it.durationMin }
        val extraSteps = steps - activityLevel.baselineSteps - stepsInWorkouts
        return if (extraSteps <= 0) 0.0 else extraSteps * kcalPerStep(weightKg)
    }

    /** Acqua extra consigliata per l'attività: ~500 ml/ora. */
    fun extraWaterMl(activities: List<ActivityEntry>): Int =
        activities.sumOf { it.durationMin } * 500 / 60
}
