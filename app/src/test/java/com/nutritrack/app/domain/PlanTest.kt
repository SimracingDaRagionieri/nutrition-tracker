package com.nutritrack.app.domain

import com.nutritrack.app.data.local.SeedData
import com.nutritrack.app.domain.engine.DayPlanner
import com.nutritrack.app.domain.engine.MenuCandidate
import com.nutritrack.app.domain.engine.MenuPlanner
import com.nutritrack.app.domain.engine.RecipeBook
import com.nutritrack.app.domain.model.ActivityEntry
import com.nutritrack.app.domain.model.ActivityLevel
import com.nutritrack.app.domain.model.ActivitySource
import com.nutritrack.app.domain.model.Allergen
import com.nutritrack.app.domain.model.ChoiceGroup
import com.nutritrack.app.domain.model.ChoiceUsage
import com.nutritrack.app.domain.model.DayPlan
import com.nutritrack.app.domain.model.DayType
import com.nutritrack.app.domain.model.DiabetesType
import com.nutritrack.app.domain.model.EatingOut
import com.nutritrack.app.domain.model.FoodItem
import com.nutritrack.app.domain.model.Goal
import com.nutritrack.app.domain.model.Festivities
import com.nutritrack.app.domain.model.HealthConditions
import com.nutritrack.app.domain.model.Holiday
import com.nutritrack.app.domain.model.HealthDaily
import com.nutritrack.app.domain.model.Intensity
import com.nutritrack.app.domain.model.MacroTotals
import com.nutritrack.app.domain.model.MealEntry
import com.nutritrack.app.domain.model.MealSlot
import com.nutritrack.app.domain.model.PlannedMeal
import com.nutritrack.app.domain.model.PlannedSport
import com.nutritrack.app.domain.model.PregnancyStatus
import com.nutritrack.app.domain.model.Sex
import com.nutritrack.app.domain.model.SportType
import com.nutritrack.app.domain.model.UserProfile
import com.nutritrack.app.domain.model.byFrequency
import com.nutritrack.app.domain.usecase.DailySummary
import com.nutritrack.app.domain.usecase.DailySummaryUseCase
import com.nutritrack.app.domain.engine.WeeklyBudget
import com.nutritrack.app.domain.engine.HabitFinder
import com.nutritrack.app.domain.engine.NutritionCalculator
import com.nutritrack.app.domain.model.Recipe
import com.nutritrack.app.domain.model.orderTips
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import kotlin.math.abs

class PlanTest {
    private val today = LocalDate.of(2026, 12, 23)
    private val me = UserProfile(
        sex = Sex.MALE, age = 38, heightCm = 178.0, weightKg = 85.0, bodyFatPct = null,
        activityLevel = ActivityLevel.LIGHT, goal = Goal.LOSS, goalAdjustmentKcal = -300, healthConnectEnabled = true,
    )
    private val gym = PlannedSport(SportType.FUNCTIONAL, Intensity.MODERATE, 60)
    private val sportDay = DayPlan(today, DayType.SPORT, gym)

    private val foods: List<FoodItem> = SeedData.foods.mapIndexed { i, f ->
        FoodItem(
            i + 1L, f.name, null, null, f.kcal100, f.protein100, f.carbs100, f.fat100, f.fiber100, f.servingG,
            isCustom = false, isFavorite = false, sugars100 = f.sugars100, salt100 = f.salt100, allergens = Allergen.decode(f.allergens),
        )
    }

    private fun candidates(c: HealthConditions = HealthConditions()): List<MenuCandidate> = MenuPlanner.candidates(foods, emptyList(), c)

    private fun out(kind: EatingOut, slot: MealSlot = kind.defaultSlot) = PlannedMeal(1, today, slot, kind, kind.label, kind.macros)

    private fun entry(slot: MealSlot, kcal: Double) = MealEntry(1, today, slot, null, "x", 100.0, MacroTotals(kcal = kcal))

