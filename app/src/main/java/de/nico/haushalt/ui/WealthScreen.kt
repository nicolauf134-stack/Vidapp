@file:OptIn(ExperimentalMaterial3Api::class)

package de.nico.haushalt.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import de.nico.haushalt.data.Months

@Composable
fun WealthScreen(vm: BudgetViewModel, onOpenMonth: (Int) -> Unit) {
    val b by vm.budget.collectAsState()
    val now = Months.current()
    var editStart by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var confirmImport by remember { mutableStateOf(false) }

    val chartFrom = maxOf(b.startMonth, now - 6)
    val chartTo = now + 12
    val series = remember(b, now) { b.wealthSeries(chartFrom, chartTo) }
    val endThisMonth = remember(b, now) { b.wealthAt(now) }
    val endLastMonth = remember(b, now) { b.wealthAt(now - 1) }
    val inOneYear = series.lastOrNull()?.second ?: endThisMonth
    val history = remember(b, now) {
        val from = maxOf(b.startMonth, now - 23)
        b.wealthSeries(from, now + 3).reversed()
    }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) vm.exportTo(uri)
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.importFrom(uri)
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = { Text("Vermögen", fontWeight = FontWeight.Black) },
                actions = {
                    Box {
                        IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, "Mehr") }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            DropdownMenuItem(
                                text = { Text("Daten sichern") },
                                leadingIcon = { Icon(Icons.Rounded.Upload, null) },
                                onClick = {
                                    menu = false
                                    exportLauncher.launch("Haushaltsbuch-Sicherung.json")
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Sicherung wiederherstellen") },
                                leadingIcon = { Icon(Icons.Rounded.Download, null) },
                                onClick = { menu = false; confirmImport = true }
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { pad ->
        LazyColumn(
            Modifier.padding(pad).fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 32.dp),
        ) {
            // ---------- Gesamtvermögen ----------
            item {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(26.dp))
                        .background(Brush.linearGradient(listOf(Color(0xFF14533C), Color(0xFF103A52))))
                        .padding(20.dp)
                ) {
                    Text("Gesamtvermögen", style = MaterialTheme.typography.labelLarge, color = Color.White.copy(alpha = 0.8f))
                    Text(money(endThisMonth), style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Black, color = Color.White)
                    Text(
                        "voraussichtlich Ende ${Months.nameOnly(now)}",
                        style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.75f)
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(Modifier.fillMaxWidth()) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                if (now - 1 >= b.startMonth) "Ende ${Months.nameOnly(now - 1)}" else "Am Start",
                                style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.7f)
                            )
                            Text(money(endLastMonth), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Color.White)
                        }
                        Column(Modifier.weight(1f)) {
                            Text("In 12 Monaten", style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.7f))
                            Text(money(inOneYear), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }
                }
            }

            // ---------- Diagramm ----------
            item { SectionTitle("Entwicklung", "bis ${Months.short(chartTo)}") }
            item {
                Panel {
                    Column(Modifier.padding(8.dp)) {
                        WealthChart(
                            values = series.map { it.second },
                            highlightIndex = series.indexOfFirst { it.first == now },
                        )
                        Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
                            Text(Months.short(chartFrom), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                            Text("● heute", style = MaterialTheme.typography.labelSmall, color = Mint, modifier = Modifier.weight(1f))
                            Text(Months.short(chartTo), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(
                            "Die Zukunft rechnet mit deinen festen Posten und schon eingetragenen Ausgaben. " +
                                "Was du noch ausgibst, kommt dazu.",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 10.dp)
                        )
                    }
                }
            }

            // ---------- Startvermögen ----------
            item { SectionTitle("Startpunkt") }
            item {
                Panel {
                    Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Vermögen am 1. ${Months.name(b.startMonth)}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(money(b.startBalance), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.width(8.dp))
                        FilledTonalButton(onClick = { editStart = true }) { Text("Ändern") }
                    }
                    Text(
                        "Trag hier ein, wie viel Geld du zu Beginn eines Monats hattest. Ab da rechnet die App jeden Monat weiter.",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 10.dp, end = 10.dp, bottom = 10.dp)
                    )
                }
            }

            // ---------- Verlauf ----------
            item { SectionTitle("Monat für Monat") }
            item {
                Panel {
                    history.forEach { (month, wealth) ->
                        val s = b.summary(month)
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onOpenMonth(month) }
                                .padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    Months.name(month) + if (month == now) "  ●" else if (month > now) "  (Vorschau)" else "",
                                    style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold,
                                    color = if (month > now) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    "übrig ${moneySigned(s.left)}" + if (s.saved > 0) " · gespart ${money(s.saved)}" else "",
                                    style = MaterialTheme.typography.labelMedium, color = moneyColor(s.left)
                                )
                            }
                            Text(money(wealth), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }

    if (editStart) {
        StartBalanceDialog(
            balance = b.startBalance,
            month = b.startMonth,
            onDismiss = { editStart = false },
        ) { balance, month ->
            vm.setStart(balance, month)
            editStart = false
        }
    }
    if (confirmImport) {
        AlertDialog(
            onDismissRequest = { confirmImport = false },
            title = { Text("Sicherung wiederherstellen?") },
            text = { Text("Alle aktuellen Einträge werden durch die Sicherung ersetzt.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmImport = false
                    importLauncher.launch(arrayOf("application/json", "application/octet-stream", "text/plain"))
                }) { Text("Datei wählen") }
            },
            dismissButton = { TextButton(onClick = { confirmImport = false }) { Text("Abbrechen") } },
        )
    }
}
