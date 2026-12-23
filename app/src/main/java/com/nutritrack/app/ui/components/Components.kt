package com.nutritrack.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nutritrack.app.domain.model.MacroProgress
import com.nutritrack.app.domain.model.WeightTrendPoint
import com.nutritrack.app.ui.theme.NutriColors
import com.nutritrack.app.util.label
import com.nutritrack.app.util.short
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun SectionCard(
    modifier: Modifier = Modifier,
    title: String? = null,
    action: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (title != null || action != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (title != null) {
                        Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    } else {
                        Spacer(Modifier.weight(1f))
                    }
                    action?.invoke()
                }
            }
            content()
        }
    }
}

@Composable
fun DateSwitcher(date: LocalDate, onPrev: () -> Unit, onNext: () -> Unit, onToday: () -> Unit) {
    val today = LocalDate.now()
    val last = today.plusDays(com.nutritrack.app.ui.MainViewModel.PLAN_AHEAD_DAYS)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onPrev) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Giorno precedente") }
        Text(
            date.label(today),
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f),
        )
        if (date != today) TextButton(onClick = onToday) { Text("Oggi") }
        IconButton(onClick = onNext, enabled = date.isBefore(last)) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Giorno successivo")
        }
    }
}

@Composable
fun LinearBar(fraction: Float, color: Color, modifier: Modifier = Modifier, height: Dp = 10.dp) {
    val animated by animateFloatAsState(fraction.coerceIn(0f, 1f), label = "bar")
    val over = fraction > 1f
    Box(
        modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(height))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
    ) {
        Box(
            Modifier
                .fillMaxWidth(animated)
                .height(height)
                .clip(RoundedCornerShape(height))
                .background(if (over) NutriColors.Surplus else color),
        )
    }
}

fun macroColor(label: String): Color = when (label) {
    "Proteine" -> NutriColors.Protein
    "Carboidrati" -> NutriColors.Carbs
    "Grassi" -> NutriColors.Fat
    "Zuccheri" -> NutriColors.Carbs
    "Sale" -> NutriColors.OnSurfaceMuted
    else -> NutriColors.Fiber
}

@Composable
fun MacroBarRow(p: MacroProgress) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(p.label, style = MaterialTheme.typography.labelLarge, color = macroColor(p.label))
            Spacer(Modifier.width(8.dp))
            val fmt: (Double) -> String = { v -> if (p.target < 20) "%.1f".format(v) else v.roundToInt().toString() }
            Text(
                (if (p.isLimit) "${fmt(p.consumed)} / max ${fmt(p.target)} ${p.unit}" else "${p.consumed.roundToInt()} / ${p.target.roundToInt()} ${p.unit}"),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
            )
            val rem = p.remaining
            if (p.isLimit) {
                Text(
                    if (rem >= 0) "ancora ${fmt(rem)} ${p.unit}" else "+${fmt(abs(rem))} ${p.unit} oltre il limite",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (rem >= 0) MaterialTheme.colorScheme.onSurfaceVariant else NutriColors.Danger,
                )
            } else if (rem >= 0) {
                Text(
                    "mancano ${rem.roundToInt()} ${p.unit}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Text(
                    "+${abs(rem).roundToInt()} ${p.unit} in eccesso",
                    style = MaterialTheme.typography.labelLarge,
                    color = NutriColors.Surplus,
                )
            }
        }
        LinearBar(p.fraction, macroColor(p.label))
    }
}

@Composable
fun EnergyRing(fraction: Float, color: Color, size: Dp = 150.dp, content: @Composable () -> Unit) {
    val animated by animateFloatAsState(fraction.coerceIn(0f, 1.25f), label = "ring")
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val stroke = 14.dp.toPx()
            val inset = stroke / 2
            val arcSize = Size(this.size.width - stroke, this.size.height - stroke)
            drawArc(track, 135f, 270f, false, Offset(inset, inset), arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
            drawArc(
                color, 135f, 270f * animated.coerceAtMost(1f), false, Offset(inset, inset), arcSize,
                style = Stroke(stroke, cap = StrokeCap.Round),
            )
            if (animated > 1f) {
                drawArc(
                    NutriColors.Danger, 135f, 270f * (animated - 1f), false, Offset(inset, inset), arcSize,
                    style = Stroke(stroke / 2, cap = StrokeCap.Round),
                )
            }
        }
        content()
    }
}

@Composable
fun NumberField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    suffix: String? = null,
    decimal: Boolean = true,
    supportingText: String? = null,
) {
    OutlinedTextField(
        value = value,
        onValueChange = { new -> onValueChange(new.filter { it.isDigit() || it == ',' || it == '.' }) },
        label = { Text(label) },
        singleLine = true,
        suffix = suffix?.let { { Text(it) } },
        supportingText = supportingText?.let { { Text(it) } },
        keyboardOptions = KeyboardOptions(keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number),
        modifier = modifier,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun <T> MultiChipSelector(options: List<T>, selected: Set<T>, label: (T) -> String, onToggle: (T) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        options.forEach { o ->
            FilterChip(selected = o in selected, onClick = { onToggle(o) }, label = { Text(label(o)) })
        }
    }
}

/** Avviso medico: l'app dà indicazioni generali e non sostituisce il medico. */
@Composable
fun MedicalNotice(modifier: Modifier = Modifier, text: String = MEDICAL_NOTICE_SHORT) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = NutriColors.Surplus.copy(alpha = 0.14f)),
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.Top) {
            Icon(androidx.compose.material.icons.Icons.Filled.Info, null, tint = NutriColors.Surplus)
            Spacer(Modifier.width(10.dp))
            Text(text, style = MaterialTheme.typography.bodySmall)
        }
    }
}

