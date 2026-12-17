@file:OptIn(ExperimentalMaterial3Api::class)

package de.nico.haushalt.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.nico.haushalt.data.Categories
import de.nico.haushalt.data.Entry
import de.nico.haushalt.data.Interval
import de.nico.haushalt.data.Months
import de.nico.haushalt.data.Recurring

@Composable
fun MonthScreen(vm: BudgetViewModel) {
    val b by vm.budget.collectAsState()
    val m by vm.month.collectAsState()
    val now = Months.current()
    val s = remember(b, m) { b.summary(m) }
    val entries = remember(b, m) { b.entriesIn(m) }
    val fixedItems = remember(b, m) { b.recurringIn(m) }
    var editEntry by remember { mutableStateOf<Entry?>(null) }
    var editRec by remember { mutableStateOf<Recurring?>(null) }

    fun newEntry(): Entry = Entry(
        id = 0, title = "", amount = 0, income = false, category = Categories.expense.first().key,
        month = m, day = if (m == now) Months.today() else 1
    )

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = { Text("Haushaltsbuch", fontWeight = FontWeight.Black) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { editEntry = newEntry() },
                icon = { Icon(Icons.Rounded.Add, null) },
                text = { Text("Ausgabe") },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            )
        },
    ) { pad ->
        LazyColumn(
            Modifier.padding(pad).fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 100.dp),
        ) {
            item {
                MonthStepper(m, onPrev = { vm.prevMonth() }, onNext = { vm.nextMonth() }, onClick = { vm.goToday() })
                if (m != now) {
                    Text(
                        if (m > now) "Vorschau – so sieht der Monat mit deinen festen Posten aus" else "Vergangener Monat",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    )
                }
            }

            // ---------- Übersicht ----------
            item {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(26.dp))
                        .background(
                            Brush.linearGradient(
                                if (s.left >= 0) listOf(Color(0xFF14533C), Color(0xFF103A52))
                                else listOf(Color(0xFF5A1E24), Color(0xFF3A1A2E))
                            )
                        )
                        .padding(20.dp)
                ) {
                    Text(
                        if (m == now) "Bleibt dir diesen Monat übrig" else "Übrig im ${Months.nameOnly(m)}",
                        style = MaterialTheme.typography.labelLarge, color = Color.White.copy(alpha = 0.8f)
                    )
                    Text(
                        money(s.left),
                        style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Black, color = Color.White
                    )
                    if (m == now && s.left > 0) {
                        val rest = (Months.days(m) - Months.today() + 1).coerceAtLeast(1)
                        Text(
                            "≈ ${money(s.left / rest)} pro Tag für die restlichen $rest Tage",
                            style = MaterialTheme.typography.labelLarge, color = Color.White.copy(alpha = 0.85f)
                        )
                    }
                    if (s.saved > 0) {
                        Text(
                            "+ ${money(s.saved)} gespart 🐷",
                            style = MaterialTheme.typography.labelLarge, color = Color.White.copy(alpha = 0.85f)
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    val usedShare = if (s.income > 0) s.spent.toFloat() / s.income else if (s.spent > 0) 1f else 0f
                    Box(
                        Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.18f))
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth(usedShare.coerceIn(0f, 1f))
                                .height(10.dp)
                                .clip(RoundedCornerShape(50))
                                .background(if (usedShare > 1f) Coral else Color.White)
                        )
                    }
                    Text(
                        if (s.income > 0) "${(usedShare * 100).toInt()} % deines Geldes sind verplant"
                        else "Noch keine Einnahmen in diesem Monat",
                        style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.75f),
                        modifier = Modifier.padding(top = 6.dp)
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Stat("Einnahmen", s.income, Mint)
                        Stat("Fixkosten", s.fixed, Color.White)
                        Stat("Ausgaben", s.variable, Color.White)
                    }
                }
            }

            // ---------- Erste Schritte ----------
            if (b.recurring.none { it.income } && b.entries.isEmpty()) {
                item {
                    Spacer(Modifier.height(12.dp))
                    Panel {
                        Column(Modifier.padding(12.dp)) {
                            Text("👋 Los geht's", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                "Trag zuerst dein Gehalt ein. Danach deine Fixkosten (Miete, Handy, Versicherungen …) " +
                                    "im Tab „Fest“ – dann siehst du sofort, was jeden Monat übrig bleibt.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                            Button(onClick = {
                                editRec = Recurring(
                                    id = 0, title = "Gehalt", amount = 0, income = true, category = "gehalt",
                                    interval = Interval.MONTHLY, start = m
                                )
                            }) { Text("💼  Gehalt eintragen") }
                        }
                    }
                }
            }

            // ---------- Ausgaben nach Kategorie ----------
            val byCat = entries.filter { !it.income }.groupBy { it.category }
                .map { (k, list) -> k to list.sumOf { it.amount } }
                .sortedByDescending { it.second }
            if (byCat.isNotEmpty()) {
                item { SectionTitle("Wofür ging's drauf?") }
                item {
                    Panel {
                        Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            val max = byCat.first().second.coerceAtLeast(1)
                            byCat.forEach { (key, sum) ->
                                val c = Categories.find(key, income = false, fixed = false)
                                Column {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("${c.emoji}  ${c.label}", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                        Text(money(sum), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    ShareBar(sum.toFloat() / max, Sky)
                                }
                            }
                        }
                    }
                }
            }

            // ---------- Einzelne Buchungen ----------
            item { SectionTitle("Weitere Ausgaben & Einnahmen", if (entries.isEmpty()) null else "${entries.size}") }
            if (entries.isEmpty()) {
                item {
                    Text(
                        "Noch nichts eingetragen. Tippe unten auf „Ausgabe“, wenn du etwas bezahlst – z. B. Einkauf, Tanken, Essen.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
            } else {
                item {
                    Panel {
                        entries.forEach { e ->
                            MoneyRow(
                                emoji = e.cat.emoji,
                                title = e.label,
                                subtitle = "${e.day}. ${Months.nameOnly(e.month)}" + if (e.title.isNotBlank()) " · ${e.cat.label}" else "",
                                amount = e.amount,
                                income = e.income,
                                onClick = { editEntry = e },
                            )
                        }
                    }
                }
            }

            // ---------- Feste Posten ----------
            item { SectionTitle("Feste Posten in diesem Monat", if (fixedItems.isEmpty()) null else "${fixedItems.size}") }
            if (fixedItems.isEmpty()) {
                item {
                    Text(
                        "Keine festen Posten. Gehalt und Fixkosten trägst du im Tab „Fest“ ein – sie erscheinen dann automatisch jeden Monat.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
            } else {
                item {
                    Panel {
                        fixedItems.forEach { r ->
                            MoneyRow(
                                emoji = r.cat.emoji,
                                title = r.label,
                                subtitle = r.interval.label.replaceFirstChar { it.uppercase() },
                                amount = r.amount,
                                income = r.income,
                                onClick = { editRec = r },
                            )
                        }
                    }
                }
            }
        }
    }

    editEntry?.let { e ->
        EntrySheet(
            initial = e,
            onDismiss = { editEntry = null },
            onSave = { vm.saveEntry(it); editEntry = null },
            onDelete = if (e.id != 0L) ({ vm.deleteEntry(e.id); editEntry = null }) else null,
        )
    }
    editRec?.let { r ->
        RecurringSheet(
            initial = r,
            fromMonth = m,
            onDismiss = { editRec = null },
            onSave = { rec, from -> vm.saveRecurring(rec, from); editRec = null },
            onEnd = if (r.id != 0L) ({ vm.endRecurring(r.id, m); editRec = null }) else null,
            onDelete = if (r.id != 0L) ({ vm.deleteRecurring(r.id); editRec = null }) else null,
        )
    }
}

@Composable
private fun Stat(label: String, value: Long, color: Color) {
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.7f))
        Text(money(value), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = color)
    }
}
