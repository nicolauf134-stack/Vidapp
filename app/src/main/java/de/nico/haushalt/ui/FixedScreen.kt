@file:OptIn(ExperimentalMaterial3Api::class)

package de.nico.haushalt.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.nico.haushalt.data.Categories
import de.nico.haushalt.data.Interval
import de.nico.haushalt.data.Months
import de.nico.haushalt.data.Recurring

@Composable
fun FixedScreen(vm: BudgetViewModel) {
    val b by vm.budget.collectAsState()
    val now = Months.current()
    val items = remember(b) { b.recurring.filter { it.runningFrom(now) } }
    val incomes = items.filter { it.income }.sortedByDescending { it.monthlyAverage }
    val costs = items.filter { !it.income }.sortedByDescending { it.monthlyAverage }
    val inSum = b.monthlyFixedIncome(now)
    val outSum = b.monthlyFixedCosts(now)
    var edit by remember { mutableStateOf<Recurring?>(null) }

    fun subtitle(r: Recurring): String {
        val parts = mutableListOf(r.interval.label.replaceFirstChar { it.uppercase() })
        if (r.interval != Interval.MONTHLY) parts += "≈ ${money(r.monthlyAverage)}/Monat"
        if (r.start > now) parts += "ab ${Months.name(r.start)}"
        if (r.end != null) parts += "bis ${Months.name(r.end)}"
        return parts.joinToString(" · ")
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Feste Posten", fontWeight = FontWeight.Black)
                        Text(
                            "Kommen automatisch jeden Monat",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    edit = Recurring(
                        id = 0, title = "", amount = 0, income = false,
                        category = Categories.fixed.first().key, interval = Interval.MONTHLY, start = now
                    )
                },
                icon = { Icon(Icons.Rounded.Add, null) },
                text = { Text("Fester Posten") },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            )
        },
    ) { pad ->
        LazyColumn(
            Modifier.padding(pad).fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 100.dp),
        ) {
            item {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                        .padding(20.dp)
                ) {
                    Text("Jeden Monat im Schnitt", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(10.dp))
                    SumLine("Einnahmen", inSum, Mint)
                    SumLine("Fixkosten", -outSum, MaterialTheme.colorScheme.onSurface)
                    HorizontalDivider(Modifier.padding(vertical = 10.dp), color = MaterialTheme.colorScheme.outline)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Frei für alles andere", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Text(
                            money(inSum - outSum), style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Black, color = moneyColor(inSum - outSum)
                        )
                    }
                    if (inSum > 0) {
                        Text(
                            "${(outSum * 100 / inSum)} % deiner Einnahmen gehen für Fixkosten weg",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
            }

            item { SectionTitle("Einnahmen", if (incomes.isEmpty()) null else money(incomes.sumOf { it.monthlyAverage }) + " / Monat") }
            item {
                if (incomes.isEmpty()) {
                    Text(
                        "Trag hier dein Gehalt ein (netto) – tippe unten auf „Fester Posten“ und wähle „Einnahme“.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                } else {
                    Panel {
                        incomes.forEach { r ->
                            MoneyRow(r.cat.emoji, r.label, subtitle(r), r.amount, income = true, onClick = { edit = r })
                        }
                    }
                }
            }

            item { SectionTitle("Fixkosten", if (costs.isEmpty()) null else money(costs.sumOf { it.monthlyAverage }) + " / Monat") }
            item {
                if (costs.isEmpty()) {
                    Text(
                        "Miete, Strom, Handy, Versicherungen, Abos … alles, was regelmäßig abgeht. " +
                            "Jährliche Kosten (z. B. Kfz-Versicherung) kannst du als „jährlich“ eintragen.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                } else {
                    Panel {
                        costs.forEach { r ->
                            MoneyRow(r.cat.emoji, r.label, subtitle(r), r.amount, income = false, onClick = { edit = r })
                        }
                    }
                }
            }
        }
    }

    edit?.let { r ->
        RecurringSheet(
            initial = r,
            fromMonth = now,
            onDismiss = { edit = null },
            onSave = { rec, from -> vm.saveRecurring(rec, from); edit = null },
            onEnd = if (r.id != 0L) ({ vm.endRecurring(r.id, now); edit = null }) else null,
            onDelete = if (r.id != 0L) ({ vm.deleteRecurring(r.id); edit = null }) else null,
        )
    }
}

@Composable
private fun SumLine(label: String, value: Long, color: androidx.compose.ui.graphics.Color) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Text(moneySigned(value), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, color = color)
    }
}
