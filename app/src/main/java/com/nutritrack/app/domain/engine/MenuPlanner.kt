package com.nutritrack.app.domain.engine

import com.nutritrack.app.domain.model.FoodItem
import com.nutritrack.app.domain.model.HealthConditions
import com.nutritrack.app.domain.model.MacroTotals
import com.nutritrack.app.domain.model.MealSlot
import com.nutritrack.app.domain.model.PregnancyFoodSafety
import com.nutritrack.app.domain.model.Recipe
import com.nutritrack.app.domain.model.RecipeItem
import java.time.LocalDate
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Ricetta candidata con gli ingredienti già risolti. */
data class MenuCandidate(
    val key: String,
    val name: String,
    /** Vuoto = va bene per qualsiasi pasto. */
    val slots: Set<MealSlot>,
    val items: List<Portion>,
    val method: String?,
    /** Salvata dall'utente. */
    val mine: Boolean,
) {
    data class Portion(val item: RecipeItem, val step: Double)
}

data class MenuMeal(
    val slot: MealSlot,
    val key: String,
    val name: String,
    val items: List<RecipeItem>,
    val totals: MacroTotals,
    val method: String?,
    val mine: Boolean,
    /** Ci sono altre proposte per questa fascia. */
    val hasAlternatives: Boolean,
)

/**
 * Menù del giorno: per ogni fascia ancora aperta sceglie la ricetta (e la porzione) che meglio
 * avvicina i macro rimasti. Dopo ogni scelta ricalcola il resto, così il totale torna.
 */
object MenuPlanner {
    private const val ALTERNATIVES = 6
    private val SNACKS = setOf(MealSlot.MORNING_SNACK, MealSlot.AFTERNOON_SNACK)

    private fun weight(s: MealSlot): Double = when (s) {
        MealSlot.BREAKFAST -> 0.22
        MealSlot.MORNING_SNACK -> 0.07
        MealSlot.LUNCH -> 0.33
        MealSlot.AFTERNOON_SNACK -> 0.09
        MealSlot.DINNER -> 0.29
        MealSlot.EXTRA -> 0.0
    }

    /** Ricettario + pasti salvati, senza ciò che le condizioni dell'utente escludono. */
    fun candidates(foods: List<FoodItem>, saved: List<Recipe>, c: HealthConditions): List<MenuCandidate> {
        val base = foods.filter { !it.isCustom && it.barcode == null }.associateBy { it.name }
        val byId = foods.associateBy { it.id }
        fun allowed(f: FoodItem?, name: String): Boolean {
            if (c.allergens.isNotEmpty() && (f?.allergens == null || f.conflicts(c.allergens).isNotEmpty())) return false
            return !(c.pregnancy.isActive && PregnancyFoodSafety.warningFor(name) != null)
        }

        val book = RecipeBook.recipes.mapNotNull { r ->
            val items = r.ingredients.map { i ->
                val f = base[i.food] ?: return@mapNotNull null
                if (!allowed(f, f.name)) return@mapNotNull null
                MenuCandidate.Portion(RecipeItem(f.id, f.name, i.grams, f.macrosFor(i.grams)), i.step)
            }
            MenuCandidate("book:${r.name}", r.name, r.slots, items, r.method, mine = false)
        }
        val mine = saved.mapNotNull { r ->
            // Le stime dei pasti fuori (grammi = 0) non sono ricette da riproporre.
            if (r.items.isEmpty() || r.totals.kcal <= 0 || r.items.any { it.grams <= 0 }) return@mapNotNull null
            if (r.items.any { !allowed(byId[it.foodId], it.name) }) return@mapNotNull null
            MenuCandidate(
                "mine:${r.id}", r.name, r.defaultSlot?.let(::similarSlots).orEmpty(),
                r.items.map { MenuCandidate.Portion(it, 5.0) }, null, mine = true,
            )
        }
        return mine + book
    }

    private fun similarSlots(s: MealSlot): Set<MealSlot> = when (s) {
        in SNACKS -> SNACKS
        MealSlot.LUNCH, MealSlot.DINNER -> setOf(MealSlot.LUNCH, MealSlot.DINNER)
        else -> setOf(s)
    }

