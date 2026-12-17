@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package de.nico.haushalt.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import de.nico.haushalt.data.Categories
import de.nico.haushalt.data.Entry
import de.nico.haushalt.data.Interval
import de.nico.haushalt.data.Months
import de.nico.haushalt.data.Recurring
import kotlinx.coroutines.delay

// ---------- Einzelne Ausgabe / Einnahme ----------

@Composable
fun EntrySheet(
    initial: Entry,
    onDismiss: () -> Unit,
    onSave: (Entry) -> Unit,
    onDelete: (() -> Unit)?,
) {
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var income by remember { mutableStateOf(initial.income) }
    var amount by remember { mutableStateOf(if (initial.amount > 0) centsToInput(initial.amount) else "") }
    var title by remember { mutableStateOf(initial.title) }
    var category by remember { mutableStateOf(initial.category) }
    var day by remember { mutableIntStateOf(initial.day) }
    val days = Months.days(initial.month)
    val parsed = parseMoney(amount)
    val focus = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        if (initial.id == 0L) {
            delay(300)
            runCatching { focus.requestFocus() }
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet, containerColor = MaterialTheme.colorScheme.surfaceContainer) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                if (initial.id == 0L) "Neu im ${Months.name(initial.month)}" else "Bearbeiten",
                style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold
            )
            PillToggle(listOf("Ausgabe", "Einnahme"), if (income) 1 else 0, onSelect = { i ->
                val nowIncome = i == 1
                if (nowIncome != income) {
                    income = nowIncome
                    category = Categories.listFor(nowIncome, fixed = false).first().key
                }
            })
            MoneyField(amount, { amount = it }, "Betrag", Modifier.focusRequester(focus))
            OutlinedTextField(
                value = title, onValueChange = { title = it },
                label = { Text("Wofür? (optional)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
            )
            Text("Kategorie", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Categories.listFor(income, fixed = false).forEach { c ->
                    ChoiceChip(c.emoji, c.label, c.key == category) { category = c.key }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Tag", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                FilledTonalIconButton(onClick = { day = if (day <= 1) days else day - 1 }) { Icon(Icons.Rounded.Remove, "Tag zurück") }
                Text(
                    "$day. ${Months.nameOnly(initial.month)}",
                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
                FilledTonalIconButton(onClick = { day = if (day >= days) 1 else day + 1 }) { Icon(Icons.Rounded.Add, "Tag vor") }
            }
            Button(
                onClick = {
                    val c = parsed ?: return@Button
                    onSave(initial.copy(income = income, amount = c, title = title.trim(), category = category, day = day))
                },
                enabled = parsed != null && parsed > 0,
                modifier = Modifier.fillMaxWidth().height(54.dp),
                shape = RoundedCornerShape(18.dp),
            ) { Text("Speichern", fontWeight = FontWeight.Bold) }
            if (onDelete != null) {
                TextButton(onClick = onDelete, modifier = Modifier.fillMaxWidth()) {
                    Text("Löschen", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

// ---------- Fester Posten ----------

@Composable
fun RecurringSheet(
    initial: Recurring,
    /** Ab welchem Monat eine Änderung gelten soll (bei bestehenden Posten) */
    fromMonth: Int,
    onDismiss: () -> Unit,
    onSave: (Recurring, Int?) -> Unit,
    onEnd: (() -> Unit)?,
    onDelete: (() -> Unit)?,
) {
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isNew = initial.id == 0L
    var income by remember { mutableStateOf(initial.income) }
    var amount by remember { mutableStateOf(if (initial.amount > 0) centsToInput(initial.amount) else "") }
    var title by remember { mutableStateOf(initial.title) }
    var category by remember { mutableStateOf(initial.category) }
    var interval by remember { mutableStateOf(initial.interval) }
    var start by remember { mutableIntStateOf(initial.start) }
    val canSplit = !isNew && fromMonth > initial.start
    var onlyFromNow by remember { mutableStateOf(true) }
    var confirmDelete by remember { mutableStateOf(false) }
    val parsed = parseMoney(amount)

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet, containerColor = MaterialTheme.colorScheme.surfaceContainer) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                if (isNew) "Fester Posten" else "Festen Posten bearbeiten",
                style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold
            )
            PillToggle(listOf("Fixkosten", "Einnahme"), if (income) 1 else 0, onSelect = { i ->
                val nowIncome = i == 1
                if (nowIncome != income) {
                    income = nowIncome
                    category = Categories.listFor(nowIncome, fixed = true).first().key
                }
            })
            MoneyField(amount, { amount = it }, if (income) "Betrag (netto)" else "Betrag")
            OutlinedTextField(
                value = title, onValueChange = { title = it },
                label = { Text(if (income) "Name, z. B. Gehalt" else "Name, z. B. Miete") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
            )
            Text("Kategorie", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Categories.listFor(income, fixed = true).forEach { c ->
                    ChoiceChip(c.emoji, c.label, c.key == category) { category = c.key }
                }
            }
            Text("Wie oft?", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Interval.entries.forEach { iv ->
                    ChoiceChip("", iv.label.replaceFirstChar { it.uppercase() }, iv == interval) { interval = iv }
                }
            }
            if (isNew) {
                Text(
                    if (interval == Interval.MONTHLY) "Ab welchem Monat?" else "Wann ist es das erste Mal fällig?",
                    style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                MonthStepper(start, onPrev = { start-- }, onNext = { start++ })
            } else if (canSplit) {
                Text("Änderung gilt …", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                PillToggle(
                    listOf("ab ${Months.short(fromMonth)}", "auch rückwirkend"),
                    if (onlyFromNow) 0 else 1,
                    onSelect = { onlyFromNow = it == 0 },
                )
            }
            Button(
                onClick = {
                    val c = parsed ?: return@Button
                    val r = initial.copy(
                        income = income, amount = c, title = title.trim(), category = category,
                        interval = interval, start = if (isNew) start else initial.start
                    )
                    onSave(r, if (canSplit && onlyFromNow) fromMonth else null)
                },
                enabled = parsed != null && parsed > 0,
                modifier = Modifier.fillMaxWidth().height(54.dp),
                shape = RoundedCornerShape(18.dp),
            ) { Text("Speichern", fontWeight = FontWeight.Bold) }
            if (!isNew) {
                Row {
                    if (onEnd != null && canSplit) {
                        OutlinedButton(onClick = onEnd, modifier = Modifier.weight(1f)) {
                            Text("Ab ${Months.short(fromMonth)} beenden")
                        }
                        Spacer(Modifier.width(10.dp))
                    }
                    if (onDelete != null) {
                        OutlinedButton(onClick = { confirmDelete = true }, modifier = Modifier.weight(1f)) {
                            Text("Ganz löschen", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }

    if (confirmDelete && onDelete != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Ganz löschen?") },
            text = {
                Text("Der Posten verschwindet aus allen Monaten – auch aus vergangenen. Wenn er nur ab jetzt wegfallen soll, nimm lieber „beenden“.")
            },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; onDelete() }) {
                    Text("Löschen", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Abbrechen") } },
        )
    }
}

// ---------- Startvermögen ----------

@Composable
fun StartBalanceDialog(
    balance: Long,
    month: Int,
    onDismiss: () -> Unit,
    onSave: (Long, Int) -> Unit,
) {
    var amount by remember { mutableStateOf(centsToInput(kotlin.math.abs(balance))) }
    var negative by remember { mutableStateOf(balance < 0) }
    var m by remember { mutableIntStateOf(month) }
    val parsed = parseMoney(amount)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Vermögen eintragen") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "Wie viel Geld hattest du zu Beginn dieses Monats insgesamt (Konto + Ersparnisse)?",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                MonthStepper(m, onPrev = { m-- }, onNext = { m++ })
                PillToggle(listOf("Guthaben", "Im Minus"), if (negative) 1 else 0, onSelect = { negative = it == 1 })
                MoneyField(amount, { amount = it }, "Betrag")
            }
        },
        confirmButton = {
            TextButton(
                enabled = parsed != null,
                onClick = {
                    val c = parsed ?: return@TextButton
                    onSave(if (negative) -c else c, m)
                }
            ) { Text("Speichern") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Abbrechen") } },
    )
}
