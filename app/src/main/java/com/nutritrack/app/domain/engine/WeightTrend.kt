package com.nutritrack.app.domain.engine

import com.nutritrack.app.domain.model.WeightEntry
import com.nutritrack.app.domain.model.WeightTrendPoint

object WeightTrend {
    /** Media mobile sui 7 giorni di calendario precedenti (inclusi), robusta ai giorni mancanti. */
    fun movingAverage(entries: List<WeightEntry>, windowDays: Long = 7): List<WeightTrendPoint> {
        val sorted = entries.sortedBy { it.date }
        return sorted.map { e ->
            val from = e.date.minusDays(windowDays - 1)
            val window = sorted.filter { !it.date.isBefore(from) && !it.date.isAfter(e.date) }
            WeightTrendPoint(e.date, e.weightKg, window.map { it.weightKg }.average())
        }
    }

    /** Variazione settimanale stimata (kg/settimana) dalla media mobile degli ultimi 14 giorni. */
    fun weeklyRate(points: List<WeightTrendPoint>): Double? {
        if (points.size < 2) return null
        val last = points.last()
        val ref = points.lastOrNull { !it.date.isAfter(last.date.minusDays(7)) } ?: return null
        val days = java.time.temporal.ChronoUnit.DAYS.between(ref.date, last.date).toDouble()
        if (days <= 0) return null
        return (last.movingAverage - ref.movingAverage) / days * 7.0
    }
}

data class WeightForecast(
    /** Variazione stimata in kg al giorno (regressione lineare sulle ultime 3 settimane). */
    val slopePerDay: Double,
    val fromDate: java.time.LocalDate,
    val fromWeight: Double,
    /** Peso previsto tra [horizonDays] giorni. */
    val projected: Double,
    val horizonDays: Int,
    /** Data stimata di raggiungimento del peso obiettivo, se la tendenza va nella direzione giusta. */
    val targetDate: java.time.LocalDate?,
    /** Variazione settimanale in % del peso corporeo. */
    val weeklyPercent: Double,
) {
    val weeklyKg: Double get() = slopePerDay * 7.0
    fun weightAt(daysFromStart: Int): Double = fromWeight + slopePerDay * daysFromStart
}

object WeightForecaster {
    /** Richiede almeno 4 pesate in almeno 7 giorni nelle ultime 3 settimane. */
    fun forecast(entries: List<WeightEntry>, targetKg: Double?, horizonDays: Int = 28, windowDays: Long = 21): WeightForecast? {
        if (entries.isEmpty()) return null
        val sorted = entries.sortedBy { it.date }
        val last = sorted.last().date
        val window = sorted.filter { !it.date.isBefore(last.minusDays(windowDays - 1)) }
        if (window.size < 4) return null
        val x0 = window.first().date.toEpochDay()
        val span = last.toEpochDay() - x0
        if (span < 7) return null
        val xs = window.map { (it.date.toEpochDay() - x0).toDouble() }
        val ys = window.map { it.weightKg }
        val mx = xs.average()
        val my = ys.average()
        val sxx = xs.sumOf { (it - mx) * (it - mx) }
        if (sxx == 0.0) return null
        val slope = xs.indices.sumOf { (xs[it] - mx) * (ys[it] - my) } / sxx
        val intercept = my - slope * mx
        val fromWeight = intercept + slope * span
        val projected = fromWeight + slope * horizonDays
        val targetDate = targetKg?.let { t ->
            val diff = t - fromWeight
            if (kotlin.math.abs(diff) < 0.2) {
                last
            } else if (slope != 0.0 && diff / slope > 0) {
                val days = diff / slope
                if (days <= 3 * 365) last.plusDays(kotlin.math.ceil(days).toLong()) else null
            } else {
                null
            }
        }
        return WeightForecast(slope, last, fromWeight, projected, horizonDays, targetDate, slope * 7.0 / fromWeight * 100.0)
    }
}
