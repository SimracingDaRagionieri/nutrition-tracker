package com.nutritrack.app.domain.usecase

import com.nutritrack.app.domain.engine.WeeklyBudget
import com.nutritrack.app.domain.engine.WeightForecast
import com.nutritrack.app.domain.engine.WeightForecaster
import com.nutritrack.app.domain.engine.WeightTrend
import com.nutritrack.app.domain.model.EnergyStatus
import com.nutritrack.app.domain.model.MacroTotals
import com.nutritrack.app.domain.model.UserProfile
import com.nutritrack.app.domain.repository.ActivityRepository
import com.nutritrack.app.domain.repository.BodyRepository
import com.nutritrack.app.domain.repository.DiaryRepository
import com.nutritrack.app.domain.repository.HealthRepository
import com.nutritrack.app.domain.repository.PlanRepository
import com.nutritrack.app.domain.repository.ProfileRepository
import com.nutritrack.app.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.first
import java.time.LocalDate

data class DayReport(
    val date: LocalDate,
    val logged: Boolean,
    val consumed: MacroTotals,
    val targetKcal: Double,
    val targetProtein: Double,
    val status: EnergyStatus,
    val waterMl: Int,
    val waterTargetMl: Int,
    val exerciseKcal: Double,
    val steps: Long?,
    /** Giorno di festa: kcal stimate, non registrate. */
    val estimated: Boolean = false,
)

data class PeriodReport(
    val from: LocalDate,
    val to: LocalDate,
    val profile: UserProfile,
    val days: List<DayReport>,
    val weightStart: Double?,
    val weightEnd: Double?,
    val forecast: WeightForecast?,
) {
    /** Giorni con dati, comprese le feste stimate: servono per le kcal. */
    private val loggedDays get() = days.filter { it.logged }
    /** Giorni registrati davvero: gli altri nutrienti si calcolano solo su questi. */
    private val recordedDays get() = loggedDays.filter { !it.estimated }
    val daysLogged: Int get() = recordedDays.size
    val holidayDays: Int get() = loggedDays.size - recordedDays.size
    val daysOnTarget: Int get() = recordedDays.count { it.status == EnergyStatus.ON_TARGET }
    val avgKcal: Double get() = loggedDays.map { it.consumed.kcal }.averageOrZero()
    val avgTargetKcal: Double get() = loggedDays.map { it.targetKcal }.averageOrZero()
    val avgProtein: Double get() = recordedDays.map { it.consumed.protein }.averageOrZero()
    val avgTargetProtein: Double get() = recordedDays.map { it.targetProtein }.averageOrZero()
    val avgCarbs: Double get() = recordedDays.map { it.consumed.carbs }.averageOrZero()
    val avgFat: Double get() = recordedDays.map { it.consumed.fat }.averageOrZero()
    val avgFiber: Double get() = recordedDays.map { it.consumed.fiber }.averageOrZero()
    val avgSugars: Double get() = recordedDays.map { it.consumed.sugars }.averageOrZero()
    val avgSalt: Double get() = recordedDays.map { it.consumed.salt }.averageOrZero()
    val avgWater: Double get() = days.filter { it.waterMl > 0 }.map { it.waterMl.toDouble() }.averageOrZero()
    val totalExercise: Double get() = days.sumOf { it.exerciseKcal }
    /** Kcal mangiate meno target, solo sui giorni registrati e già conclusi; le feste non pesano sul budget. */
    fun balanceKcal(today: LocalDate = LocalDate.now()): Double =
        recordedDays.filter { it.date.isBefore(today) }.sumOf { it.consumed.kcal - it.targetKcal }
    val weightChange: Double? get() = if (weightStart != null && weightEnd != null) weightEnd - weightStart else null
}

private fun List<Double>.averageOrZero() = if (isEmpty()) 0.0 else average()

/** Riepilogo di un periodo (settimana, mese): usato per la schermata Progressi e l'esportazione. */
class PeriodReportUseCase(
    private val profiles: ProfileRepository,
    private val diary: DiaryRepository,
    private val activities: ActivityRepository,
    private val body: BodyRepository,
    private val health: HealthRepository,
    private val plans: PlanRepository,
    private val settings: SettingsRepository,
) {
    suspend operator fun invoke(from: LocalDate, to: LocalDate): PeriodReport? {
        val profile = profiles.getProfile() ?: return null
        val entries = diary.entriesBetween(from, to).groupBy { it.date }
        val acts = activities.between(from, to).groupBy { it.date }
        val water = body.waterByDay(from, to)
        val hc = health.between(from, to).associateBy { it.date }
        val holidays = plans.observeHolidays().first()
        // Per ogni giorno serve anche il bilancio dei precedenti: è lo stesso target mostrato quel giorno.
        val before = from.minusDays(WeeklyBudget.SPREAD_DAYS.toLong())
        val balances = if (!settings.settings().weeklyBudgetEnabled || !WeeklyBudget.applies(profile)) emptyList()
        else DailySummaryUseCase.balances(
            profile, before, to, diary.entriesBetween(before, to), activities.between(before, to), plans.plansBetween(before, to),
            health.between(before, to), emptyList(), holidays,
        )
        val dayPlans = plans.plansBetween(from, to).associateBy { it.date }
        val days = generateSequence(from) { it.plusDays(1) }.takeWhile { !it.isAfter(to) }.map { d ->
            val holiday = holidays.firstOrNull { d in it }
            val s = DailySummaryUseCase.build(
                d, profile, entries[d].orEmpty(), acts[d].orEmpty(), water[d] ?: 0, hc[d], dayPlans[d],
                savedPrevious = balances.filter { it.date.isBefore(d) }, holiday = holiday,
            )
            DayReport(
                date = d,
                logged = holiday != null || entries[d].orEmpty().isNotEmpty(),
                consumed = s.consumed,
                targetKcal = s.targets.kcal,
                targetProtein = s.targets.protein,
                status = s.energy.status,
                waterMl = s.waterMl,
                waterTargetMl = s.targets.waterMl,
                // Solo sport registrato: quello previsto per oggi non è ancora stato fatto.
                exerciseKcal = acts[d].orEmpty().sumOf { it.kcal },
                steps = hc[d]?.steps,
                estimated = holiday != null,
            )
        }.toList()
        val weights = body.allWeights()
        val trend = WeightTrend.movingAverage(weights)
        val inRange = trend.filter { !it.date.isBefore(from) && !it.date.isAfter(to) }
        val forecast = if (profile.conditions.pregnancy.isActive) null
        else WeightForecaster.forecast(weights.filter { w -> !w.date.isAfter(to) && holidays.none { w.date in it } }, profile.targetWeightKg)
        return PeriodReport(
            from = from, to = to, profile = profile, days = days,
            weightStart = inRange.firstOrNull()?.movingAverage,
            weightEnd = inRange.lastOrNull()?.movingAverage,
            forecast = forecast,
        )
    }
}
