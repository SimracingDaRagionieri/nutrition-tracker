package com.nutritrack.app.domain.model

import java.time.LocalDate

/** Che giornata sarà: decide il dispendio di base e se c'è uno sport da mettere in conto in anticipo. */
enum class DayType(val label: String, val description: String) {
    SEDENTARY("Sedentaria", "Seduto quasi tutto il giorno: il fabbisogno si abbassa"),
    NORMAL("Normale", "La tua giornata abituale, senza allenamento"),
    SPORT("Sport", "Giornata abituale più l'allenamento previsto"),
    ;

    companion object {
        /** Nome sconosciuto (es. dati di una versione futura) → giornata normale. */
        fun of(name: String?): DayType = entries.firstOrNull { it.name == name } ?: NORMAL
    }
}

data class PlannedSport(
    val type: SportType,
    val intensity: Intensity,
    val durationMin: Int,
    /** Kcal nette inserite a mano; null = stima con i MET. */
    val manualKcal: Double? = null,
)

data class DayPlan(
    val date: LocalDate,
    val type: DayType,
    /** Presente solo nelle giornate [DayType.SPORT]. */
    val sport: PlannedSport? = null,
)

/** Pasto fuori prenotato: riserva le calorie finché non viene registrato nel diario. */
data class PlannedMeal(
    val id: Long,
    val date: LocalDate,
    val slot: MealSlot,
    val kind: EatingOut,
    val name: String,
    val macros: MacroTotals,
)

/** Gruppi di scelte ordinate per frequenza d'uso. */
enum class ChoiceGroup {
    EATING_OUT, SPORT, WATER, RECIPE,

    /** Abitudini che l'utente non vuole salvare come preset. */
    HABIT_DISMISSED,

    /** Feste proposte e rifiutate. */
    HOLIDAY_DISMISSED,
}

/** Quante volte è stata usata una scelta e quando l'ultima volta. */
data class ChoiceUsage(val group: ChoiceGroup, val key: String, val count: Int, val lastUsedAt: Long)

/** Più usate in alto, a parità la più recente; quelle mai usate restano nell'ordine di partenza. */
fun <T> List<T>.byFrequency(usage: List<ChoiceUsage>, group: ChoiceGroup, key: (T) -> String): List<T> {
    val m = usage.filter { it.group == group }.associateBy { it.key }
    return sortedWith(
        compareByDescending<T> { m[key(it)]?.count ?: 0 }.thenByDescending { m[key(it)]?.lastUsedAt ?: 0L },
    )
}
