package com.nutritrack.app.domain.usecase

import com.nutritrack.app.domain.engine.ActivityCalculator
import com.nutritrack.app.domain.engine.EnergyBalanceEngine
import com.nutritrack.app.domain.engine.NutritionCalculator
import com.nutritrack.app.domain.model.ActivityEntry
import com.nutritrack.app.domain.model.DailyEnergy
import com.nutritrack.app.domain.model.DailyTargets
import com.nutritrack.app.domain.model.HealthDaily
import com.nutritrack.app.domain.model.MacroProgress
import com.nutritrack.app.domain.model.MacroTotals
import com.nutritrack.app.domain.model.MealEntry
import com.nutritrack.app.domain.model.MealSlot
import com.nutritrack.app.domain.model.NutritionTargets
import com.nutritrack.app.domain.model.UserProfile
import com.nutritrack.app.domain.repository.ActivityRepository
import com.nutritrack.app.domain.repository.BodyRepository
import com.nutritrack.app.domain.repository.DiaryRepository
import com.nutritrack.app.domain.repository.HealthRepository
import com.nutritrack.app.domain.repository.ProfileRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.LocalDate

data class DailySummary(
    val date: LocalDate,
    val profile: UserProfile,
    val baseTargets: NutritionTargets,
    val targets: DailyTargets,
    val energy: DailyEnergy,
    val consumed: MacroTotals,
    val macros: List<MacroProgress>,
    val entries: Map<MealSlot, List<MealEntry>>,
    val activities: List<ActivityEntry>,
    val waterMl: Int,
    val health: HealthDaily?,
) {
    /** Quanto manca per chiudere la giornata (kcal e macro); valori negativi = eccesso. */
    val gap: MacroTotals get() = targets.asMacros - consumed
}

class DailySummaryUseCase(
    private val profiles: ProfileRepository,
    private val diary: DiaryRepository,
    private val activities: ActivityRepository,
    private val body: BodyRepository,
    private val health: HealthRepository,
) {
    operator fun invoke(date: LocalDate): Flow<DailySummary?> = combine(
        profiles.observeProfile(),
        diary.observeDay(date),
        activities.observeDay(date),
        body.observeWater(date),
        health.observeDay(date),
    ) { profile, entries, acts, water, hc ->
        if (profile == null) return@combine null
        build(date, profile, entries, acts, water, hc)
    }

    companion object {
        fun build(
            date: LocalDate,
            profile: UserProfile,
            entries: List<MealEntry>,
            acts: List<ActivityEntry>,
            water: Int,
            hc: HealthDaily?,
        ): DailySummary {
            val base = NutritionCalculator.computeTargets(profile)
            val exercise = acts.sumOf { it.kcal }
            val stepsBonus = if (profile.healthConnectEnabled && hc != null) {
                ActivityCalculator.stepsBonusKcal(hc.steps, profile.activityLevel, acts, profile.weightKg)
            } else {
                0.0
            }
            val consumed = entries.fold(MacroTotals.ZERO) { acc, e -> acc + e.macros }
            val targets = EnergyBalanceEngine.dailyTargets(base, exercise + stepsBonus, acts)
            val energy = EnergyBalanceEngine.dailyEnergy(base, exercise, stepsBonus, consumed)
            return DailySummary(
                date = date,
                profile = profile,
                baseTargets = base,
                targets = targets,
                energy = energy,
                consumed = consumed,
                macros = EnergyBalanceEngine.macroProgress(
                    consumed, targets,
                    showSugars = profile.conditions.hasDiabetes,
                    showSalt = profile.conditions.limitSalt,
                ),
                entries = entries.groupBy { it.slot },
                activities = acts,
                waterMl = water,
                health = hc,
            )
        }
    }
}
