package com.nutritrack.app.domain

import com.nutritrack.app.domain.engine.ActivityCalculator
import com.nutritrack.app.domain.engine.EnergyBalanceEngine
import com.nutritrack.app.domain.engine.GapFillerEngine
import com.nutritrack.app.domain.engine.NutritionCalculator
import com.nutritrack.app.domain.engine.WeightTrend
import com.nutritrack.app.domain.model.ActivityEntry
import com.nutritrack.app.domain.model.ActivityLevel
import com.nutritrack.app.domain.model.ActivitySource
import com.nutritrack.app.domain.model.EnergyStatus
import com.nutritrack.app.domain.model.FoodItem
import com.nutritrack.app.domain.model.Goal
import com.nutritrack.app.domain.model.Intensity
import com.nutritrack.app.domain.model.MacroTotals
import com.nutritrack.app.domain.model.Sex
import com.nutritrack.app.domain.model.SportType
import com.nutritrack.app.domain.model.TargetOverrides
import com.nutritrack.app.domain.model.UserProfile
import com.nutritrack.app.domain.model.WeightEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class EngineTest {

    private val male = UserProfile(
        sex = Sex.MALE, age = 30, heightCm = 180.0, weightKg = 80.0, bodyFatPct = null,
        activityLevel = ActivityLevel.MODERATE, goal = Goal.LOSS, goalAdjustmentKcal = -500,
    )

    @Test
    fun mifflinStJeor() {
        // 10*80 + 6.25*180 - 5*30 + 5 = 1780
        assertEquals(1780.0, NutritionCalculator.bmr(male), 0.01)
        assertEquals(1780.0 * 1.55, NutritionCalculator.tdee(male), 0.01)
    }

    @Test
    fun katchMcArdleWhenBodyFatPresent() {
        val p = male.copy(bodyFatPct = 20.0)
        // 370 + 21.6 * 64 = 1752.4
        assertEquals(1752.4, NutritionCalculator.bmr(p), 0.01)
        assertTrue(NutritionCalculator.computeTargets(p).usedKatchMcArdle)
    }

    @Test
    fun targetsAreConsistent() {
        val t = NutritionCalculator.computeTargets(male)
        assertEquals((1780 * 1.55 - 500).toInt().toDouble(), t.kcal.toDouble(), 1.0)
        assertEquals(160, t.proteinG) // 2.0 g/kg
        val kcalFromMacros = t.proteinG * 4 + t.carbsG * 4 + t.fatG * 9
        assertEquals(t.kcal.toDouble(), kcalFromMacros.toDouble(), 6.0)
        assertEquals(2800, t.waterMl)
    }

    @Test
    fun recompHasHighProtein() {
        val t = NutritionCalculator.computeTargets(male.copy(goal = Goal.RECOMP, goalAdjustmentKcal = -200))
        assertEquals(176, t.proteinG) // 2.2 g/kg
    }

    @Test
    fun safetyFloorApplied() {
        val small = UserProfile(Sex.FEMALE, 60, 150.0, 45.0, null, ActivityLevel.SEDENTARY, Goal.LOSS, -500)
        val t = NutritionCalculator.computeTargets(small)
        assertTrue(t.clampedToFloor)
        assertTrue(t.kcal >= 1200)
    }

    @Test
    fun overridesWin() {
        val t = NutritionCalculator.computeTargets(male.copy(overrides = TargetOverrides(kcal = 2000, proteinG = 180)))
        assertEquals(2000, t.kcal)
        assertEquals(180, t.proteinG)
    }

    @Test
    fun metNetRemovesRestingComponent() {
        // (8 - 1) * 80 * 1h = 560
        assertEquals(560.0, ActivityCalculator.netKcal(SportType.FUNCTIONAL, Intensity.MODERATE, 60, 80.0), 0.01)
    }

    @Test
    fun stepsBonusAvoidsDoubleCounting() {
        val walk = ActivityEntry(1, LocalDate.now(), SportType.WALKING, 30, Intensity.MODERATE, 100.0, ActivitySource.MET)
        // 12000 passi - 9000 baseline - 30*105 camminata = -150 → nessun bonus
        assertEquals(0.0, ActivityCalculator.stepsBonusKcal(12000, ActivityLevel.MODERATE, listOf(walk), 80.0), 0.001)
        assertTrue(ActivityCalculator.stepsBonusKcal(14000, ActivityLevel.MODERATE, emptyList(), 80.0) > 0)
    }

    @Test
    fun energyStatus() {
        assertEquals(EnergyStatus.ON_TARGET, EnergyBalanceEngine.status(2050.0, 2000.0))
        assertEquals(EnergyStatus.DEFICIT, EnergyBalanceEngine.status(1500.0, 2000.0))
        assertEquals(EnergyStatus.SURPLUS, EnergyBalanceEngine.status(2400.0, 2000.0))
    }

    @Test
    fun exerciseKcalGoMostlyToCarbs() {
        val base = NutritionCalculator.computeTargets(male)
        val d = EnergyBalanceEngine.dailyTargets(base, 400.0, emptyList())
        assertEquals(base.carbsG + 70.0, d.carbs, 0.01)
        assertEquals(base.proteinG + 20.0, d.protein, 0.01)
        assertEquals(base.kcal + 400.0, d.kcal, 0.01)
    }

    @Test
    fun movingAverage() {
        val d0 = LocalDate.of(2026, 1, 1)
        val pts = WeightTrend.movingAverage((0L..9L).map { WeightEntry(d0.plusDays(it), 80.0 - it * 0.1) })
        assertEquals(80.0, pts.first().movingAverage, 0.001)
        // ultimo: media di 9..3 → 80 - 0.6 = 79.4
        assertEquals(79.4, pts.last().movingAverage, 0.001)
    }

    @Test
    fun gapFillerSuggestsProteinFood() {
        val foods = listOf(
            FoodItem(1, "Petto di pollo", null, null, 100.0, 23.3, 0.0, 0.8, 0.0, 150.0, false, false),
            FoodItem(2, "Riso", null, null, 350.0, 8.0, 78.0, 0.6, 1.0, 80.0, false, false),
            FoodItem(3, "Olio", null, null, 884.0, 0.0, 0.0, 100.0, 0.0, 10.0, false, false),
            FoodItem(4, "Yogurt greco 0%", null, null, 57.0, 10.0, 4.0, 0.0, 0.0, 170.0, false, false),
        )
        val gap = MacroTotals(kcal = 300.0, protein = 45.0, carbs = 10.0, fat = 3.0, fiber = 0.0)
        val s = GapFillerEngine.suggest(gap, foods)
        assertTrue(s.isNotEmpty())
        val best = s.first()
        assertTrue(best.totals.kcal <= 300.0 * 1.03)
        assertTrue(best.totals.protein >= 30.0)
    }
}

