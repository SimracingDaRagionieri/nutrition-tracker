package com.nutritrack.app.domain.usecase

import com.nutritrack.app.domain.engine.DayPlanner
import com.nutritrack.app.domain.engine.MenuMeal
import com.nutritrack.app.domain.engine.MenuPlanner
import com.nutritrack.app.domain.model.FoodItem
import com.nutritrack.app.domain.model.MenuPick
import com.nutritrack.app.domain.model.Recipe
import com.nutritrack.app.domain.model.RecipeItem
import com.nutritrack.app.domain.repository.DiaryRepository
import com.nutritrack.app.domain.repository.FoodRepository
import com.nutritrack.app.domain.repository.PlanRepository
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.LocalTime

/** Menù di un giorno: lo stesso per schermata Oggi, widget e lista della spesa. */
class MenuBuilder(
    private val summaries: DailySummaryUseCase,
    private val foods: FoodRepository,
    private val diary: DiaryRepository,
    private val plans: PlanRepository,
) {
    fun build(
        s: DailySummary, foods: List<FoodItem>, saved: List<Recipe>, picks: List<MenuPick>,
        avoid: Set<String> = emptySet(), today: LocalDate = LocalDate.now(), hour: Int = LocalTime.now().hour,
    ): List<MenuMeal> = if (s.holiday != null) emptyList() else MenuPlanner.plan(
        budget = s.menuBudget,
        dayTargetKcal = s.targets.kcal,
        slots = DayPlanner.openSlots(s.entries.values.flatten(), s.plannedMeals, s.date, today, hour),
        candidates = MenuPlanner.candidates(foods, saved, s.profile.conditions),
        date = s.date,
        conditions = s.profile.conditions,
        picks = picks.associate { it.slot to it.key },
        avoid = avoid,
    )

    suspend fun forDay(s: DailySummary, avoid: Set<String> = emptySet()): List<MenuMeal> =
        build(s, foods.observeAll().first(), diary.observeRecipes().first(), plans.observePicks(s.date).first(), avoid)

    /** Ingredienti dei prossimi [days] giorni; le ricette usate restano fissate nei rispettivi giorni. */
    suspend fun ingredientsFor(from: LocalDate, days: Int): List<RecipeItem> {
        val out = mutableListOf<RecipeItem>()
        var previous = emptySet<String>()
        repeat(days) { i ->
            val s = summaries(from.plusDays(i.toLong())).first() ?: return@repeat
            val menu = forDay(s, previous)
            plans.savePicks(menu.map { MenuPick(s.date, it.slot, it.key) })
            out += menu.flatMap { it.items }
            previous = menu.map { it.key }.toSet()
        }
        return out
    }
}
