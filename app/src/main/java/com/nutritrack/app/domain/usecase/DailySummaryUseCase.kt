package com.nutritrack.app.domain.usecase

import com.nutritrack.app.domain.engine.ActivityCalculator
import com.nutritrack.app.domain.engine.DayPlanner
import com.nutritrack.app.domain.engine.EnergyBalanceEngine
import com.nutritrack.app.domain.engine.NutritionCalculator
import com.nutritrack.app.domain.model.ActivityEntry
import com.nutritrack.app.domain.model.DailyEnergy
import com.nutritrack.app.domain.model.DailyTargets
import com.nutritrack.app.domain.model.DayPlan
import com.nutritrack.app.domain.model.DayType
import com.nutritrack.app.domain.model.HealthDaily
import com.nutritrack.app.domain.model.MacroProgress
import com.nutritrack.app.domain.model.MacroTotals
import com.nutritrack.app.domain.model.MealEntry
import com.nutritrack.app.domain.model.MealSlot
import com.nutritrack.app.domain.model.NutritionTargets
import com.nutritrack.app.domain.model.PlannedMeal
import com.nutritrack.app.domain.model.PlannedSport
import com.nutritrack.app.domain.model.UserProfile
import com.nutritrack.app.domain.repository.ActivityRepository
import com.nutritrack.app.domain.repository.BodyRepository
import com.nutritrack.app.domain.repository.DiaryRepository
import com.nutritrack.app.domain.repository.HealthRepository
import com.nutritrack.app.domain.repository.PlanRepository
import com.nutritrack.app.domain.repository.ProfileRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.LocalDate

data class DailySummary(
    val date: LocalDate,
    /** Profilo valido per questo giorno (il livello di attività può dipendere dal piano). */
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
    val plan: DayPlan? = null,
    /** Pasti fuori prenotati e non ancora registrati. */
    val plannedMeals: List<PlannedMeal> = emptyList(),
    /** Kcal e macro che i pasti prenotati tengono occupati. */
    val reserved: MacroTotals = MacroTotals.ZERO,
    /** Sport previsto dal piano e non ancora registrato. */
    val pendingSport: PlannedSport? = null,
    val pendingSportKcal: Double = 0.0,
) {
    val dayType: DayType get() = plan?.type ?: DayType.NORMAL

    /** Quanto resta per gli altri pasti, tolto ciò che è già prenotato fuori. */
    val restGap: MacroTotals get() = gap - reserved
    val restKcal: Double get() = energy.remainingToTarget - reserved.kcal

    /** Base per il menù consigliato: come [restGap] ma senza mai proporre il digiuno. */
    val menuBudget: MacroTotals
        get() {
            val kcal = DayPlanner.budgetForMenu(restGap, reserved.kcal, consumed.kcal, targets.kcal, profile.conditions)
            return restGap.copy(kcal = kcal)
        }

    /** Quanto manca per chiudere la giornata (kcal e macro); valori negativi = eccesso. */
    val gap: MacroTotals get() = targets.asMacros - consumed
}

class DailySummaryUseCase(
    private val profiles: ProfileRepository,
    private val diary: DiaryRepository,
    private val activities: ActivityRepository,
    private val body: BodyRepository,
    private val health: HealthRepository,
    private val plans: PlanRepository,
) {
    private data class DayPlanData(val plan: DayPlan?, val meals: List<PlannedMeal>, val water: Int)

    operator fun invoke(date: LocalDate): Flow<DailySummary?> = combine(
        profiles.observeProfile(),
        diary.observeDay(date),
        activities.observeDay(date),
        combine(plans.observePlan(date), plans.observeMeals(date), body.observeWater(date)) { p, m, w -> DayPlanData(p, m, w) },
        health.observeDay(date),
    ) { profile, entries, acts, planned, hc ->
        if (profile == null) return@combine null
        build(date, profile, entries, acts, planned.water, hc, planned.plan, planned.meals)
    }

    companion object {
        fun build(
            date: LocalDate,
            userProfile: UserProfile,
            entries: List<MealEntry>,
            acts: List<ActivityEntry>,
            water: Int,
            hc: HealthDaily?,
            plan: DayPlan? = null,
            plannedMeals: List<PlannedMeal> = emptyList(),
            today: LocalDate = LocalDate.now(),
        ): DailySummary {
            val profile = DayPlanner.effectiveProfile(userProfile, plan)
            val base = NutritionCalculator.computeTargets(profile)
            val sport = DayPlanner.exercise(plan, acts, profile.weightKg, date, today)
            val exercise = sport.kcal
            val stepsBonus = if (profile.healthConnectEnabled && hc != null) {
                ActivityCalculator.stepsBonusKcal(hc.steps, profile.activityLevel, sport.forSteps, profile.weightKg)
            } else {
                0.0
            }
            val consumed = entries.fold(MacroTotals.ZERO) { acc, e -> acc + e.macros }
            val targets = EnergyBalanceEngine.dailyTargets(base, exercise + stepsBonus, sport.forWater)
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
                plan = plan,
                plannedMeals = plannedMeals,
                reserved = DayPlanner.reserved(plannedMeals, entries, date, today),
                pendingSport = sport.pending,
                pendingSportKcal = sport.pendingKcal,
            )
        }
    }
}
