package com.nutritrack.app.domain.engine

import com.nutritrack.app.domain.model.MacroTotals
import com.nutritrack.app.domain.model.MealEntry
import com.nutritrack.app.domain.model.MealSlot
import com.nutritrack.app.domain.model.Recipe
import com.nutritrack.app.domain.model.RecipeItem

/** Pasto che si ripete uguale, da proporre come preset. */
data class Habit(val slot: MealSlot, val times: Int, val items: List<RecipeItem>) {
    val signature: String get() = signatureOf(slot, items.map { it.name })
    val totals: MacroTotals get() = items.fold(MacroTotals.ZERO) { a, i -> a + i.macros }

    companion object {
        fun signatureOf(slot: MealSlot, names: List<String>) = slot.name + ":" + names.map { it.lowercase() }.sorted().joinToString("|")
    }
}

object HabitFinder {
    private const val MIN_TIMES = 3

    /** Stessi alimenti nella stessa fascia almeno 3 volte, non ancora salvati; quantità dell'ultima volta. */
    fun find(entries: List<MealEntry>, saved: List<Recipe>, dismissed: Set<String>): List<Habit> {
        val known = saved.map { r -> r.items.map { it.name.lowercase() }.sorted() }.toSet()
        return entries.filter { !it.isEstimate }
            .groupBy { it.date to it.slot }
            .entries
            .groupBy { (k, v) -> Habit.signatureOf(k.second, v.map { it.name }) }
            .filterKeys { it !in dismissed }
            .values
            .filter { it.size >= MIN_TIMES }
            .map { days ->
                val (key, last) = days.maxBy { it.key.first }
                Habit(key.second, days.size, last.map { RecipeItem(it.foodId, it.name, it.grams, it.macros) })
            }
            .filter { h -> h.items.map { it.name.lowercase() }.sorted() !in known }
            .sortedByDescending { it.times }
    }
}
