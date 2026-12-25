package com.nutritrack.app.domain.model

import java.time.LocalDate
import kotlin.math.max

/** Periodo di festa: non si registra nulla e ogni giorno vale una stima fissa. */
data class Holiday(
    val id: Long,
    val name: String,
    val start: LocalDate,
    /** Ultimo giorno compreso. */
    val end: LocalDate,
    val dailyKcal: Int = DEFAULT_KCAL,
) {
    operator fun contains(d: LocalDate): Boolean = !d.isBefore(start) && !d.isAfter(end)

    fun overlaps(o: Holiday): Boolean = !start.isAfter(o.end) && !o.start.isAfter(end)

    /** Completa ciò che è stato registrato fino alla stima; chi registra di più tiene il valore vero. */
    fun estimate(logged: MacroTotals): MacroTotals {
        val missing = max(0.0, dailyKcal - logged.kcal)
        return logged + MacroTotals(kcal = missing, protein = missing * 0.14 / 4, carbs = missing * 0.48 / 4, fat = missing * 0.38 / 9)
    }

    companion object {
        const val DEFAULT_KCAL = 3000
        const val MAX_DAYS = 31L
        val KCAL_RANGE = 1500..6000
    }
}

/** Feste proposte dall'app, sempre modificabili. */
object Festivities {
    private const val DAYS = 7L
    private const val NOTICE_DAYS = 7L

    /** Natale e Pasqua, una settimana ciascuno, dalla più vicina; comprende quella eventualmente in corso. */
    fun upcoming(today: LocalDate): List<Holiday> = (today.year..today.year + 1)
        .flatMap { y -> listOf(week("Pasqua", easter(y).minusDays(1)), week("Natale", LocalDate.of(y, 12, 24))) }
        .filter { !it.end.isBefore(today) }
        .sortedBy { it.start }
        .distinctBy { it.name }

    /** Festa vicina o già iniziata, non ancora impostata né rifiutata. */
    fun suggestion(today: LocalDate, saved: List<Holiday>, dismissed: Set<String>): Holiday? = upcoming(today).firstOrNull { f ->
        !today.isBefore(f.start.minusDays(NOTICE_DAYS)) && key(f) !in dismissed && saved.none { it.overlaps(f) }
    }

    fun key(h: Holiday): String = "${h.name}-${h.start.year}"

    private fun week(name: String, start: LocalDate) = Holiday(0, name, start, start.plusDays(DAYS - 1))

    /** Domenica di Pasqua (calendario gregoriano, algoritmo di Meeus). */
    fun easter(year: Int): LocalDate {
        val a = year % 19
        val b = year / 100
        val c = year % 100
        val h = (19 * a + b - b / 4 - (b - (b + 8) / 25 + 1) / 3 + 15) % 30
        val l = (32 + 2 * (b % 4) + 2 * (c / 4) - h - c % 4) % 7
        val m = (a + 11 * h + 22 * l) / 451
        val n = h + l - 7 * m + 114
        return LocalDate.of(year, n / 31, n % 31 + 1)
    }
}
