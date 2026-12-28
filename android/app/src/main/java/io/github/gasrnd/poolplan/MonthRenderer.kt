package io.github.gasrnd.poolplan

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import android.util.TypedValue
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.YearMonth

/**
 * Draws the calendar widget's month as one picture, like the day views: a grid of weeks, each day with its number,
 * its events (trips as bands across days) and then its time blocks; "+n" when a day has more than fits.
 * (Built from many small views instead, the month made some home screens show "can't load widget".)
 */
object MonthRenderer {
    private fun a(color: Int, alpha: Int) = Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color))

    fun draw(c: Context, widthDp: Int, heightDp: Int, ym: YearMonth, start: LocalDate, weeks: Int,
             cal: JSONObject, days: JSONArray, index: Map<String, Int>): Bitmap {
        val dm = c.resources.displayMetrics
        val dp = dm.density
        fun sp(v: Float) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, v, dm)
        val w = maxOf(60, (widthDp * dp).toInt())
        val h = maxOf(60, (heightDp * dp).toInt())
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val cv = Canvas(bmp)
        val textCol = c.getColor(R.color.w_text)
        val mute = c.getColor(R.color.w_mute)
        val line = c.getColor(R.color.w_line)
        val accent = c.getColor(R.color.w_accent)
        val today = LocalDate.now()

        // which events cover each day (by position in the picture)
        val bars = cal.optJSONArray("bars")
        val byDay = HashMap<Int, MutableList<JSONObject>>()
        if (bars != null) for (bi in 0 until bars.length()) {
            val b = bars.getJSONObject(bi)
            for (k in b.optInt("a")..b.optInt("b")) byDay.getOrPut(k) { mutableListOf() }.add(b)
        }

        val colW = w / 7f
        val rowH = h / weeks.toFloat()
        val numH = sp(11f) + 4 * dp
        val chipH = sp(10f) + 5 * dp
        val gap = 1 * dp
        val room = maxOf(1, ((rowH - numH - 2 * dp) / (chipH + gap)).toInt())

        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG)

        // lines between weeks and days
        p.strokeWidth = maxOf(1f, dp * 0.6f); p.color = a(line, 0x90)
        for (r in 1 until weeks) cv.drawLine(0f, r * rowH, w.toFloat(), r * rowH, p)
        p.color = a(line, 0x50)
        for (k in 1 until 7) cv.drawLine(k * colW, 0f, k * colW, h.toFloat(), p)

        for (wk in 0 until weeks) for (dw in 0 until 7) {
            val d = start.plusDays((wk * 7 + dw).toLong())
            val x0 = dw * colW; val y0 = wk * rowH
            if (d == today) { p.color = a(accent, 0x18); cv.drawRect(x0, y0, x0 + colW, y0 + rowH, p) }

            tp.typeface = Typeface.DEFAULT_BOLD; tp.textSize = sp(11f)
            tp.color = when { d == today -> accent; d.month != ym.month -> a(mute, 0x99); else -> textCol }
            cv.drawText(d.dayOfMonth.toString(), x0 + 3 * dp, y0 + sp(11f) + 1 * dp, tp)

            val pos = index[d.toString()] ?: continue
            val evs = byDay[pos] ?: emptyList<JSONObject>()
            val bl = days.optJSONObject(pos)?.optJSONArray("blocks")
            val total = evs.size + (bl?.length() ?: 0)
            val fit = if (total > room) room - 1 else total
            var shown = 0
            fun chip(text: String, color: Int, bgAlpha: Int, done: Boolean) {
                val top = y0 + numH + shown * (chipH + gap)
                val r = RectF(x0 + 1 * dp, top, x0 + colW - 1 * dp, top + chipH)
                p.color = a(color, bgAlpha); cv.drawRoundRect(r, 2 * dp, 2 * dp, p)
                if (text.isNotEmpty()) {
                    tp.typeface = Typeface.DEFAULT; tp.textSize = sp(10f); tp.color = if (done) mute else textCol
                    val t = TextUtils.ellipsize(text, tp, r.width() - 3 * dp, TextUtils.TruncateAt.END).toString()
                    cv.drawText(t, r.left + 2 * dp, r.top + chipH / 2 + tp.textSize * 0.36f, tp)
                }
                shown++
            }
            for (b in evs) {
                if (shown >= fit) break
                // the name on the first day and on each Monday; a plain band on the other days
                chip(if (pos == b.optInt("a") || dw == 0) b.optString("t") else "", Widgets.color(b.optInt("pr", 4), b.optInt("ec")),
                    if (b.optBoolean("done")) 0x40 else 0xA8, b.optBoolean("done"))
            }
            if (bl != null) for (j in 0 until bl.length()) {
                if (shown >= fit) break
                val b = bl.getJSONObject(j)
                chip(b.optString("s") + " " + b.optString("t"), Widgets.color(b.optInt("pr", 4), b.optInt("ec")),
                    if (b.optBoolean("done")) 0x30 else 0x70, b.optBoolean("done"))
            }
            if (total > fit) {
                tp.typeface = Typeface.DEFAULT_BOLD; tp.textSize = sp(10f); tp.color = mute
                cv.drawText("+" + (total - fit), x0 + 3 * dp, y0 + numH + shown * (chipH + gap) + chipH / 2 + tp.textSize * 0.36f, tp)
            }
        }
        return bmp
    }
}
