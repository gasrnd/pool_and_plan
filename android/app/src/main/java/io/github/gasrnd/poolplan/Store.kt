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
}
