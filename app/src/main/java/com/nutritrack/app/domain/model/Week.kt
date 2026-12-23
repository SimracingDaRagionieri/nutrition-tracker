package com.nutritrack.app.domain.model

import java.time.DayOfWeek
import java.time.LocalDate

/** Un giorno della settimana tipo. */
data class WeekDay(
    val day: DayOfWeek,
    val type: DayType = DayType.NORMAL,
    val sport: PlannedSport? = null,
    val meals: List<WeekMeal> = emptyList(),
) {
    val isEmpty: Boolean get() = type == DayType.NORMAL && meals.isEmpty()
}

data class WeekMeal(val slot: MealSlot, val kind: EatingOut, val macros: MacroTotals)

enum class Aisle(val label: String) {
    PRODUCE("Frutta e verdura"),
    MEAT_FISH("Carne e pesce"),
    FRIDGE("Banco frigo"),
    PANTRY("Dispensa"),
    OTHER("Altro"),
}

data class ShoppingItem(
    val id: Long,
    val name: String,
    /** 0 = voce scritta a mano, senza quantità. */
    val grams: Double,
    val checked: Boolean,
    val custom: Boolean,
)

/** Ricetta fissata per una fascia: la lista della spesa e il menù devono dire la stessa cosa. */
data class MenuPick(val date: LocalDate, val slot: MealSlot, val key: String)
