package com.nutritrack.app.domain.usecase

import com.nutritrack.app.domain.engine.ActivityCalculator
import com.nutritrack.app.domain.engine.DayPlanner
import com.nutritrack.app.domain.engine.EnergyBalanceEngine
import com.nutritrack.app.domain.engine.NutritionCalculator
import com.nutritrack.app.domain.engine.WeeklyBudget
import com.nutritrack.app.domain.model.ActivityEntry
import com.nutritrack.app.domain.model.DailyEnergy
import com.nutritrack.app.domain.model.DailyTargets
import com.nutritrack.app.domain.model.DayPlan
import com.nutritrack.app.domain.model.DayType
import com.nutritrack.app.domain.model.HealthDaily
import com.nutritrack.app.domain.model.Holiday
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
import com.nutritrack.app.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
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
    /** Giorni il cui sforo si sta recuperando oggi. */
    val recoveryFrom: List<LocalDate> = emptyList(),
    /** Giorno di festa: [consumed] comprende la stima e non c'è niente da registrare. */
    val holiday: Holiday? = null,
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
    private val settings: SettingsRepository,
) {
    private data class DayPlanData(val plan: DayPlan?, val meals: List<PlannedMeal>, val water: Int, val previous: List<WeeklyBudget.DayBalance>, val holiday: Holiday?)

    operator fun invoke(date: LocalDate): Flow<DailySummary?> = flow {
        if (date == LocalDate.now()) plans.materializeToday()
        emitAll(observe(date))
    }

    /** Bilanci dei giorni appena prima, da cui dipende l'eventuale recupero. */
    private fun previousDays(date: LocalDate): Flow<List<WeeklyBudget.DayBalance>> {
        val from = date.minusDays(WeeklyBudget.SPREAD_DAYS.toLong())
        val to = date.minusDays(1)
        return combine(
            profiles.observeProfile(), diary.observeBetween(from, to), activities.observeBetween(from, to), settings.observeSettings(),
            plans.observeHolidays(),
        ) { profile, entries, acts, set, holidays ->
            if (profile == null || !set.weeklyBudgetEnabled || !WeeklyBudget.applies(profile)) return@combine emptyList()
            balances(
                profile, from, to, entries, acts, plans.plansBetween(from, to), health.between(from, to),
                generateSequence(LocalDate.now()) { it.plusDays(1) }.takeWhile { !it.isAfter(to) }.toList().flatMap { plans.mealsFor(it) },
                holidays,
            )
        }
    }

    private fun observe(date: LocalDate): Flow<DailySummary?> = combine(
        profiles.observeProfile(),
        diary.observeDay(date),
        activities.observeDay(date),
        combine(plans.observePlan(date), plans.observeMeals(date), body.observeWater(date), previousDays(date), plans.observeHolidays()) { p, m, w, prev, h ->
            DayPlanData(p, m, w, prev, h.firstOrNull { date in it })
        },
        health.observeDay(date),
    ) { profile, entries, acts, planned, hc ->
        if (profile == null) return@combine null
        build(date, profile, entries, acts, planned.water, hc, planned.plan, planned.meals, planned.previous, planned.holiday)
    }

    companion object {
        /** Solo i giorni con pasti registrati (o prenotati, se non sono ancora finiti). Le feste non si recuperano. */
        fun balances(
            profile: UserProfile, from: LocalDate, to: LocalDate, entries: List<MealEntry>, acts: List<ActivityEntry>,
            plans: List<DayPlan>, health: List<HealthDaily>, meals: List<PlannedMeal>,
            holidays: List<Holiday> = emptyList(), today: LocalDate = LocalDate.now(),
        ): List<WeeklyBudget.DayBalance> =
            generateSequence(from) { it.plusDays(1) }.takeWhile { !it.isAfter(to) }.filter { d -> holidays.none { d in it } }.mapNotNull { d ->
                val s = build(
                    d, profile, entries.filter { it.date == d }, acts.filter { it.date == d }, 0, health.firstOrNull { it.date == d },
                    plans.firstOrNull { it.date == d }, meals.filter { it.date == d }, today = today,
                )
                val eaten = s.consumed.kcal + s.reserved.kcal
                if (eaten <= 0) null else WeeklyBudget.DayBalance(d, eaten, s.targets.kcal)
            }.toList()

        fun build(
            date: LocalDate,
            userProfile: UserProfile,
            entries: List<MealEntry>,
            acts: List<ActivityEntry>,
            water: Int,
            hc: HealthDaily?,
            savedPlan: DayPlan? = null,
            savedMeals: List<PlannedMeal> = emptyList(),
            savedPrevious: List<WeeklyBudget.DayBalance> = emptyList(),
            holiday: Holiday? = null,
            today: LocalDate = LocalDate.now(),
        ): DailySummary {
            // In festa piano, pasti prenotati e recuperi restano salvati ma non contano.
            val plan = savedPlan.takeIf { holiday == null }
            val plannedMeals = if (holiday == null) savedMeals else emptyList()
            val previous = if (holiday == null) savedPrevious else emptyList()
            val profile = DayPlanner.effectiveProfile(userProfile, plan)
            val base = NutritionCalculator.computeTargets(profile)
            val sport = DayPlanner.exercise(plan, acts, profile.weightKg, date, today)
            val exercise = sport.kcal
            val stepsBonus = if (profile.healthConnectEnabled && hc != null) {
                ActivityCalculator.stepsBonusKcal(hc.steps, profile.activityLevel, sport.forSteps, profile.weightKg)
            } else {
                0.0
            }
            val logged = entries.fold(MacroTotals.ZERO) { acc, e -> acc + e.macros }
            val consumed = holiday?.estimate(logged) ?: logged
            val fullTargets = EnergyBalanceEngine.dailyTargets(base, exercise + stepsBonus, sport.forWater)
            val recovery = if (previous.isEmpty() || !WeeklyBudget.applies(profile)) WeeklyBudget.Recovery.NONE
            else WeeklyBudget.recovery(date, fullTargets.kcal, NutritionCalculator.minimumKcal(profile, base.bmr), previous)
            val targets = WeeklyBudget.cut(fullTargets, recovery.kcal)
            val energy = EnergyBalanceEngine.dailyEnergy(base, exercise, stepsBonus, consumed, recovery.kcal)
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
                recoveryFrom = recovery.from,
                holiday = holiday,
            )
        }
    }
}
