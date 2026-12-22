package io.github.gasrnd.poolplan

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** What the widgets draw: the latest picture Pool & Plan handed over, and which list each widget shows. */
object Store {
    private fun prefs(c: Context) = c.getSharedPreferences("pp", Context.MODE_PRIVATE)

    fun saveSnapshot(c: Context, json: String) =
        prefs(c).edit().putString("snap", json).putLong("snapAt", System.currentTimeMillis()).apply()

    fun snapshot(c: Context): JSONObject? =
        prefs(c).getString("snap", null)?.let { try { JSONObject(it) } catch (_: Exception) { null } }

    fun snapAt(c: Context): Long = prefs(c).getLong("snapAt", 0)

    fun listFor(c: Context, widgetId: Int): String = prefs(c).getString("list_$widgetId", "@today") ?: "@today"
    fun setListFor(c: Context, widgetId: Int, key: String) = prefs(c).edit().putString("list_$widgetId", key).apply()
    fun forget(c: Context, widgetId: Int) = prefs(c).edit().remove("list_$widgetId").remove("cal_$widgetId").apply()

    /** The calendar widget's view: "1", "3", "5", "w" (week) or "m" (month); null = by the widget's width. */
    fun calMode(c: Context, widgetId: Int): String? = prefs(c).getString("cal_$widgetId", null)
    fun setCalMode(c: Context, widgetId: Int, mode: String) = prefs(c).edit().putString("cal_$widgetId", mode).apply()

    /** The month the calendar widget shows ("2027-01"); null = the current month. */
    fun calMonth(c: Context, widgetId: Int): String? = prefs(c).getString("calm_$widgetId", null)
    fun setCalMonth(c: Context, widgetId: Int, ym: String?) = prefs(c).edit().apply { if (ym == null) remove("calm_$widgetId") else putString("calm_$widgetId", ym) }.apply()

    /** The lists in the picture, as (key, name) pairs; Today and Upcoming when there is no picture yet. */
    fun lists(c: Context): List<Pair<String, String>> {
        val arr: JSONArray = snapshot(c)?.optJSONArray("lists") ?: return listOf("@today" to "Today", "@days" to "Upcoming")
        return (0 until arr.length()).map { arr.getJSONObject(it) }.map { it.optString("key") to it.optString("name") }
    }

    fun list(c: Context, key: String): JSONObject? {
        val arr = snapshot(c)?.optJSONArray("lists") ?: return null
        for (i in 0 until arr.length()) { val o = arr.getJSONObject(i); if (o.optString("key") == key) return o }
        return null
    }

    /** Takes a task out of the picture right away (it was ticked in a widget); the next picture from the app confirms it. */
    fun dropTask(c: Context, id: String) {
        val snap = snapshot(c) ?: return
        fun walk(o: Any?) {
            when (o) {
                is JSONObject -> {
                    val its = o.optJSONArray("items")
                    if (its != null) {
                        val keep = JSONArray()
                        var gone = 0
                        for (i in 0 until its.length()) {
                            val x = its.opt(i)
                            if (x is JSONObject && x.optString("id") == id) gone++ else keep.put(x)
                        }
                        if (gone > 0) {
                            o.put("items", keep)
                            if (o.has("count")) o.put("count", maxOf(0, o.optInt("count") - gone))
                        }
                    }
                    val ks = o.keys().asSequence().toList()
                    for (k in ks) { val v = o.opt(k); if (v is JSONObject || v is JSONArray) walk(v) }
                }
                is JSONArray -> for (i in 0 until o.length()) walk(o.opt(i))
            }
        }
        walk(snap)
        // a list's count is the sum of its groups
        snap.optJSONArray("lists")?.let { ls ->
            for (i in 0 until ls.length()) {
                val l = ls.optJSONObject(i) ?: continue
                val gs = l.optJSONArray("groups") ?: continue
                if (l.has("count")) l.put("count", (0 until gs.length()).sumOf { gs.optJSONObject(it)?.optJSONArray("items")?.length() ?: 0 })
            }
        }
        prefs(c).edit().putString("snap", snap.toString()).apply()
    }
}