const val MEDICAL_NOTICE_SHORT =
    "Indicazioni generali, non un piano medico. NutriTrack non sostituisce mai il medico, il diabetologo " +
        "o il nutrizionista: in caso di gravidanza, diabete, ipertensione, malattie renali o allergie segui le loro indicazioni."

const val MEDICAL_NOTICE_FULL =
    "NutriTrack calcola fabbisogni e obiettivi con formule e linee guida per la popolazione generale (OMS, EFSA, LARN). " +
        "Non è un dispositivo medico e non fornisce diagnosi né terapie.\n\n" +
        "Se sei in gravidanza o allattamento, hai il diabete (in particolare se usi insulina o farmaci che possono dare " +
        "ipoglicemie), ipertensione, malattie renali, disturbi alimentari o altre condizioni, i tuoi obiettivi vanno " +
        "decisi con il medico: in caso di dubbio vale sempre la sua indicazione.\n\n" +
        "Gli avvisi su allergeni e alimenti a rischio dipendono dai dati disponibili (anche da Open Food Facts) e possono " +
        "essere incompleti: controlla sempre l'etichetta."

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun <T> ChipSelector(options: List<T>, selected: T?, label: (T) -> String, onSelect: (T) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        options.forEach { o ->
            FilterChip(selected = o == selected, onClick = { onSelect(o) }, label = { Text(label(o)) })
        }
    }
}

@Composable
fun StatBlock(value: String, label: String, color: Color = MaterialTheme.colorScheme.onSurface) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge, color = color, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Grafico del peso: punti giornalieri + linea della media mobile a 7 giorni. */
@Composable
fun WeightChart(
    points: List<WeightTrendPoint>,
    modifier: Modifier = Modifier,
    height: Dp = 200.dp,
    forecast: com.nutritrack.app.domain.engine.WeightForecast? = null,
    targetKg: Double? = null,
) {
    if (points.size < 2) {
        Box(modifier.fillMaxWidth().height(height), contentAlignment = Alignment.Center) {
            Text(
                "Registra almeno due pesate per vedere il grafico",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val endDate = forecast?.let { it.fromDate.plusDays(it.horizonDays.toLong()) } ?: points.last().date
    val values = points.flatMap { listOf(it.weightKg, it.movingAverage) } +
        listOfNotNull(forecast?.projected, forecast?.fromWeight, targetKg)
    val minV = values.min() - 0.5
    val maxV = values.max() + 0.5
    val firstDay = points.first().date.toEpochDay()
    val span = (endDate.toEpochDay() - firstDay).coerceAtLeast(1)

    Column(modifier) {
        Row(Modifier.fillMaxWidth()) {
            Text("%.1f kg".format(maxV), style = MaterialTheme.typography.labelSmall, color = labelColor)
            Spacer(Modifier.weight(1f))
            Text("— media 7 gg", style = MaterialTheme.typography.labelSmall, color = NutriColors.Accent)
            Spacer(Modifier.width(8.dp))
            Text("● pesata", style = MaterialTheme.typography.labelSmall, color = labelColor)
        }
        Canvas(Modifier.fillMaxWidth().height(height).padding(vertical = 8.dp)) {
            fun x(d: LocalDate) = (d.toEpochDay() - firstDay).toFloat() / span * size.width
            fun y(v: Double) = (size.height - ((v - minV) / (maxV - minV)) * size.height).toFloat()
            for (i in 0..4) {
                val gy = size.height * i / 4f
                drawLine(gridColor, Offset(0f, gy), Offset(size.width, gy), strokeWidth = 1f)
            }
            points.forEach { p ->
                drawCircle(labelColor.copy(alpha = 0.7f), radius = 3.5.dp.toPx(), center = Offset(x(p.date), y(p.weightKg)))
            }
            val path = Path()
            points.forEachIndexed { i, p ->
                val o = Offset(x(p.date), y(p.movingAverage))
                if (i == 0) path.moveTo(o.x, o.y) else path.lineTo(o.x, o.y)
            }
            drawPath(path, NutriColors.Accent, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
            if (targetKg != null) {
                drawLine(
                    NutriColors.Carbs.copy(alpha = 0.7f), Offset(0f, y(targetKg)), Offset(size.width, y(targetKg)),
                    strokeWidth = 1.5.dp.toPx(),
                    pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(6f, 6f)),
                )
            }
            if (forecast != null) {
                drawLine(
                    NutriColors.Accent.copy(alpha = 0.6f),
                    Offset(x(forecast.fromDate), y(forecast.fromWeight)),
                    Offset(x(endDate), y(forecast.projected)),
                    strokeWidth = 2.5.dp.toPx(),
                    pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(14f, 10f)),
                )
            }
        }
        Row(Modifier.fillMaxWidth()) {
            Text(points.first().date.short(), style = MaterialTheme.typography.labelSmall, color = labelColor)
            Spacer(Modifier.weight(1f))
            Text("%.1f kg".format(minV), style = MaterialTheme.typography.labelSmall, color = labelColor)
            Spacer(Modifier.weight(1f))
            Text(endDate.short(), style = MaterialTheme.typography.labelSmall, color = labelColor)
        }
        if (forecast != null || targetKg != null) {
            Text(
                listOfNotNull(
                    forecast?.let { "- - previsione ${it.horizonDays} gg" },
                    targetKg?.let { "- - obiettivo %.1f kg".format(it) },
                ).joinToString("   "),
                style = MaterialTheme.typography.labelSmall,
                color = labelColor,
            )
        }
    }
}
