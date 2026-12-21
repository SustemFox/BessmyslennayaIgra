package com.sustemfox.bessmyslennayaigra

import android.content.SharedPreferences
import java.util.Calendar
import org.json.JSONArray
import org.json.JSONObject

private const val PREFIX = "card:"
fun SharedPreferences.Editor.card(e: DiaryEntry) = putString(PREFIX + e.phrase, JSONObject()
    .put("rank", e.rank).put("score", e.score).put("count", e.count)
    .put("date", e.date).put("star", e.star).toString())

fun readDiary(prefs: SharedPreferences): List<DiaryEntry> {
    val old = prefs.getString("diary", null)
    if (old != null) {
        val rows = runCatching { JSONArray(old) }.getOrNull() ?: JSONArray()
        if (rows.length() == 0 && old.trim() != "[]") prefs.edit().putString("legacyRaw",old).apply()
        val entries = linkedMapOf<String, DiaryEntry>()
        for (i in 0 until rows.length()) {
            val o = rows.optJSONObject(i) ?: continue
            val key = o.optString("phrase").trim()
            if (key.isBlank()) continue
            entries[key] = combine(entries[key], DiaryEntry(o.optInt("score"), key,
                o.optString("rank"), o.optInt("count", 1).coerceAtLeast(1)))
        }
        val edit = prefs.edit().remove("diary")
        entries.values.forEach { edit.card(it) }
        edit.apply()
    }
    return prefs.all.mapNotNull { (k,v) ->
        if (!k.startsWith(PREFIX)) return@mapNotNull null
        val o = runCatching { JSONObject(v as String) }.getOrNull() ?: return@mapNotNull null
        DiaryEntry(o.optInt("score"), k.removePrefix(PREFIX), o.optString("rank"),
            o.optInt("count",1), o.optLong("date"), o.optBoolean("star"))
    }
}
fun clearCards(prefs: SharedPreferences) {
    val edit = prefs.edit().remove("diary")
    prefs.all.keys.filter { it.startsWith(PREFIX) }.forEach { edit.remove(it) }
    edit.apply()
}
fun copyProgress(source: SharedPreferences, dest: SharedPreferences, backup: Boolean): Boolean {
    val values = source.all
    if (values.isEmpty() || (!backup && "backupAt" !in values)) return false
    val edit = dest.edit().clear()
    values.forEach { (k,v) -> if (k != "backupAt") when (v) {
        is Int -> edit.putInt(k,v)
        is Long -> edit.putLong(k,v)
        is Float -> edit.putFloat(k,v)
        is Boolean -> edit.putBoolean(k,v)
        is String -> edit.putString(k,v)
        is Set<*> -> edit.putStringSet(k,v.filterIsInstance<String>().toSet())
        else -> Unit
    } }
    if (backup) edit.putLong("backupAt",System.currentTimeMillis())
    return edit.commit()
}
private fun dayStart(): Long = Calendar.getInstance().apply {
    set(Calendar.HOUR_OF_DAY,0); set(Calendar.MINUTE,0); set(Calendar.SECOND,0); set(Calendar.MILLISECOND,0)
}.timeInMillis
fun todayTime(prefs: SharedPreferences, day: Long = dayStart()) =
    if (prefs.getLong("day", -1) == day) prefs.getLong("today",0) else 0L

class Progress(private val prefs: SharedPreferences) {
    val cards = readDiary(prefs).associateBy { it.phrase }.toMutableMap()
    private val dirty = mutableSetOf<String>()
    private var clicks = prefs.getInt("total_clicks",0)
    private var peak = prefs.getInt("peak",0)
    private var best = prefs.getInt("chain",0)
    private val sessions = prefs.getInt("sessions",0) + 1
    fun hit(series: Int, speed: Int) {
        clicks++
        peak = maxOf(peak,speed)
        best = maxOf(best,series)
    }
    fun add(entry: DiaryEntry) {
        val key = entry.phrase.trim()
        cards[key] = combine(cards[key],entry.copy(phrase = key,date = System.currentTimeMillis()))
        dirty.add(key)
    }
    fun save(score: Int, elapsed: Long, eggs: Set<String>, speedEgg: Boolean) {
        val day = dayStart()
        val today = minOf(elapsed,(System.currentTimeMillis()-day).coerceAtLeast(0L))
        val edit = prefs.edit().putInt("score",score).putInt("best_score",maxOf(score,prefs.getInt("best_score",0)))
            .putLong("time_played_ms",prefs.getLong("time_played_ms",0).coerceAtLeast(0L)+elapsed)
            .putLong("day",day).putLong("today",todayTime(prefs,day)+today)
            .putInt("sessions",sessions).putInt("total_clicks",clicks)
            .putInt("peak",peak).putInt("chain",best).putStringSet("eggs_found",eggs)
            .putBoolean("easter_egg_found",speedEgg)
        dirty.forEach { edit.card(cards.getValue(it)) }
        dirty.clear()
        edit.apply()
    }
}

fun SharedPreferences.ledger(): Ledger {
    val cycles = getInt("nothing",0)
    val current = getInt("score",0)
    return Ledger(if (cycles == 0) maxOf(current,getInt("best_score",0)) else current,
        getLong("past",0L),cycles,getStringSet("owned",emptySet())?.toSet().orEmpty())
}
fun SharedPreferences.changeLedger(change: (Ledger) -> Ledger): Ledger {
    val old = ledger()
    val next = change(old)
    if (next != old) edit().putInt("score",next.score).putLong("past",next.past)
        .putInt("best_score",maxOf(getInt("best_score",0),old.score))
        .putInt("nothing",next.nothing).putStringSet("owned",next.owned).apply()
    return next
}
