package de.nico.haushalt.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Speichert alles als JSON im App-Speicher (und kann es als Datei sichern / wiederherstellen). */
object Store {
    private fun file(ctx: Context) = File(ctx.filesDir, "haushalt.json")

    fun load(ctx: Context): Budget = runCatching {
        val f = file(ctx)
        if (!f.exists()) Budget() else fromJson(f.readText())
    }.getOrElse { Budget() }

    fun save(ctx: Context, b: Budget) {
        val f = file(ctx)
        val tmp = File(ctx.filesDir, "haushalt.json.tmp")
        tmp.writeText(toJson(b))
        if (!tmp.renameTo(f)) {
            f.writeText(tmp.readText())
            tmp.delete()
        }
    }

    fun toJson(b: Budget): String {
        val o = JSONObject()
        o.put("version", 1)
        o.put("startBalance", b.startBalance)
        o.put("startMonth", b.startMonth)
        o.put("nextId", b.nextId)
        val rec = JSONArray()
        b.recurring.forEach { r ->
            val j = JSONObject()
            j.put("id", r.id)
            j.put("title", r.title)
            j.put("amount", r.amount)
            j.put("income", r.income)
            j.put("category", r.category)
            j.put("interval", r.interval.name)
            j.put("start", r.start)
            if (r.end != null) j.put("end", r.end)
            rec.put(j)
        }
        o.put("recurring", rec)
        val ent = JSONArray()
        b.entries.forEach { e ->
            val j = JSONObject()
            j.put("id", e.id)
            j.put("title", e.title)
            j.put("amount", e.amount)
            j.put("income", e.income)
            j.put("category", e.category)
            j.put("month", e.month)
            j.put("day", e.day)
            ent.put(j)
        }
        o.put("entries", ent)
        return o.toString(2)
    }

    fun fromJson(text: String): Budget {
        val o = JSONObject(text)
        val rec = mutableListOf<Recurring>()
        val ra = o.optJSONArray("recurring") ?: JSONArray()
        for (i in 0 until ra.length()) {
            val j = ra.getJSONObject(i)
            rec += Recurring(
                id = j.getLong("id"),
                title = j.optString("title", ""),
                amount = j.getLong("amount"),
                income = j.optBoolean("income", false),
                category = j.optString("category", "sonstiges"),
                interval = runCatching { Interval.valueOf(j.optString("interval", "MONTHLY")) }.getOrDefault(Interval.MONTHLY),
                start = j.getInt("start"),
                end = if (j.has("end") && !j.isNull("end")) j.getInt("end") else null,
            )
        }
        val ent = mutableListOf<Entry>()
        val ea = o.optJSONArray("entries") ?: JSONArray()
        for (i in 0 until ea.length()) {
            val j = ea.getJSONObject(i)
            ent += Entry(
                id = j.getLong("id"),
                title = j.optString("title", ""),
                amount = j.getLong("amount"),
                income = j.optBoolean("income", false),
                category = j.optString("category", "sonstiges"),
                month = j.getInt("month"),
                day = j.optInt("day", 1),
            )
        }
        val maxId = (rec.map { it.id } + ent.map { it.id }).maxOrNull() ?: 0L
        return Budget(
            recurring = rec,
            entries = ent,
            startBalance = o.optLong("startBalance", 0L),
            startMonth = o.optInt("startMonth", Months.current()),
            nextId = maxOf(o.optLong("nextId", 1L), maxId + 1),
        )
    }
}
