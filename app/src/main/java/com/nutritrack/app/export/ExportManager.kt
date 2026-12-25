package com.nutritrack.app.export

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.nutritrack.app.di.AppContainer
import com.nutritrack.app.domain.engine.NutritionCalculator
import com.nutritrack.app.domain.usecase.PeriodReport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Esporta i dati per il medico o il nutrizionista: CSV (separatore ";" e decimali con la virgola,
 * si aprono direttamente in Excel/Fogli in italiano) + un riepilogo testuale leggibile.
 */
class ExportManager(private val context: Context, private val c: AppContainer) {

    private val loc = Locale.ITALY
    private val dateFmt = DateTimeFormatter.ISO_LOCAL_DATE
    private fun n(v: Double, decimals: Int = 1) = String.format(loc, "%.${decimals}f", v)
    private fun csv(s: String) = "\"" + s.replace("\"", "\"\"") + "\""

    /** Prepara i file degli ultimi [days] giorni (o tutto lo storico se null) e restituisce l'Intent di condivisione. */
    suspend fun export(days: Int?): Intent = withContext(Dispatchers.IO) {
        val to = LocalDate.now()
        val firstWeight = c.bodyRepository.allWeights().firstOrNull()?.date
        val from = if (days != null) to.minusDays(days.toLong() - 1) else (firstWeight ?: to.minusDays(89))
        val dir = File(context.cacheDir, "exports").apply {
            deleteRecursively()
            mkdirs()
        }
        val report = c.periodReport(from, to) ?: throw IllegalStateException("Profilo mancante")
        val files = listOf(
            writeDiary(dir, from, to),
            writeDaily(dir, report),
            writeWeights(dir, from, to),
            writeActivities(dir, from, to),
            writeSummary(dir, report),
        )
        val uris = ArrayList<Uri>(files.map { FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", it) })
        Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = "text/*"
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
            putExtra(Intent.EXTRA_SUBJECT, "NutriTrack: dati dal ${from.format(dateFmt)} al ${to.format(dateFmt)}")
            putExtra(Intent.EXTRA_TEXT, "In allegato il riepilogo e i dati esportati da NutriTrack.")
            clipData = ClipData.newRawUri("", uris.first()).also { clip ->
                uris.drop(1).forEach { u -> clip.addItem(ClipData.Item(u)) }
            }
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    private suspend fun writeDiary(dir: File, from: LocalDate, to: LocalDate): File {
        val f = File(dir, "diario_pasti.csv")
        val rows = c.diaryRepository.entriesBetween(from, to)
        f.bufferedWriter().use { w ->
            w.write("﻿data;pasto;alimento;grammi;kcal;proteine_g;carboidrati_g;grassi_g;fibre_g;zuccheri_g;sale_g\n")
            rows.forEach { e ->
                val m = e.macros
                w.write(
                    listOf(
                        e.date.format(dateFmt), e.slot.label, csv(e.name), n(e.grams, 0), n(m.kcal, 0), n(m.protein), n(m.carbs),
                        n(m.fat), n(m.fiber), n(m.sugars), n(m.salt, 2),
                    ).joinToString(";") + "\n",
                )
            }
        }
        return f
    }

    private fun writeDaily(dir: File, r: PeriodReport): File {
        val f = File(dir, "riepilogo_giornaliero.csv")
        f.bufferedWriter().use { w ->
            w.write("﻿data;registrato;kcal;target_kcal;stato;proteine_g;target_proteine_g;carboidrati_g;grassi_g;fibre_g;zuccheri_g;sale_g;acqua_ml;target_acqua_ml;sport_kcal;passi\n")
            r.days.forEach { d ->
                val m = d.consumed
                w.write(
                    listOf(
                        d.date.format(dateFmt), if (d.estimated) "festa (stima)" else if (d.logged) "si" else "no", n(m.kcal, 0), n(d.targetKcal, 0),
                        if (d.logged) d.status.label else "", n(m.protein), n(d.targetProtein), n(m.carbs), n(m.fat),
                        n(m.fiber), n(m.sugars), n(m.salt, 2), d.waterMl.toString(), d.waterTargetMl.toString(),
                        n(d.exerciseKcal, 0), d.steps?.toString() ?: "",
                    ).joinToString(";") + "\n",
                )
            }
        }
        return f
    }

    private suspend fun writeWeights(dir: File, from: LocalDate, to: LocalDate): File {
        val f = File(dir, "peso.csv")
        val trend = com.nutritrack.app.domain.engine.WeightTrend.movingAverage(c.bodyRepository.allWeights())
            .filter { !it.date.isBefore(from) && !it.date.isAfter(to) }
        f.bufferedWriter().use { w ->
            w.write("﻿data;peso_kg;media_7_giorni_kg\n")
            trend.forEach { p -> w.write("${p.date.format(dateFmt)};${n(p.weightKg)};${n(p.movingAverage, 2)}\n") }
        }
        return f
    }

    private suspend fun writeActivities(dir: File, from: LocalDate, to: LocalDate): File {
        val f = File(dir, "attivita.csv")
        f.bufferedWriter().use { w ->
            w.write("﻿data;attivita;durata_min;intensita;kcal_nette;metodo\n")
            c.activityRepository.between(from, to).forEach { a ->
                w.write(
                    "${a.date.format(dateFmt)};${csv(a.type.label)};${a.durationMin};${a.intensity.label};${n(a.kcal, 0)};" +
                        (if (a.source.name == "MANUAL") "manuale" else "MET") + "\n",
                )
            }
        }
        return f
    }

    private fun writeSummary(dir: File, r: PeriodReport): File {
        val p = r.profile
        val t = NutritionCalculator.computeTargets(p)
        val f = File(dir, "riepilogo.txt")
        val text = buildString {
            appendLine("RIEPILOGO NUTRITRACK")
            appendLine("Periodo: ${r.from.format(dateFmt)} → ${r.to.format(dateFmt)} (${r.days.size} giorni, ${r.daysLogged} con pasti registrati)")
            appendLine()
            appendLine("PROFILO")
            appendLine("${p.sex.label}, ${p.age} anni, ${n(p.heightCm, 0)} cm, ${n(p.weightKg)} kg" + (p.bodyFatPct?.let { ", massa grassa ${n(it, 0)}%" } ?: ""))
            appendLine("Attività: ${p.activityLevel.label} · Obiettivo: ${p.goal.label}" + (p.targetWeightKg?.let { " · peso obiettivo ${n(it)} kg" } ?: ""))
            val cond = p.conditions.labels()
            appendLine("Condizioni indicate: " + if (cond.isEmpty()) "nessuna" else cond.joinToString("; "))
            appendLine()
            appendLine("TARGET ATTUALI")
            appendLine("BMR ${t.bmr.roundToInt()} kcal (${if (t.usedKatchMcArdle) "Katch-McArdle" else "Mifflin-St Jeor"}), TDEE ${t.tdee.roundToInt()} kcal")
            appendLine("Kcal ${t.kcal} · Proteine ${t.proteinG} g · Carboidrati ${t.carbsG} g · Grassi ${t.fatG} g · Fibre ${t.fiberG} g")
            appendLine("Zuccheri max ${t.sugarsMaxG} g · Sale max ${n(t.saltMaxG)} g · Acqua ${t.waterMl} ml")
            if (!p.overrides.isEmpty) appendLine("(alcuni target sono stati impostati manualmente dall'utente)")
            t.adaptations.forEach { appendLine("- $it") }
            appendLine()
            appendLine("MEDIE NEI GIORNI REGISTRATI")
            appendLine("Kcal ${n(r.avgKcal, 0)} su target ${n(r.avgTargetKcal, 0)} · giorni in target ${r.daysOnTarget}/${r.daysLogged}")
            appendLine("Proteine ${n(r.avgProtein, 0)} g (target ${n(r.avgTargetProtein, 0)}) · Carboidrati ${n(r.avgCarbs, 0)} g · Grassi ${n(r.avgFat, 0)} g")
            appendLine("Fibre ${n(r.avgFiber, 0)} g · Zuccheri ${n(r.avgSugars, 0)} g · Sale ${n(r.avgSalt)} g · Acqua ${n(r.avgWater / 1000, 2)} L")
            appendLine("Sport totale: ${n(r.totalExercise, 0)} kcal nette")
            r.weightChange?.let { appendLine("Peso (media 7 gg): ${n(r.weightStart!!)} → ${n(r.weightEnd!!)} kg (${if (it > 0) "+" else ""}${n(it)} kg)") }
            r.forecast?.let { fc ->
                appendLine("Tendenza attuale: ${if (fc.weeklyKg > 0) "+" else ""}${n(fc.weeklyKg, 2)} kg/settimana")
            }
            appendLine()
            appendLine("NOTE")
            if (r.holidayDays > 0) appendLine("Le kcal medie comprendono ${r.holidayDays} giorni di festa non registrati, con kcal stimate.")
            appendLine("I valori di zuccheri e sale sono parziali: molti alimenti non li riportano.")
            appendLine("Dati inseriti dall'utente; le stime nutrizionali sono indicative.")
            appendLine("NutriTrack fornisce indicazioni generali e non sostituisce il parere del medico o del nutrizionista.")
        }
        f.writeText(text)
        return f
    }
}
