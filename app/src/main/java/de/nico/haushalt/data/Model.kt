package de.nico.haushalt.data

import java.util.Calendar

/** Beträge werden in Cent gespeichert, damit es keine Rundungsfehler gibt. */
typealias Cents = Long

/** Ein Monat als fortlaufende Zahl: Jahr * 12 + (Monat - 1). */
object Months {
    private val names = listOf(
        "Januar", "Februar", "März", "April", "Mai", "Juni",
        "Juli", "August", "September", "Oktober", "November", "Dezember"
    )
    private val shortNames = listOf("Jan", "Feb", "Mär", "Apr", "Mai", "Jun", "Jul", "Aug", "Sep", "Okt", "Nov", "Dez")

    fun of(year: Int, month1: Int) = year * 12 + (month1 - 1)
    fun year(m: Int) = m / 12
    fun month1(m: Int) = m % 12 + 1

    fun current(): Int {
        val c = Calendar.getInstance()
        return of(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1)
    }

    fun today(): Int = Calendar.getInstance().get(Calendar.DAY_OF_MONTH)

    fun days(m: Int): Int {
        val c = Calendar.getInstance()
        c.clear()
        c.set(year(m), month1(m) - 1, 1)
        return c.getActualMaximum(Calendar.DAY_OF_MONTH)
    }

    fun name(m: Int) = "${names[month1(m) - 1]} ${year(m)}"
    fun nameOnly(m: Int) = names[month1(m) - 1]
    fun short(m: Int) = "${shortNames[month1(m) - 1]} ${(year(m) % 100).toString().padStart(2, '0')}"
}

enum class Interval(val months: Int, val label: String) {
    MONTHLY(1, "monatlich"),
    QUARTERLY(3, "alle 3 Monate"),
    HALFYEARLY(6, "halbjährlich"),
    YEARLY(12, "jährlich"),
}

data class Category(val key: String, val emoji: String, val label: String)

object Categories {
    const val SAVE = "sparen"

    val expense = listOf(
        Category("lebensmittel", "🛒", "Lebensmittel"),
        Category("auto", "⛽", "Auto & Tanken"),
        Category("essen", "🍔", "Essen gehen"),
        Category("freizeit", "🎉", "Freizeit"),
        Category("shopping", "🛍️", "Shopping"),
        Category("gesundheit", "💊", "Gesundheit"),
        Category("haushalt", "🏠", "Haushalt"),
        Category("geschenke", "🎁", "Geschenke"),
        Category(SAVE, "🐷", "Sparen"),
        Category("sonstiges", "📦", "Sonstiges"),
    )

    val fixed = listOf(
        Category("miete", "🏠", "Miete & Wohnen"),
        Category("energie", "⚡", "Strom & Energie"),
        Category("handy", "📱", "Handy & Internet"),
        Category("versicherung", "🛡️", "Versicherung"),
        Category("auto", "🚗", "Auto"),
        Category("abos", "📺", "Abos & Streaming"),
        Category("kredit", "💳", "Kredit & Raten"),
        Category("sport", "🏋️", "Sport"),
        Category(SAVE, "🐷", "Sparen"),
        Category("sonstiges", "📦", "Sonstiges"),
    )

    val income = listOf(
        Category("gehalt", "💼", "Gehalt"),
        Category("nebenjob", "💰", "Nebenjob"),
        Category("kindergeld", "👶", "Kindergeld"),
        Category("erstattung", "↩️", "Erstattung"),
        Category("geschenk", "🎁", "Geschenk"),
        Category("sonstiges", "📦", "Sonstiges"),
    )

    fun listFor(income: Boolean, fixed: Boolean): List<Category> = when {
        income -> this.income
        fixed -> this.fixed
        else -> expense
    }

    fun find(key: String, income: Boolean, fixed: Boolean): Category =
        listFor(income, fixed).firstOrNull { it.key == key } ?: listFor(income, fixed).last()
}