    private fun activity(type: SportType, kcal: Double, min: Int = 60) =
        ActivityEntry(1, today, type, min, Intensity.MODERATE, kcal, ActivitySource.MET)

    private fun day(
        plan: DayPlan? = null, acts: List<ActivityEntry> = emptyList(), entries: List<MealEntry> = emptyList(),
        meals: List<PlannedMeal> = emptyList(), steps: Long? = null, date: LocalDate = today, profile: UserProfile = me,
        previous: List<WeeklyBudget.DayBalance> = emptyList(), holiday: Holiday? = null,
    ): DailySummary = DailySummaryUseCase.build(
        date, profile, entries, acts, 0, steps?.let { HealthDaily(date, it, 0.0) }, plan, meals, previous, holiday, today,
    )

    private fun menu(s: DailySummary, hour: Int = 7, picks: Map<MealSlot, String> = emptyMap()) = MenuPlanner.plan(
        s.menuBudget, s.targets.kcal,
        DayPlanner.openSlots(s.entries.values.flatten(), s.plannedMeals, s.date, today, hour),
        candidates(s.profile.conditions), s.date, s.profile.conditions, picks,
    )

    @Test
    fun dayTypeChangesTarget() {
        val normal = day()
        val sedentary = day(DayPlan(today, DayType.SEDENTARY))
        val sport = day(sportDay)
        assertTrue(sedentary.targets.kcal < normal.targets.kcal)
        assertEquals(normal.targets.kcal + 7.0 * 85, sport.targets.kcal, 1.0)
        assertEquals(normal.targets.kcal, day(DayPlan(today, DayType.NORMAL)).targets.kcal, 0.01)
    }

    @Test
    fun plannedSportIsNeverAddedToLoggedSport() {
        val planned = 7.0 * 85
        // Fatto davvero, con kcal diverse: vale quello registrato.
        assertEquals(400.0, day(sportDay, listOf(activity(SportType.FUNCTIONAL, 400.0))).energy.exerciseKcal, 0.01)
        // Attività diversa più piccola: resta il previsto, non la somma.
        assertEquals(planned, day(sportDay, listOf(activity(SportType.WALKING, 100.0))).energy.exerciseKcal, 0.01)
        // Attività diversa più grande: vale solo quella.
        assertEquals(800.0, day(sportDay, listOf(activity(SportType.RUNNING, 800.0))).energy.exerciseKcal, 0.01)
    }

    @Test
    fun plannedRunDoesNotAlsoCountItsSteps() {
        val run = DayPlan(today, DayType.SPORT, PlannedSport(SportType.RUNNING, Intensity.MODERATE, 60))
        // 6500 passi di base + 9600 della corsa prevista: nessun bonus.
        assertEquals(0.0, day(run, steps = 16_100).energy.stepsBonusKcal, 0.01)
    }

    @Test
    fun missedSportDoesNotCountForPastDays() {
        val yesterday = today.minusDays(1)
        val s = day(sportDay.copy(date = yesterday), date = yesterday)
        assertEquals(0.0, s.energy.exerciseKcal, 0.01)
    }

    @Test
    fun eatingOutReservesCaloriesOnce() {
        val pizza = out(EatingOut.PIZZERIA)
        val s = day(meals = listOf(pizza))
        assertEquals(s.targets.kcal - 1550, s.restKcal, 1.0)
        // Metà cena già registrata a mano: la riserva si dimezza, il resto della giornata non cambia.
        val half = day(meals = listOf(pizza), entries = listOf(entry(MealSlot.DINNER, 775.0)))
        assertEquals(775.0, half.reserved.kcal, 0.01)
        assertEquals(s.restKcal, half.restKcal, 0.01)
        // Il pranzo invece non tocca la riserva della cena.
        assertEquals(1550.0, day(meals = listOf(pizza), entries = listOf(entry(MealSlot.LUNCH, 600.0))).reserved.kcal, 0.01)
        // Un giorno passato non riserva più nulla.
        assertEquals(0.0, day(meals = listOf(pizza), date = today.minusDays(1)).reserved.kcal, 0.01)
    }

