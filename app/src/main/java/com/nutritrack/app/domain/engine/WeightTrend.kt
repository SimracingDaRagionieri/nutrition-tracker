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
