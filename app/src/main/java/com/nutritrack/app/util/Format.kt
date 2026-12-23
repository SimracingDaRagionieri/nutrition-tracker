package com.nutritrack.app.util

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private val IT = Locale.ITALIAN
private val dayFormatter = DateTimeFormatter.ofPattern("EEE d MMM", IT)
private val shortFormatter = DateTimeFormatter.ofPattern("d/M", IT)

fun Double.kcal(): String = "${roundToInt()} kcal"
fun Double.g(): String = if (abs(this) < 10) "%.1f g".format(IT, this) else "${roundToInt()} g"
fun Double.oneDecimal(): String = "%.1f".format(IT, this)
fun Int.liters(): String = "%.2f L".format(IT, this / 1000.0)

fun LocalDate.label(today: LocalDate = LocalDate.now()): String = when (this) {
    today -> "Oggi"
    today.minusDays(1) -> "Ieri"
    today.plusDays(1) -> "Domani"
    else -> format(dayFormatter).replaceFirstChar { it.uppercase() }
}

fun LocalDate.short(): String = format(shortFormatter)

/** Parsing tollerante di numeri con virgola o punto. */
fun String.toDoubleSafe(): Double? = trim().replace(',', '.').toDoubleOrNull()

/** "lunedì" */
fun LocalDate.weekdayName(): String = dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, IT)