    @Test
    fun hugeDinnerNeverSuggestsFasting() {
        val s = day(meals = listOf(out(EatingOut.AYCE_JAPAN)), plan = DayPlan(today, DayType.SEDENTARY))
        assertTrue(s.menuBudget.kcal >= s.targets.kcal * 0.25 - 0.01)
        assertTrue(menu(s).isNotEmpty())
        val diabetic = me.copy(conditions = HealthConditions(diabetes = DiabetesType.TYPE_2))
        val d = day(meals = listOf(out(EatingOut.AYCE_JAPAN)), profile = diabetic)
        assertTrue(d.menuBudget.kcal >= d.targets.kcal * 0.5 - 0.01)
    }

    @Test
    fun menuFillsTheDay() {
        listOf(day(), day(DayPlan(today, DayType.SEDENTARY)), day(sportDay)).forEach { s ->
            val m = menu(s)
            val t = m.fold(MacroTotals.ZERO) { a, x -> a + x.totals }
            println("${s.dayType} target ${s.targets.asMacros} menu $t\n  " + m.joinToString("\n  ") { "${it.slot.label}: ${it.name} ${it.totals.kcal.toInt()}" })
            assertEquals(5, m.size)
            assertEquals(s.targets.kcal, t.kcal, s.targets.kcal * 0.12)
            assertTrue(t.protein > s.targets.protein * 0.8)
            assertEquals(m.size, m.map { it.key }.toSet().size)
        }
    }

    @Test
    fun menuLeavesRoomForDinnerOut() {
        val s = day(meals = listOf(out(EatingOut.PIZZERIA)))
        val m = menu(s)
        println("pizzeria: resto ${s.restKcal}\n  " + m.joinToString("\n  ") { "${it.slot.label}: ${it.name} ${it.totals}" })
        assertFalse(m.any { it.slot == MealSlot.DINNER })
        assertTrue(m.sumOf { it.totals.kcal } <= s.menuBudget.kcal * 1.1)
    }

    @Test
    fun menuSkipsPastAndLoggedSlots() {
        val s = day(entries = listOf(entry(MealSlot.BREAKFAST, 400.0)))
        assertEquals(listOf(MealSlot.AFTERNOON_SNACK, MealSlot.DINNER), menu(s, hour = 17).map { it.slot })
        assertEquals(MealSlot.DINNER, menu(s, hour = 21).single().slot)
        assertTrue(DayPlanner.openSlots(emptyList(), emptyList(), today.minusDays(1), today, 7).isEmpty())
    }

    @Test
    fun menuAlternativeChangesOnlyOnRequest() {
        val s = day()
        assertEquals(menu(s).map { it.key }, menu(s).map { it.key })
        val lunch = menu(s).first { it.slot == MealSlot.LUNCH }
        val changed = menu(s, picks = mapOf(MealSlot.LUNCH to lunch.nextKey!!))
        assertEquals(lunch.nextKey, changed.first { it.slot == MealSlot.LUNCH }.key)
        assertNotEquals(lunch.key, lunch.nextKey)
    }

    @Test
    fun recipesRespectConditions() {
        val all = candidates()
        assertEquals("ingrediente mancante negli alimenti di base", RecipeBook.recipes.size, all.size)
        val gf = candidates(HealthConditions(allergens = setOf(Allergen.GLUTEN, Allergen.MILK)))
        val banned = foods.filter { it.conflicts(setOf(Allergen.GLUTEN, Allergen.MILK)).isNotEmpty() }.map { it.id }.toSet()
        assertTrue(gf.isNotEmpty() && gf.none { c -> c.items.any { it.item.foodId in banned } })
        val preg = candidates(HealthConditions(pregnancy = PregnancyStatus.TRIMESTER_2))
        assertTrue(preg.none { c -> c.items.any { "Bresaola" in it.item.name } })
    }

