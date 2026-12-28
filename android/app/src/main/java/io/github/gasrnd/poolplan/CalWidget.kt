package io.github.gasrnd.poolplan

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import org.json.JSONArray
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

/**
 * Home-screen calendar with its own view buttons: 1, 3 or 5 days, the week (Monday–Sunday) or the month.
 * Day views: trips and all-day events as bars on top, time blocks below. Month: each day lists its events, then its blocks.
 */
class CalWidget : AppWidgetProvider() {

    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) {
        ids.forEach { update(c, m, it) }
        Refresh.schedule(c)
    }

    override fun onEnabled(c: Context) = Refresh.schedule(c)

    override fun onDeleted(c: Context, ids: IntArray) = ids.forEach { Store.forget(c, it) }

    override fun onAppWidgetOptionsChanged(c: Context, m: AppWidgetManager, id: Int, options: Bundle) = update(c, m, id)

    override fun onReceive(c: Context, intent: Intent) {
        super.onReceive(c, intent)
        when (intent.action) {
            ACTION_REFRESH -> Refresh.now(c)
            ACTION_MODE -> {
                val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, -1)
                val mode = intent.getStringExtra("mode") ?: return
                if (id < 0) return
                Store.setCalMode(c, id, mode)
                Store.setCalMonth(c, id, null)
                update(c, AppWidgetManager.getInstance(c), id)
            }
            ACTION_MONTH -> {
                val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, -1)
                if (id < 0) return
                val step = intent.getIntExtra("step", 0)
                val now = YearMonth.now()
                val cur = Store.calMonth(c, id)?.let { try { YearMonth.parse(it) } catch (_: Exception) { null } } ?: now
                // one month back to six ahead: what the app's picture covers
                val next = if (step == 0) now else cur.plusMonths(step.toLong()).let { if (it < now.minusMonths(1)) now.minusMonths(1) else if (it > now.plusMonths(6)) now.plusMonths(6) else it }
                Store.setCalMonth(c, id, if (next == now) null else next.toString())
                update(c, AppWidgetManager.getInstance(c), id)
            }
        }
    }

    companion object {
        const val ACTION_REFRESH = "io.github.gasrnd.poolplan.CAL_REFRESH"
        const val ACTION_MODE = "io.github.gasrnd.poolplan.CAL_MODE"
        const val ACTION_MONTH = "io.github.gasrnd.poolplan.CAL_MONTH"
        private val MODES = listOf("1" to R.id.m1, "3" to R.id.m3, "5" to R.id.m5, "w" to R.id.mw, "m" to R.id.mm)
        private val COLS = intArrayOf(R.id.c0, R.id.c1, R.id.c2, R.id.c3, R.id.c4, R.id.c5, R.id.c6)
        private val LABELS = intArrayOf(R.id.d0, R.id.d1, R.id.d2, R.id.d3, R.id.d4, R.id.d5, R.id.d6)
        private val CELLS = intArrayOf(R.id.b0, R.id.b1, R.id.b2, R.id.b3, R.id.b4, R.id.b5, R.id.b6)
        private val MCELLS = intArrayOf(R.id.mc0, R.id.mc1, R.id.mc2, R.id.mc3, R.id.mc4, R.id.mc5, R.id.mc6)
        private const val IMM = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE

        private fun tint(color: Int, alpha: Int) = Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color))
        private fun open(c: Context, code: Int, kind: String, id: String) =
            PendingIntent.getActivity(c, code, MainActivity.openIntent(c, kind, id, "cal"), IMM)

        fun update(c: Context, m: AppWidgetManager, id: Int) {
            val o = m.getAppWidgetOptions(id)
            val w = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 250)
            val h = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 180)
            m.updateAppWidget(id, build(c, id, w, h))
        }

        /** The widget's picture for a size in dp (also used by the tests). */
        fun build(c: Context, id: Int, w: Int, h: Int): RemoteViews {
            val mode = Store.calMode(c, id) ?: when { w < 200 -> "1"; w < 330 -> "3"; else -> "5" }
            val rv = RemoteViews(c.packageName, if (mode == "m") R.layout.widget_cal_month else R.layout.widget_cal)
            header(c, rv, id, mode)

            val cal: JSONObject? = Store.snapshot(c)?.optJSONObject("cal")
            val keys = cal?.optJSONArray("keys")
            val days = cal?.optJSONArray("days")
            if (cal == null || keys == null || days == null || keys.length() == 0) {
                rv.setTextViewText(R.id.cal_empty, "Open Pool & Plan once to fill this widget.")
                rv.setViewVisibility(R.id.cal_empty, View.VISIBLE)
                return rv
            }
            rv.setViewVisibility(R.id.cal_empty, View.GONE)
            val index = HashMap<String, Int>()
            for (i in 0 until keys.length()) index[keys.getString(i)] = i
            if (mode == "m") month(c, rv, id, cal, days, index, h) else dayViews(c, rv, id, mode, cal, days, index, w, h)
            return rv
        }

        private fun header(c: Context, rv: RemoteViews, id: Int, mode: String) {
            MODES.forEachIndexed { i, (md, view) ->
                val on = md == mode
                rv.setInt(view, "setBackgroundResource", if (on) R.drawable.w_chip_sel else R.drawable.w_chip_off)
                rv.setTextColor(view, c.getColor(if (on) R.color.w_accent else R.color.w_mute))
                val tap = Intent(c, CalWidget::class.java).setAction(ACTION_MODE)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id).putExtra("mode", md)
                rv.setOnClickPendingIntent(view, PendingIntent.getBroadcast(c, 700000 + id * 10 + i, tap, IMM))
            }
            rv.setTextViewText(R.id.cal_updated, Widgets.updatedText(c))
            if (mode == "m") {
                val ym = shownMonth(c, id)
                val name = ym.month.getDisplayName(TextStyle.FULL, Locale.getDefault()).replaceFirstChar { it.uppercase() }
                rv.setTextViewText(R.id.cal_title, if (ym.year != LocalDate.now().year) "$name ${ym.year}" else name)
                // ‹ › change month; the month's name goes back to this month
                listOf(R.id.cal_prev to -1, R.id.cal_next to 1, R.id.cal_title to 0).forEachIndexed { i, (view, step) ->
                    val tap = Intent(c, CalWidget::class.java).setAction(ACTION_MONTH)
                        .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id).putExtra("step", step)
                    rv.setOnClickPendingIntent(view, PendingIntent.getBroadcast(c, 750000 + id * 10 + i, tap, IMM))
                }
                val now = YearMonth.now()
                rv.setViewVisibility(R.id.cal_prev, if (ym > now.minusMonths(1)) View.VISIBLE else View.INVISIBLE)
                rv.setViewVisibility(R.id.cal_next, if (ym < now.plusMonths(6)) View.VISIBLE else View.INVISIBLE)
            } else rv.setTextViewText(R.id.cal_title, "Calendar")
        }

        private fun shownMonth(c: Context, id: Int): YearMonth {
            val now = YearMonth.now()
            val ym = Store.calMonth(c, id)?.let { try { YearMonth.parse(it) } catch (_: Exception) { null } } ?: return now
            return if (ym < now.minusMonths(1) || ym > now.plusMonths(6)) now else ym
        }

        /** 1, 3, 5 days from today, or the week from Monday. */
        private fun dayViews(c: Context, rv: RemoteViews, id: Int, mode: String, cal: JSONObject, days: JSONArray,
                             index: Map<String, Int>, w: Int, h: Int) {
            val today = LocalDate.now()
            val n = when (mode) { "1" -> 1; "3" -> 3; "5" -> 5; else -> 7 }
            val first = if (mode == "w") today.with(DayOfWeek.MONDAY) else today
            val dates = (0 until n).map { first.plusDays(it.toLong()) }
            val idx = dates.map { index[it.toString()] }      // position in the picture, or null if outside it

            for (i in 0 until 7) {
                val on = i < n
                rv.setViewVisibility(COLS[i], if (on) View.VISIBLE else View.GONE)
                rv.setViewVisibility(LABELS[i], if (on) View.VISIBLE else View.GONE)
                rv.removeAllViews(COLS[i])
                if (!on) continue
                val d = dates[i]
                val wd = d.dayOfWeek.getDisplayName(if (n == 7) TextStyle.NARROW else TextStyle.SHORT, Locale.getDefault())
                rv.setTextViewText(LABELS[i], if (d == today && n < 7) "Today" else "$wd ${d.dayOfMonth}")
                rv.setTextColor(LABELS[i], c.getColor(if (d == today) R.color.w_accent else R.color.w_mute))
                rv.setOnClickPendingIntent(COLS[i], open(c, 400000 + id * 10 + i, "day", d.toString()))
            }

            // bars: up to 3 rows, each event in the first row where it fits
            rv.removeAllViews(R.id.cal_bars)
            val bars = cal.optJSONArray("bars")
            val rows = mutableListOf<IntArray>()
            val barList = mutableListOf<JSONObject>()
            var hidden = 0
            val base = idx.firstOrNull() ?: -1
            if (bars != null && base >= 0) for (bi in 0 until bars.length()) {
                val b = bars.getJSONObject(bi)
                val a = maxOf(0, b.optInt("a") - base); val e = minOf(n - 1, b.optInt("b") - base)
                if (e < 0 || a > n - 1 || a > e) continue
                var row = rows.indexOfFirst { r -> (a..e).all { r[it] == -1 } }
                if (row < 0) { if (rows.size >= 3) { hidden++; continue }; rows.add(IntArray(7) { -1 }); row = rows.size - 1 }
                barList.add(b)
                for (k in a..e) rows[row][k] = barList.size - 1
            }
            rows.forEachIndexed { ri, r ->
                val bar = RemoteViews(c.packageName, R.layout.widget_cal_bar)
                for (k in 0 until 7) {
                    if (k >= n) { bar.setViewVisibility(CELLS[k], View.GONE); continue }
                    val bi = r[k]
                    if (bi < 0) { bar.setTextViewText(CELLS[k], ""); bar.setInt(CELLS[k], "setBackgroundColor", Color.TRANSPARENT); continue }
                    val b = barList[bi]
                    val col = Widgets.color(b.optInt("pr", 4), b.optInt("ec"))
                    val done = b.optBoolean("done")
                    bar.setInt(CELLS[k], "setBackgroundColor", tint(col, if (done) 0x40 else 0xA8))
                    val first = k == 0 || r[k - 1] != bi
                    bar.setTextViewText(CELLS[k], if (first) b.optString("t") else "")
                    if (done) bar.setTextColor(CELLS[k], c.getColor(R.color.w_mute))
                    bar.setOnClickPendingIntent(CELLS[k], open(c, 500000 + id * 1000 + ri * 10 + k, "task", b.optString("id")))
                }
                rv.addView(R.id.cal_bars, bar)
            }
            if (hidden > 0) rv.setTextViewText(R.id.cal_updated, "+$hidden events  " + Widgets.updatedText(c))

            // the time grid (hours, zones, blocks, now) as one picture under clickable day columns
            val gridW = w - 14
            val gridH = h - 86 - rows.size * 24
            val dayData = idx.map { p -> p?.let { days.getJSONObject(it) } }
            try {
                rv.setImageViewBitmap(R.id.cal_grid, GridRenderer.draw(c, gridW, maxOf(60, gridH), dayData, dates,
                    cal.optInt("s0", 360), cal.optInt("e0", 1380)))
            } catch (_: Exception) {
            }
        }

        /** The month as a grid of weeks; each day lists its events (trips first) and then its time blocks. */
        private fun month(c: Context, rv: RemoteViews, id: Int, cal: JSONObject, days: JSONArray, index: Map<String, Int>, h: Int) {
            val today = LocalDate.now()
            val ym = shownMonth(c, id)
            val firstOfMonth = ym.atDay(1)
            val start = firstOfMonth.with(DayOfWeek.MONDAY).let { if (it.isAfter(firstOfMonth)) it.minusWeeks(1) else it }
            val end = ym.atEndOfMonth()
            val weeks = ((end.toEpochDay() - start.toEpochDay()) / 7 + 1).toInt()
            val room = maxOf(1, ((h - 70) / weeks - 14) / 15)

            // which events cover each day (by position in the picture)
            val bars = cal.optJSONArray("bars")
            val byDay = HashMap<Int, MutableList<JSONObject>>()
            if (bars != null) for (bi in 0 until bars.length()) {
                val b = bars.getJSONObject(bi)
                for (k in b.optInt("a")..b.optInt("b")) byDay.getOrPut(k) { mutableListOf() }.add(b)
            }

            rv.removeAllViews(R.id.month_rows)
            var cell = 0
            for (wk in 0 until weeks) {
                val row = RemoteViews(c.packageName, R.layout.widget_cal_mrow)
                for (dw in 0 until 7) {
                    val d = start.plusDays((wk * 7 + dw).toLong())
                    val cid = MCELLS[dw]
                    val num = RemoteViews(c.packageName, R.layout.widget_cal_mday)
                    num.setTextViewText(R.id.mday, d.dayOfMonth.toString())
                    when {
                        d == today -> { num.setTextColor(R.id.mday, c.getColor(R.color.w_accent)) }
                        d.month != ym.month -> num.setTextColor(R.id.mday, c.getColor(R.color.w_mute))
                    }
                    row.addView(cid, num)
                    val pos = index[d.toString()]
                    if (pos != null) {
                        val evs = byDay[pos] ?: emptyList<JSONObject>()
                        val bl = days.getJSONObject(pos).optJSONArray("blocks")
                        val total = evs.size + (bl?.length() ?: 0)
                        val fit = if (total > room) room - 1 else total
                        var shown = 0
                        for (b in evs) {
                            if (shown >= fit) break
                            val chip = RemoteViews(c.packageName, R.layout.widget_cal_mchip)
                            val col = Widgets.color(b.optInt("pr", 4), b.optInt("ec"))
                            chip.setInt(R.id.mchip, "setBackgroundColor", tint(col, if (b.optBoolean("done")) 0x40 else 0xA8))
                            // the name on the first day and on each Monday; a plain band on the other days
                            chip.setTextViewText(R.id.mchip, if (pos == b.optInt("a") || dw == 0) b.optString("t") else "")
                            row.addView(cid, chip); shown++
                        }
                        if (bl != null) for (j in 0 until bl.length()) {
                            if (shown >= fit) break
                            val b = bl.getJSONObject(j)
                            val chip = RemoteViews(c.packageName, R.layout.widget_cal_mchip)
                            val col = Widgets.color(b.optInt("pr", 4), b.optInt("ec"))
                            chip.setInt(R.id.mchip, "setBackgroundColor", tint(col, if (b.optBoolean("done")) 0x30 else 0x70))
                            chip.setTextViewText(R.id.mchip, b.optString("s") + " " + b.optString("t"))
                            row.addView(cid, chip); shown++
                        }
                        if (total > fit) {
                            val more = RemoteViews(c.packageName, R.layout.widget_cal_mchip)
                            more.setTextViewText(R.id.mchip, "+" + (total - fit))
                            more.setTextColor(R.id.mchip, c.getColor(R.color.w_mute))
                            row.addView(cid, more)
                        }
                    }
                    row.setOnClickPendingIntent(cid, open(c, 800000 + id * 100 + cell, "day", d.toString()))
                    cell++
                }
                rv.addView(R.id.month_rows, row)
            }
        }
    }
}