/** Fester Posten, der sich wiederholt: Gehalt, Miete, Versicherung … */
data class Recurring(
    val id: Long,
    val title: String,
    val amount: Cents,
    val income: Boolean,
    val category: String,
    val interval: Interval,
    /** erster Monat */
    val start: Int,
    /** letzter Monat (einschließlich), null = läuft weiter */
    val end: Int? = null,
) {
    fun activeIn(m: Int): Boolean =
        m >= start && (end == null || m <= end) && (m - start) % interval.months == 0

    /** läuft in diesem oder einem späteren Monat noch */
    fun runningFrom(m: Int): Boolean = end == null || end >= m

    val monthlyAverage: Cents get() = amount / interval.months
    val cat: Category get() = Categories.find(category, income, fixed = true)
    val label: String get() = title.ifBlank { cat.label }
}

/** Einzelne Ausgabe oder Einnahme in einem Monat. */
data class Entry(
    val id: Long,
    val title: String,
    val amount: Cents,
    val income: Boolean,
    val category: String,
    val month: Int,
    val day: Int,
) {
    val cat: Category get() = Categories.find(category, income, fixed = false)
    val label: String get() = title.ifBlank { cat.label }
}

data class MonthSummary(
    val month: Int,
    val income: Cents,
    val fixed: Cents,
    val variable: Cents,
    /** davon in "Sparen" gesteckt – bleibt im Vermögen */
    val saved: Cents,
) {
    val spent: Cents get() = fixed + variable
    /** Was nach allen Kosten übrig bleibt */
    val left: Cents get() = income - fixed - variable
    /** Wie sich das Gesamtvermögen in diesem Monat ändert (Gespartes zählt mit) */
    val wealthChange: Cents get() = left + saved
}

data class Budget(
    val recurring: List<Recurring> = emptyList(),
    val entries: List<Entry> = emptyList(),
    /** Vermögen zu Beginn von [startMonth] */
    val startBalance: Cents = 0,
    val startMonth: Int = Months.current(),
    val nextId: Long = 1,
) {
    fun recurringIn(m: Int): List<Recurring> =
        recurring.filter { it.activeIn(m) }.sortedWith(compareBy<Recurring>({ !it.income }, { -it.amount }))

    fun entriesIn(m: Int): List<Entry> =
        entries.filter { it.month == m }.sortedWith(compareByDescending<Entry> { it.day }.thenByDescending { it.id })

    fun summary(m: Int): MonthSummary {
        var income = 0L
        var fixed = 0L
        var variable = 0L
        var saved = 0L
        for (r in recurring) {
            if (!r.activeIn(m)) continue
            if (r.income) income += r.amount else {
                fixed += r.amount
                if (r.category == Categories.SAVE) saved += r.amount
            }
        }
        for (e in entries) {
            if (e.month != m) continue
            if (e.income) income += e.amount else {
                variable += e.amount
                if (e.category == Categories.SAVE) saved += e.amount
            }
        }
        return MonthSummary(m, income, fixed, variable, saved)
    }

    /** Vermögen am Ende von Monat [m]. */
    fun wealthAt(m: Int): Cents {
        if (m < startMonth) return startBalance
        var w = startBalance
        for (x in startMonth..m) w += summary(x).wealthChange
        return w
    }

    /** Vermögen am Ende jedes Monats von [from] bis [to]. */
    fun wealthSeries(from: Int, to: Int): List<Pair<Int, Cents>> {
        var w = startBalance
        val out = mutableListOf<Pair<Int, Cents>>()
        var m = minOf(from, startMonth)
        while (m <= to) {
            if (m >= startMonth) w += summary(m).wealthChange
            if (m >= from) out += m to (if (m < startMonth) startBalance else w)
            m++
        }
        return out
    }

    /** Durchschnitt pro Monat aus den festen Posten, die ab [m] laufen. */
    fun monthlyFixedIncome(m: Int): Cents = recurring.filter { it.income && it.runningFrom(m) && it.start <= m }.sumOf { it.monthlyAverage }
    fun monthlyFixedCosts(m: Int): Cents = recurring.filter { !it.income && it.runningFrom(m) && it.start <= m }.sumOf { it.monthlyAverage }
}