    /**
     * @param budget macro da riempire (kcal già al netto dei pasti fuori)
     * @param shifts quante volte l'utente ha chiesto un'altra proposta, per fascia
     */
    fun plan(
        budget: MacroTotals,
        dayTargetKcal: Double,
        slots: List<MealSlot>,
        candidates: List<MenuCandidate>,
        date: LocalDate,
        conditions: HealthConditions,
        shifts: Map<MealSlot, Int> = emptyMap(),
    ): List<MenuMeal> {
        if (budget.kcal < 100) return emptyList()
        // Con poche kcal meglio pochi pasti veri che tante briciole.
        val open = slots.filter { s ->
            when {
                s == MealSlot.EXTRA -> false
                s == MealSlot.MORNING_SNACK && budget.kcal < 900 && slots.size > 1 -> false
                s == MealSlot.AFTERNOON_SNACK && budget.kcal < 600 && slots.size > 1 -> false
                else -> true
            }
        }
        var left = budget
        val used = mutableSetOf<String>()
        val out = mutableListOf<MenuMeal>()
        open.forEachIndexed { i, slot ->
            val share = weight(slot) / open.drop(i).sumOf { weight(it) }
            // Nessun pasto da solo supera il 45% della giornata, anche se è l'unico rimasto.
            val f = if (left.kcal <= 0) 0.0 else min(share, 0.45 * dayTargetKcal / left.kcal)
            val target = left.scaled(f).positive()
            if (target.kcal < 60) return@forEachIndexed
            val ranked = candidates
                .filter { (it.slots.isEmpty() || slot in it.slots) && it.key !in used }
                .mapNotNull { fit(it, target, slot, date, conditions) }
                .sortedBy { it.second }
                .take(ALTERNATIVES)
            if (ranked.isEmpty()) return@forEachIndexed
            val pick = ranked[(shifts[slot] ?: 0) % ranked.size].first.copy(hasAlternatives = ranked.size > 1)
            used += pick.key
            left -= pick.totals
            out += pick
        }
        return out
    }

    private fun fit(
        c: MenuCandidate, target: MacroTotals, slot: MealSlot, date: LocalDate, cond: HealthConditions,
    ): Pair<MenuMeal, Double>? {
        var best: Pair<MenuMeal, Double>? = null
        var tenths = 5
        while (tenths <= 17) {
            val items = c.items.map { scale(it, tenths / 10.0) }
            val totals = items.fold(MacroTotals.ZERO) { a, i -> a + i.macros }
            // Tolleranza del 10% sul singolo pasto: le fasce successive recuperano.
            if (totals.kcal <= target.kcal * 1.10) {
                var s = GapFillerEngine.score(totals, target)
                val under = max(0.0, 1.0 - totals.kcal / target.kcal)
                s += 3.0 * under * under
                if (cond.limitSalt) s += max(0.0, totals.salt - 1.5) * 1.5
                if (cond.hasDiabetes) s += max(0.0, totals.sugars - 20.0) * 0.05
                if (best == null || s < best.second) {
                    best = MenuMeal(slot, c.key, c.name, items, totals, c.method, c.mine, false) to s
                }
            }
            tenths++
        }
        // Un po' di varietà: ogni giorno l'ordine cambia, ma lo stesso giorno la proposta resta ferma.
        val jitter = ((c.key.hashCode() * 31 + date.toEpochDay().toInt() * 7919) and 0xFF) / 255.0 * 0.6
        return best?.let { it.first to it.second + jitter - if (c.mine) 0.3 else 0.0 }
    }

    private fun scale(p: MenuCandidate.Portion, f: Double): RecipeItem {
        val g = max(p.step, (p.item.grams * f / p.step).roundToInt() * p.step)
        val k = if (p.item.grams > 0) g / p.item.grams else 1.0
        return p.item.copy(grams = g, macros = p.item.macros.scaled(k))
    }

    private fun MacroTotals.positive() = MacroTotals(
        max(0.0, kcal), max(0.0, protein), max(0.0, carbs), max(0.0, fat), max(0.0, fiber), max(0.0, sugars), max(0.0, salt),
    )
}