class ConditionsTest {
    private val woman = UserProfile(
        sex = Sex.FEMALE, age = 32, heightCm = 165.0, weightKg = 62.0, bodyFatPct = null,
        activityLevel = ActivityLevel.LIGHT, goal = Goal.LOSS, goalAdjustmentKcal = -500,
    )

    @Test
    fun pregnancyRemovesDeficit() {
        val base = NutritionCalculator.computeTargets(woman)
        val t2 = NutritionCalculator.computeTargets(
            woman.copy(conditions = com.nutritrack.app.domain.model.HealthConditions(pregnancy = com.nutritrack.app.domain.model.PregnancyStatus.TRIMESTER_2)),
        )
        assertEquals((base.tdee + 340).toInt().toDouble(), t2.kcal.toDouble(), 1.0)
        assertTrue(t2.carbsG >= 175)
        assertEquals(base.waterMl + 300, t2.waterMl)
        assertTrue(t2.adaptations.isNotEmpty())
    }

    @Test
    fun kidneyCapsProtein() {
        val t = NutritionCalculator.computeTargets(
            woman.copy(goal = Goal.RECOMP, goalAdjustmentKcal = -200, conditions = com.nutritrack.app.domain.model.HealthConditions(kidneyDisease = true)),
        )
        assertTrue(t.proteinG <= (0.8 * 62).toInt() + 1)
    }

    @Test
    fun diabetesFiberAndSugars() {
        val t = NutritionCalculator.computeTargets(
            woman.copy(conditions = com.nutritrack.app.domain.model.HealthConditions(diabetes = com.nutritrack.app.domain.model.DiabetesType.TYPE_2)),
        )
        assertTrue(t.fiberG >= 30)
        assertEquals((t.kcal * 0.10 / 4).toInt().toDouble(), t.sugarsMaxG.toDouble(), 1.0)
        assertTrue(t.carbsG >= 130)
    }

    @Test
    fun allergenConflicts() {
        val pasta = FoodItem(1, "Pasta", null, null, 353.0, 13.0, 71.0, 1.5, 3.0, 80.0, false, false,
            allergens = setOf(com.nutritrack.app.domain.model.Allergen.GLUTEN))
        assertEquals(setOf(com.nutritrack.app.domain.model.Allergen.GLUTEN), pasta.conflicts(setOf(com.nutritrack.app.domain.model.Allergen.GLUTEN, com.nutritrack.app.domain.model.Allergen.MILK)))
        assertEquals(setOf(com.nutritrack.app.domain.model.Allergen.MILK), com.nutritrack.app.domain.model.Allergen.fromOffTags(listOf("en:milk")))
    }

    @Test
    fun forecastFindsTrend() {
        val d0 = LocalDate.of(2026, 1, 1)
        val entries = (0L..20L).map { WeightEntry(d0.plusDays(it), 80.0 - it * 0.07) }
        val f = com.nutritrack.app.domain.engine.WeightForecaster.forecast(entries, targetKg = 78.0)!!
        assertEquals(-0.49, f.weeklyKg, 0.01)
        assertTrue(f.targetDate != null && f.targetDate!!.isAfter(d0.plusDays(20)))
    }
}
