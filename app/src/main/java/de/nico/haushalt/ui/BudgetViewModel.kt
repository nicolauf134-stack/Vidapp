package de.nico.haushalt.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import de.nico.haushalt.data.Budget
import de.nico.haushalt.data.Entry
import de.nico.haushalt.data.Months
import de.nico.haushalt.data.Recurring
import de.nico.haushalt.data.Store
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class BudgetViewModel(app: Application) : AndroidViewModel(app) {
    private val ctx: Application get() = getApplication()
    private val saveLock = Mutex()

    val budget = MutableStateFlow(Store.load(app))
    val month = MutableStateFlow(Months.current())
    val messages = MutableSharedFlow<String>(extraBufferCapacity = 8)

    fun say(text: String) {
        messages.tryEmit(text)
    }

    private fun update(change: (Budget) -> Budget) {
        budget.value = change(budget.value)
        viewModelScope.launch(Dispatchers.IO) {
            saveLock.withLock {
                runCatching { Store.save(ctx, budget.value) }
                    .onFailure { say("Speichern fehlgeschlagen: ${it.message}") }
            }
        }
    }

    // ---------- Monat wechseln ----------

    fun prevMonth() {
        month.value = month.value - 1
    }

    fun nextMonth() {
        month.value = month.value + 1
    }

    fun goToday() {
        month.value = Months.current()
    }

    // ---------- Einzelne Ausgaben / Einnahmen ----------

    fun saveEntry(e: Entry) = update { b ->
        if (e.id == 0L) {
            b.copy(entries = b.entries + e.copy(id = b.nextId), nextId = b.nextId + 1)
        } else {
            b.copy(entries = b.entries.map { if (it.id == e.id) e else it })
        }
    }

    fun deleteEntry(id: Long) = update { b -> b.copy(entries = b.entries.filterNot { it.id == id }) }

    // ---------- Feste Posten ----------

    /**
     * Speichert einen festen Posten. Wird ein bestehender Posten ab [fromMonth] geändert,
     * bleibt der alte Betrag für die Monate davor erhalten.
     */
    fun saveRecurring(r: Recurring, fromMonth: Int?) = update { b ->
        val old = b.recurring.firstOrNull { it.id == r.id }
        when {
            r.id == 0L || old == null ->
                b.copy(recurring = b.recurring + r.copy(id = b.nextId), nextId = b.nextId + 1)

            fromMonth != null && fromMonth > old.start -> {
                val ended = old.copy(end = fromMonth - 1)
                val fresh = r.copy(id = b.nextId, start = fromMonth, end = old.end)
                b.copy(
                    recurring = b.recurring.map { if (it.id == old.id) ended else it } + fresh,
                    nextId = b.nextId + 1
                )
            }

            else -> b.copy(recurring = b.recurring.map { if (it.id == r.id) r.copy(start = old.start, end = old.end) else it })
        }
    }

    /** Beendet einen festen Posten: ab [fromMonth] fällt er weg. */
    fun endRecurring(id: Long, fromMonth: Int) = update { b ->
        val old = b.recurring.firstOrNull { it.id == id } ?: return@update b
        if (fromMonth <= old.start) {
            b.copy(recurring = b.recurring.filterNot { it.id == id })
        } else {
            b.copy(recurring = b.recurring.map { if (it.id == id) it.copy(end = fromMonth - 1) else it })
        }
    }

    fun deleteRecurring(id: Long) = update { b -> b.copy(recurring = b.recurring.filterNot { it.id == id }) }

    // ---------- Vermögen ----------

    fun setStart(balance: Long, startMonth: Int) = update { b -> b.copy(startBalance = balance, startMonth = startMonth) }

    // ---------- Sichern / Wiederherstellen ----------

    fun exportTo(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val out = ctx.contentResolver.openOutputStream(uri, "wt") ?: error("Datei nicht beschreibbar")
                out.use { it.write(Store.toJson(budget.value).toByteArray()) }
            }.onSuccess { say("Daten gesichert") }
                .onFailure { say("Sichern fehlgeschlagen: ${it.message}") }
        }
    }

    fun importFrom(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val input = ctx.contentResolver.openInputStream(uri) ?: error("Datei nicht lesbar")
                val text = input.use { it.readBytes().toString(Charsets.UTF_8) }
                Store.fromJson(text)
            }.onSuccess { b ->
                update { b }
                say("Daten wiederhergestellt")
            }.onFailure { say("Das ist keine gültige Sicherung") }
        }
    }
}
