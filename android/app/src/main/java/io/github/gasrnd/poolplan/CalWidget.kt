package io.github.gasrnd.poolplan

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Home-screen calendar: 1, 3 or 5 days by width; trips and all-day events as bars on top, time blocks below. */
class CalWidget : AppWidgetProvider() {

    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) {
        ids.forEach { update(c, m, it) }
        Refresh.schedule(c)
    }

    override fun onEnabled(c: Context) = Refresh.schedule(c)

    override fun onAppWidgetOptionsChanged(c: Context, m: AppWidgetManager, id: Int, options: Bundle) = update(c, m, id)

    override fun onReceive(c: Context, intent: Intent) {
        super.onReceive(c, intent)
        if (intent.action == ACTION_REFRESH) Refresh.now(c)
    }

    companion object {
        const val ACTION_REFRESH = "io.github.gasrnd.poolplan.CAL_REFRESH"
        private val COLS = intArrayOf(R.id.c0, R.id.c1, R.id.c2, R.id.c3, R.id.c4)
        private val LABELS = intArrayOf(R.id.d0, R.id.d1, R.id.d2, R.id.d3, R.id.d4)
        private val CELLS = intArrayOf(R.id.b0, R.id.b1, R.id.b2, R.id.b3, R.id.b4)

        private fun tint(color: Int, alpha: Int) = Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color))

        fun update(c: Context, m: AppWidgetManager, id: Int) {
            val o = m.getAppWidgetOptions(id)
            val w = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 250)
            val h = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 180)
            val n = when { w < 200 -> 1; w < 330 -> 3; else -> 5 }

            val rv = RemoteViews(c.packageName, R.layout.widget_cal)
            rv.setTextViewText(R.id.cal_updated, Widgets.updatedText(c))
            rv.setOnClickPendingIntent(R.id.cal_refresh, PendingIntent.getBroadcast(c, 300000 + id,
                Intent(c, CalWidget::class.java).setAction(ACTION_REFRESH), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
            rv.removeAllViews(R.id.cal_bars)
            COLS.forEach { rv.removeAllViews(it) }

            val cal: JSONObject? = Store.snapshot(c)?.optJSONObject("cal")
            val keys = cal?.optJSONArray("keys")
            val days = cal?.optJSONArray("days")
            if (cal == null || keys == null || days == null) {
                rv.setTextViewText(R.id.cal_empty, "Open Pool & Plan once to fill this widget.")
                rv.setViewVisibility(R.id.cal_empty, View.VISIBLE)
                for (i in 0 until 5) { rv.setViewVisibility(COLS[i], if (i < n) View.VISIBLE else View.GONE); rv.setViewVisibility(LABELS[i], if (i < n) View.VISIBLE else View.GONE) }
                m.updateAppWidget(id, rv); return
            }
            rv.setViewVisibility(R.id.cal_empty, View.GONE)

            // start at today even if the picture is from an earlier day
            val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
            var off = 0
            for (i in 0 until keys.length()) if (keys.getString(i) == today) { off = i; break }
            val shown = minOf(n, keys.length() - off)

            for (i in 0 until 5) {
                val on = i < shown
                rv.setViewVisibility(COLS[i], if (on) View.VISIBLE else View.GONE)
                rv.setViewVisibility(LABELS[i], if (on) View.VISIBLE else View.GONE)
                if (!on) continue
                val d = days.getJSONObject(off + i)
                rv.setTextViewText(LABELS[i], if (off + i == 0 && d.optString("k") == today) "Today" else d.optString("label"))
                rv.setTextColor(LABELS[i], if (d.optString("k") == today) Color.parseColor("#0B7A85") else c.getColor(R.color.w_mute))
                rv.setOnClickPendingIntent(COLS[i], PendingIntent.getActivity(c, 400000 + id * 10 + i,
                    MainActivity.openIntent(c, "day", d.optString("k")), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
            }

            // bars: up to 3 rows, each event in the first row where it fits
            val bars = cal.optJSONArray("bars")
            val rows = mutableListOf<IntArray>()   // per row: which bar index fills each shown day (-1 = free)
            val barList = mutableListOf<JSONObject>()
            var hiddenBars = 0
            if (bars != null) for (bi in 0 until bars.length()) {
                val b = bars.getJSONObject(bi)
                val a = maxOf(0, b.optInt("a") - off); val e = minOf(shown - 1, b.optInt("b") - off)
                if (e < 0 || a > shown - 1 || a > e) continue
                var row = rows.indexOfFirst { r -> (a..e).all { r[it] == -1 } }
                if (row < 0) { if (rows.size >= 3) { hiddenBars++; continue }; rows.add(IntArray(5) { -1 }); row = rows.size - 1 }
                barList.add(b); val idx = barList.size - 1
                for (k in a..e) rows[row][k] = idx
            }
            rows.forEach { r ->
                val bar = RemoteViews(c.packageName, R.layout.widget_cal_bar)
                for (k in 0 until 5) {
                    if (k >= shown) { bar.setViewVisibility(CELLS[k], View.GONE); continue }
                    val bi = r[k]
                    if (bi < 0) { bar.setTextViewText(CELLS[k], ""); bar.setInt(CELLS[k], "setBackgroundColor", Color.TRANSPARENT); continue }
                    val b = barList[bi]
                    val col = Widgets.color(b.optInt("pr", 4), b.optInt("ec"))
                    val done = b.optBoolean("done")
                    bar.setInt(CELLS[k], "setBackgroundColor", tint(col, if (done) 0x22 else 0x44))
                    val first = k == 0 || r[k - 1] != bi
                    bar.setTextViewText(CELLS[k], if (first) b.optString("t") else "")
                    if (done) bar.setTextColor(CELLS[k], c.getColor(R.color.w_mute))
                    if (first) bar.setOnClickPendingIntent(CELLS[k], PendingIntent.getActivity(c, (500000 + id * 100 + bi * 5 + k),
                        MainActivity.openIntent(c, "task", b.optString("id")), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
                }
                rv.addView(R.id.cal_bars, bar)
            }

            // time blocks: as many as fit the height, then "+n"
            val room = maxOf(2, (h - 70 - rows.size * 22) / 30)
            for (i in 0 until shown) {
                val bl = days.getJSONObject(off + i).optJSONArray("blocks") ?: continue
                val fit = if (bl.length() > room) room - 1 else bl.length()
                for (j in 0 until fit) {
                    val b = bl.getJSONObject(j)
                    val v = RemoteViews(c.packageName, R.layout.widget_cal_block)
                    val col = Widgets.color(b.optInt("pr", 4), b.optInt("ec"))
                    val done = b.optBoolean("done")
                    v.setInt(R.id.blk_bg, "setColorFilter", col)
                    v.setInt(R.id.blk_bg, "setImageAlpha", if (done) 0x22 else 0x48)
                    v.setTextViewText(R.id.blk_text, b.optString("s") + " " + b.optString("t"))
                    if (done) v.setTextColor(R.id.blk_text, c.getColor(R.color.w_mute))
                    v.setOnClickPendingIntent(R.id.blk, PendingIntent.getActivity(c, 600000 + id * 1000 + i * 100 + j,
                        MainActivity.openIntent(c, "task", b.optString("id")), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
                    rv.addView(COLS[i], v)
                }
                if (bl.length() > fit) {
                    val more = RemoteViews(c.packageName, R.layout.widget_cal_more)
                    more.setTextViewText(R.id.more, "+" + (bl.length() - fit))
                    rv.addView(COLS[i], more)
                }
            }
            if (hiddenBars > 0) rv.setTextViewText(R.id.cal_updated, "+$hiddenBars  " + Widgets.updatedText(c))
            m.updateAppWidget(id, rv)
        }
    }
}
