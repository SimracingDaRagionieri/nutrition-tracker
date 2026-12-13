package com.nutritrack.app.domain.engine

import com.nutritrack.app.domain.model.FoodItem
import com.nutritrack.app.domain.model.GapSuggestion
import com.nutritrack.app.domain.model.MacroTotals
import kotlin.math.max
import kotlin.math.min

/**
 * "Colma il Gap": cerca combinazioni di 1–3 alimenti che chiudano i macro mancanti
 * senza superare il budget calorico residuo.
 *
 * Ricerca greedy con ottimizzazione della porzione su griglia: per ogni alimento "seme"
 * si sceglie la porzione migliore, poi si aggiungono fino a 2 alimenti che riducono
 * ulteriormente l'errore. Si restituiscono le combinazioni migliori e diverse tra loro.
 */
object GapFillerEngine {

    private const val W_PROTEIN = 3.0
    private const val W_CARBS = 1.5
    private const val W_FAT = 1.5
    private const val W_FIBER = 0.5
    private const val MIN_BUDGET_KCAL = 60.0

    fun suggest(
        gap: MacroTotals,
        candidates: List<FoodItem>,
        maxSuggestions: Int = 3,
        maxItems: Int = 3,
    ): List<GapSuggestion> {
        val budget = gap.kcal
        if (budget < MIN_BUDGET_KCAL) return emptyList()
        val target = MacroTotals(
            kcal = budget,
            protein = max(0.0, gap.protein),
            carbs = max(0.0, gap.carbs),
            fat = max(0.0, gap.fat),
            fiber = max(0.0, gap.fiber),
        )
        if (target.protein < 3 && target.carbs < 5 && target.fat < 3 && target.fiber < 3) return emptyList()

        val usable = candidates.filter { it.kcal100 > 0.0 }.distinctBy { it.name.lowercase() + (it.brand ?: "") }
        if (usable.isEmpty()) return emptyList()

        val emptyScore = score(MacroTotals.ZERO, target)

        // Semi: i migliori alimenti singoli con porzione ottimale.
        val seeds = usable
            .map { f -> bestPortion(f, MacroTotals.ZERO, target) }
            .filter { it.third < emptyScore }
            .sortedBy { it.third }
            .take(8)

        val results = mutableListOf<GapSuggestion>()
        for ((seedFood, seedGrams, _) in seeds) {
            val items = mutableListOf(seedFood to seedGrams)
            var totals = seedFood.macrosFor(seedGrams)
            var current = score(totals, target)
            repeat(maxItems - 1) {
                val used = items.map { it.first.id }.toSet()
                val next = usable
                    .filter { it.id !in used }
                    .map { bestPortion(it, totals, target) }
                    .minByOrNull { it.third }
                if (next != null && next.third < current - 0.02) {
                    items += next.first to next.second
                    totals += next.first.macrosFor(next.second)
                    current = next.third
                }
            }
            if (totals.kcal <= budget * 1.03) {
                results += GapSuggestion(items.toList(), totals, current)
            }
        }

        return results
            .sortedBy { it.score }
            .distinctBy { s -> s.items.map { it.first.id }.sorted() }
            .let { diversify(it, maxSuggestions) }
    }

    /** Evita di proporre 3 combinazioni con lo stesso alimento principale. */
    private fun diversify(sorted: List<GapSuggestion>, n: Int): List<GapSuggestion> {
        val out = mutableListOf<GapSuggestion>()
        val usedMain = mutableSetOf<Long>()
        for (s in sorted) {
            val main = s.items.first().first.id
            if (main in usedMain) continue
            usedMain += main
            out += s
            if (out.size == n) return out
        }
        for (s in sorted) {
            if (out.size == n) break
            if (s !in out) out += s
        }
        return out
    }

    private fun maxPortion(food: FoodItem): Double {
        val serving = food.servingG
        val byServing = if (serving != null && serving > 0) serving * 2.5 else 300.0
        // Limite anche per alimenti molto densi (es. frutta secca, olio)
        val byDensity = if (food.kcal100 > 450) 60.0 else 400.0
        return min(max(byServing, 20.0), byDensity)
    }

    /** Restituisce (alimento, grammi, punteggio) con la porzione migliore su griglia di 5 g. */
    fun bestPortion(food: FoodItem, base: MacroTotals, target: MacroTotals): Triple<FoodItem, Double, Double> {
        val maxG = maxPortion(food)
        var bestG = 0.0
        var bestS = Double.MAX_VALUE
        var g = 10.0
        while (g <= maxG + 0.1) {
            val s = score(base + food.macrosFor(g), target)
            if (s < bestS) {
                bestS = s
                bestG = g
            }
            g += 5.0
        }
        return Triple(food, bestG, bestS)
    }

    /** Errore quadratico relativo pesato; l'eccesso pesa il doppio, sforare le kcal pesa molto. */
    fun score(got: MacroTotals, target: MacroTotals): Double {
        var s = 0.0
        s += term(got.protein, target.protein, W_PROTEIN)
        s += term(got.carbs, target.carbs, W_CARBS)
        s += term(got.fat, target.fat, W_FAT)
        s += term(got.fiber, target.fiber, W_FIBER)
        val over = got.kcal - target.kcal
        if (over > 0) {
            val rel = over / max(target.kcal, 100.0)
            s += 25.0 * rel * rel + 0.5
        }
        return s
    }

    private fun term(got: Double, target: Double, w: Double): Double {
        if (target < 3.0) {
            // Macro già coperto: penalizza leggermente ciò che si aggiunge.
            val x = got / 15.0
            return w * 0.5 * x * x
        }
        val diff = (target - got) / target
        return if (diff >= 0) w * diff * diff else w * 2.0 * diff * diff
    }
}