    @Test
    fun eatingOutEstimatesAreCoherent() {
        EatingOut.entries.forEach { e ->
            val m = e.macros
            val sum = m.protein * 4 + m.carbs * 4 + m.fat * 9 + e.alcoholG * 7
            assertTrue("${e.name}: $sum vs ${m.kcal}", abs(sum - m.kcal) <= m.kcal * 0.05)
            assertTrue(e.name, m.sugars <= m.carbs)
            // Dove c'è alcol l'avviso in gravidanza non può mancare.
            if (e.alcoholG > 0) assertTrue(e.name, e.pregnancyNote.orEmpty().contains("alcol"))
        }
        assertTrue(EatingOut.AYCE_JAPAN.warnings(HealthConditions(allergens = setOf(Allergen.FISH))).any { it.second })
    }

    @Test
    fun mostUsedChoicesComeFirst() {
        val usage = listOf(
            ChoiceUsage(ChoiceGroup.SPORT, "YOGA", 2, 10), ChoiceUsage(ChoiceGroup.SPORT, "RUNNING", 5, 1),
            ChoiceUsage(ChoiceGroup.SPORT, "SWIMMING", 2, 20), ChoiceUsage(ChoiceGroup.WATER, "WEIGHTS", 99, 99),
        )
        val o = SportType.entries.byFrequency(usage, ChoiceGroup.SPORT) { it.name }
        assertEquals(listOf(SportType.RUNNING, SportType.SWIMMING, SportType.YOGA, SportType.FUNCTIONAL), o.take(4))
        assertEquals(SportType.entries.size, o.size)
    }

    private fun over(daysAgo: Long, kcal: Double) = WeeklyBudget.DayBalance(today.minusDays(daysAgo), 2200 + kcal, 2200.0)

    @Test
    fun excessIsRecoveredGently() {
        val full = day()
        val s = day(previous = listOf(over(1, 1000.0)))
        assertEquals(200.0, s.energy.recoveryKcal, 0.01)
        assertEquals(full.targets.kcal - 200, s.targets.kcal, 0.01)
        assertEquals(s.targets.kcal, s.energy.dynamicTargetKcal, 0.01)
        assertEquals(full.targets.protein, s.targets.protein, 0.01)
        assertEquals(listOf(today.minusDays(1)), s.recoveryFrom)
        // Uno sforo enorme resta nei limiti; uno vecchio, piccolo o già compensato non conta.
        assertTrue(day(previous = (1L..5L).map { over(it, 3000.0) }).energy.recoveryKcal <= WeeklyBudget.MAX_CUT_KCAL)
        assertEquals(0.0, day(previous = listOf(over(6, 3000.0))).energy.recoveryKcal, 0.0)
        assertEquals(0.0, day(previous = listOf(over(1, 60.0))).energy.recoveryKcal, 0.0)
        assertEquals(0.0, day(previous = listOf(over(2, 1000.0), over(1, -1000.0))).energy.recoveryKcal, 0.0)
        // Chi ha solo mangiato meno non deve mangiare di più.
        assertEquals(0.0, day(previous = listOf(over(1, -500.0))).energy.recoveryKcal, 0.0)
    }

    @Test
    fun recoveryRespectsSafetyLimits() {
        val previous = (1L..5L).map { over(it, 3000.0) }
        listOf(
            HealthConditions(diabetes = DiabetesType.TYPE_2),
            HealthConditions(pregnancy = PregnancyStatus.entries.first { it.isActive }),
        ).forEach { assertEquals(0.0, day(profile = me.copy(conditions = it), previous = previous).energy.recoveryKcal, 0.0) }
        // Target già vicino al minimo: non si scende sotto.
        val low = me.copy(sex = Sex.FEMALE, weightKg = 52.0, heightCm = 160.0, goalAdjustmentKcal = -800)
        val sedentary = DayPlan(today, DayType.SEDENTARY)
        val s = day(sedentary, profile = low, previous = previous)
        val floor = NutritionCalculator.minimumKcal(low, s.baseTargets.bmr)
        assertTrue("${s.targets.kcal} < $floor", s.targets.kcal >= minOf(floor, day(sedentary, profile = low).targets.kcal) - 0.01)
    }

