@file:OptIn(ExperimentalMaterial3Api::class)

package de.nico.haushalt.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.nico.haushalt.data.Months
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.util.Locale

// ---------- Geld ----------

private val euro: NumberFormat = NumberFormat.getCurrencyInstance(Locale.GERMANY)

fun money(cents: Long): String = euro.format(cents / 100.0)

fun moneySigned(cents: Long): String = (if (cents > 0) "+" else "") + money(cents)

/** Für Eingabefelder: 1250 → "12,50", 1200 → "12" */
fun centsToInput(cents: Long): String =
    if (cents % 100 == 0L) (cents / 100).toString()
    else "%d,%02d".format(cents / 100, kotlin.math.abs(cents % 100))

/** Versteht "12,50", "12.50", "1.234,56", "1234" … */
fun parseMoney(input: String): Long? {
    var t = input.trim().replace("€", "").replace(" ", "")
    if (t.isEmpty()) return null
    t = if (t.contains(',')) {
        t.replace(".", "").replace(',', '.')
    } else {
        val dots = t.count { it == '.' }
        if (dots == 1 && t.substringAfter('.').length <= 2) t else t.replace(".", "")
    }
    return runCatching {
        BigDecimal(t).movePointRight(2).setScale(0, RoundingMode.HALF_UP).longValueExact()
    }.getOrNull()?.takeIf { it >= 0 }
}

fun moneyColor(cents: Long): Color = if (cents < 0) Coral else Mint

// ---------- Bausteine ----------

@Composable
fun MoneyField(value: String, onChange: (String) -> Unit, label: String, modifier: Modifier = Modifier) {
    OutlinedTextField(
        value = value,
        onValueChange = { v -> onChange(v.filter { it.isDigit() || it == ',' || it == '.' }) },
        label = { Text(label) },
        suffix = { Text("€") },
        singleLine = true,
        textStyle = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
    )
}

@Composable
fun MonthStepper(month: Int, onPrev: () -> Unit, onNext: () -> Unit, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onPrev) { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, "Vorheriger Monat") }
        Text(
            Months.name(month),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(12.dp))
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
                .padding(vertical = 8.dp),
        )
        IconButton(onClick = onNext) { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, "Nächster Monat") }
    }
}

@Composable
fun EmojiBadge(emoji: String, tint: Color, size: Int = 42) {
    Box(
        Modifier
            .size(size.dp)
            .clip(CircleShape)
            .background(tint.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center,
    ) {
        Text(emoji, style = MaterialTheme.typography.titleMedium)
    }
}

/** Eine Zeile in einer Liste: Emoji, Titel, Untertitel, Betrag. */
@Composable
fun MoneyRow(
    emoji: String,
    title: String,
    subtitle: String,
    amount: Long,
    income: Boolean,
    onClick: (() -> Unit)? = null,
    muted: Boolean = false,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        EmojiBadge(emoji, if (income) Mint else Sky)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
                color = if (muted) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
            )
            if (subtitle.isNotEmpty()) {
                Text(
                    subtitle, style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Text(
            (if (income) "+" else "−") + money(amount),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = when {
                muted -> MaterialTheme.colorScheme.onSurfaceVariant
                income -> Mint
                else -> MaterialTheme.colorScheme.onSurface
            },
        )
    }
}

@Composable
fun SectionTitle(text: String, trailing: String? = null) {
    Row(
        Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 18.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        if (trailing != null) {
            Text(trailing, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun Panel(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(8.dp)
    ) { content() }
}

/** Auswahl als Pille, z. B. Ausgabe / Einnahme */
@Composable
fun PillToggle(options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEachIndexed { i, label ->
            val on = i == selected
            Box(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(50))
                    .background(if (on) MaterialTheme.colorScheme.primary else Color.Transparent)
                    .clickable { onSelect(i) }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label, fontWeight = FontWeight.SemiBold,
                    color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/** Kleine Auswahl-Kachel mit Emoji (für Kategorien) */
@Composable
fun ChoiceChip(emoji: String, label: String, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        Modifier
            .clip(shape)
            .background(if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh)
            .then(if (selected) Modifier.border(1.5.dp, MaterialTheme.colorScheme.primary, shape) else Modifier)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (emoji.isNotEmpty()) {
            Text(emoji)
            Spacer(Modifier.width(6.dp))
        }
        Text(
            label, style = MaterialTheme.typography.labelLarge,
            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
        )
    }
}

/** Balken für Anteile, z. B. Ausgaben nach Kategorie */
@Composable
fun ShareBar(fraction: Float, color: Color, modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .height(8.dp)
            .clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
    ) {
        Box(
            Modifier
                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                .height(8.dp)
                .clip(RoundedCornerShape(50))
                .background(color)
        )
    }
}

/** Linien-Diagramm für die Vermögensentwicklung */
@Composable
fun WealthChart(values: List<Long>, highlightIndex: Int, modifier: Modifier = Modifier) {
    val line = Mint
    val zero = MaterialTheme.colorScheme.outline
    val dot = MaterialTheme.colorScheme.onSurface
    Canvas(modifier.fillMaxWidth().height(170.dp)) {
        if (values.size < 2) return@Canvas
        val minV = minOf(values.min(), 0L).toFloat()
        val maxV = maxOf(values.max(), 0L).toFloat()
        val range = (maxV - minV).takeIf { it > 0f } ?: 1f
        val pad = 8.dp.toPx()
        val h = size.height - pad * 2
        val stepX = size.width / (values.size - 1)
        fun y(v: Long) = pad + h - (v - minV) / range * h

        val path = Path()
        values.forEachIndexed { i, v ->
            val x = i * stepX
            if (i == 0) path.moveTo(x, y(v)) else path.lineTo(x, y(v))
        }
        val fill = Path().apply {
            addPath(path)
            lineTo(size.width, size.height)
            lineTo(0f, size.height)
            close()
        }
        drawPath(fill, Brush.verticalGradient(listOf(line.copy(alpha = 0.35f), Color.Transparent)))
        if (minV < 0f) {
            val zy = y(0L)
            drawLine(zero, Offset(0f, zy), Offset(size.width, zy), strokeWidth = 1.dp.toPx())
        }
        drawPath(path, line, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round))
        if (highlightIndex in values.indices) {
            val c = Offset(highlightIndex * stepX, y(values[highlightIndex]))
            drawCircle(line, radius = 7.dp.toPx(), center = c)
            drawCircle(dot, radius = 3.dp.toPx(), center = c)
        }
    }
}
