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
    /** Prossima proposta per questa fascia; null = non ce ne sono altre. */
    val nextKey: String?,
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
            MenuCandidate("book:${r.name}", r.name, r.slots, items, r.method, mine = saved.any { it.sameAs(r.name, items) })
        }
        val mine = saved.mapNotNull { r ->
            // Una ricetta del ricettario salvata tra i preferiti non va proposta due volte.
            if (book.any { r.sameAs(it.name, it.items) }) return@mapNotNull null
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

    private fun Recipe.sameAs(bookName: String, bookItems: List<MenuCandidate.Portion>) =
        name == bookName && items.map { it.name }.toSet() == bookItems.map { it.item.name }.toSet()

    private fun similarSlots(s: MealSlot): Set<MealSlot> = when (s) {
        in SNACKS -> SNACKS
        MealSlot.LUNCH, MealSlot.DINNER -> setOf(MealSlot.LUNCH, MealSlot.DINNER)
        else -> setOf(s)
    }

    /**
     * @param budget macro da riempire (kcal già al netto dei pasti fuori)
     * @param picks ricette già scelte dall'utente o fissate dalla lista della spesa
     * @param avoid ricette dei giorni vicini, da non ripetere se c'è di meglio
     */
    fun plan(
        budget: MacroTotals,
        dayTargetKcal: Double,
        slots: List<MealSlot>,
        candidates: List<MenuCandidate>,
        date: LocalDate,
        conditions: HealthConditions,
        picks: Map<MealSlot, String> = emptyMap(),
        avoid: Set<String> = emptySet(),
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
        fun reservedKeys(s: MealSlot) = picks.filterKeys { it != s && it in open }.values
        open.forEachIndexed { i, slot ->
            val share = weight(slot) / open.drop(i).sumOf { weight(it) }
            // Nessun pasto da solo supera il 45% della giornata, anche se è l'unico rimasto.
            val f = if (left.kcal <= 0) 0.0 else min(share, 0.45 * dayTargetKcal / left.kcal)
            val target = left.scaled(f).positive()
            if (target.kcal < 60) return@forEachIndexed
            val ranked = candidates
                .filter { (it.slots.isEmpty() || slot in it.slots) && it.key !in used && it.key !in reservedKeys(slot) }
                .mapNotNull { fit(it, target, slot, date, conditions) }
                .sortedBy { it.second + if (it.first.key in avoid) 0.8 else 0.0 }
                .take(ALTERNATIVES)
                .map { it.first }
            // Una ricetta già fissata vale anche se non è più tra le prime, purché stia nelle kcal.
            val chosen = picks[slot]?.let { k ->
                candidates.firstOrNull { it.key == k && it.key !in used }?.let { fit(it, target, slot, date, conditions)?.first }
            } ?: ranked.firstOrNull() ?: return@forEachIndexed
            val next = (ranked.indexOfFirst { it.key == chosen.key } + 1).let { ranked.getOrNull(it) ?: ranked.firstOrNull() }
            val pick = chosen.copy(nextKey = next?.key?.takeIf { it != chosen.key })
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
                    best = MenuMeal(slot, c.key, c.name, items, totals, c.method, c.mine, null) to s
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