    @Test
    fun repeatedMealIsProposedOnce() {
        fun meal(daysAgo: Long, grams: Double) = listOf("Skyr", "Fiocchi d'avena").map {
            MealEntry(0, today.minusDays(daysAgo), MealSlot.BREAKFAST, null, it, grams, MacroTotals(kcal = grams))
        }
        val twice = meal(3, 100.0) + meal(2, 100.0)
        assertTrue(HabitFinder.find(twice, emptyList(), emptySet()).isEmpty())
        val h = HabitFinder.find(twice + meal(1, 150.0), emptyList(), emptySet()).single()
        assertEquals(3, h.times)
        assertEquals(150.0, h.items.first().grams, 0.0)
        assertTrue(HabitFinder.find(twice + meal(1, 150.0), emptyList(), setOf(h.signature)).isEmpty())
        val saved = Recipe(1, "Colazione", MealSlot.BREAKFAST, h.items.reversed())
        assertTrue(HabitFinder.find(twice + meal(1, 150.0), listOf(saved), emptySet()).isEmpty())
    }

    @Test
    fun everyVenueHasOrderTips() = EatingOut.entries.forEach {
        val t = it.orderTips(HealthConditions())
        assertTrue(it.name, t.better.isNotEmpty() && t.heavier.isNotEmpty())
        // Con una gravidanza niente pesce crudo tra i consigli.
        val safe = it.orderTips(HealthConditions(pregnancy = PregnancyStatus.entries.first { p -> p.isPregnant }))
        assertTrue(it.name, safe.better.none { x -> x.contains("sashimi", true) })
    }

    @Test
    fun holidayFillsUpToEstimate() {
        val xmas = Holiday(1, "Natale", today, today.plusDays(6))
        val s = day(sportDay, meals = listOf(out(EatingOut.PIZZERIA)), previous = listOf(over(1, 1000.0)), holiday = xmas)
        assertEquals(3000.0, s.consumed.kcal, 0.01)
        assertEquals(3000.0, s.consumed.run { protein * 4 + carbs * 4 + fat * 9 }, 1.0)
        assertEquals(0.0, s.reserved.kcal + s.energy.recoveryKcal + s.energy.exerciseKcal, 0.0)
        // Una registrazione parziale non si somma alla stima; una più alta vince.
        assertEquals(3000.0, day(entries = listOf(entry(MealSlot.LUNCH, 1200.0)), holiday = xmas).consumed.kcal, 0.01)
        assertEquals(3500.0, day(entries = listOf(entry(MealSlot.LUNCH, 3500.0)), holiday = xmas).consumed.kcal, 0.01)
    }

    @Test
    fun festivitiesAreProposedInTime() {
        assertEquals(LocalDate.of(2024, 3, 31), Festivities.easter(2024))
        assertEquals(LocalDate.of(2025, 4, 20), Festivities.easter(2025))
        assertEquals(LocalDate.of(2027, 3, 28), Festivities.easter(2027))
        assertEquals(LocalDate.of(2038, 4, 25), Festivities.easter(2038))
        val xmas = Festivities.suggestion(LocalDate.of(2026, 12, 25), emptyList(), emptySet())!!
        assertEquals(LocalDate.of(2026, 12, 24), xmas.start)
        assertEquals(LocalDate.of(2026, 12, 30), xmas.end)
        assertEquals(null, Festivities.suggestion(LocalDate.of(2026, 12, 25), listOf(xmas), emptySet()))
        assertEquals(null, Festivities.suggestion(LocalDate.of(2026, 12, 25), emptyList(), setOf(Festivities.key(xmas))))
        assertEquals(null, Festivities.suggestion(LocalDate.of(2026, 12, 1), emptyList(), emptySet()))
        assertEquals("Pasqua", Festivities.suggestion(LocalDate.of(2027, 3, 22), emptyList(), emptySet())?.name)
    }
}
