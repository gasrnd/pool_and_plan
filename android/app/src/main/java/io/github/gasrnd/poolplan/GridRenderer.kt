package io.github.gasrnd.poolplan

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import android.util.TypedValue
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalTime

/**
 * Draws the day columns of the calendar widget as one picture (a widget can't place things by the minute):
 * small hours on the left, Routine zones as soft bands, time blocks at their time and length, and a "now" line today.
 */
object GridRenderer {
    const val GUTTER_DP = 24f

    // the page's zone colours (light / dark)
    private val ZL = arrayOf("#5C6978", "#2E8B57", "#12827F", "#7A4FC4", "#B23D8E", "#8B5E34", "#6E7F1F", "#5F6B7A", "#4E9A2E", "#8A7563", "#B8678A", "#2F9E8C", "#9A6FB0")
    private val ZD = arrayOf("#93A0AE", "#5FCB8E", "#4FC9C4", "#B194F0", "#E58BC8", "#CFA073", "#B4C85A", "#A3AFBD", "#8FD06A", "#C2AE9C", "#EDA0C0", "#6FD8C4", "#CDA8E3")

    private fun mins(s: String): Int { val p = s.split(":"); return (p.getOrNull(0)?.toIntOrNull() ?: 0) * 60 + (p.getOrNull(1)?.toIntOrNull() ?: 0) }
    /** A zone's name: its colour pushed a little towards black (light mode) or white (dark mode), for contrast. */
    private fun deepen(color: Int, night: Boolean): Int {
        val t = if (night) 255 else 0; val k = 0.38f
        fun mix(v: Int) = (v + (t - v) * k).toInt()
        return Color.rgb(mix(Color.red(color)), mix(Color.green(color)), mix(Color.blue(color)))
    }
    private fun a(color: Int, alpha: Int) = Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color))

    private class Blk(val s: Int, val e: Int, val title: String, val time: String, val color: Int, val done: Boolean) { var lane = 0; var lanes = 1 }

    fun draw(c: Context, widthDp: Int, heightDp: Int, days: List<JSONObject?>, dates: List<LocalDate>, s0: Int, e0: Int): Bitmap {
        val dm = c.resources.displayMetrics
        val dp = dm.density
        fun sp(v: Float) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, v, dm)
        val w = maxOf(60, (widthDp * dp).toInt())
        val h = maxOf(60, (heightDp * dp).toInt())
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val cv = Canvas(bmp)
        val night = (c.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        val textCol = c.getColor(R.color.w_text)
        val mute = c.getColor(R.color.w_mute)
        val line = c.getColor(R.color.w_line)
        val accent = c.getColor(R.color.w_accent)
        val halo = c.getColor(R.color.w_shadow)
        val n = dates.size
        val narrow = n >= 7

        // hours shown: the page's day (6:00–23:00), trimmed to 8:00–20:00 unless something is earlier or later
        var lo = 8 * 60; var hi = 20 * 60
        days.forEach { d ->
            d?.optJSONArray("blocks")?.let { bl -> for (i in 0 until bl.length()) { val b = bl.getJSONObject(i); lo = minOf(lo, mins(b.optString("s"))); hi = maxOf(hi, mins(b.optString("e"))) } }
            d?.optJSONArray("zones")?.let { z -> for (i in 0 until z.length()) { val o = z.getJSONObject(i); lo = minOf(lo, o.optInt("s")); hi = maxOf(hi, o.optInt("e")) } }
        }
        lo = maxOf(s0, lo / 60 * 60); hi = minOf(maxOf(e0, hi), 24 * 60).let { minOf(it, (hi + 59) / 60 * 60) }
        if (hi - lo < 120) hi = minOf(24 * 60, lo + 120)

        val gut = GUTTER_DP * dp
        val top = 4 * dp
        val colW = (w - gut) / n
        val ppm = (h - top - 2 * dp) / (hi - lo).toFloat()
        fun y(m: Int) = top + (m - lo) * ppm

        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG)

        // today's column, softly
        val today = LocalDate.now()
        dates.forEachIndexed { i, d -> if (d == today && n > 1) { p.color = a(accent, 0x10); cv.drawRect(gut + i * colW, 0f, gut + (i + 1) * colW, h.toFloat(), p) } }

        // hour lines and labels
        val step = if (60 * ppm < 13 * dp) 120 else 60
        tp.textSize = sp(9.5f); tp.color = mute
        p.strokeWidth = maxOf(1f, dp * 0.6f)
        var m = (lo + 59) / 60 * 60
        while (m <= hi) {
            val yy = y(m)
            p.color = a(line, 0x90); cv.drawLine(gut, yy, w.toFloat(), yy, p)
            if ((m - lo) % step == 0 || step == 60) {
                val label = (m / 60).toString()
                if (m < hi) cv.drawText(label, gut - 4 * dp - tp.measureText(label), minOf(h.toFloat() - 2 * dp, yy + tp.textSize * 0.95f), tp)
            }
            m += step
        }
        p.color = a(line, 0x50)
        for (i in 1 until n) cv.drawLine(gut + i * colW, 0f, gut + i * colW, h.toFloat(), p)

        dates.forEachIndexed { i, _ ->
            val d = days[i] ?: return@forEachIndexed
            val x0 = gut + i * colW + 1.5f * dp
            val x1 = gut + (i + 1) * colW - 1.5f * dp

            // Routine zones
            d.optJSONArray("zones")?.let { z ->
                for (k in 0 until z.length()) {
                    val o = z.getJSONObject(k)
                    val zc = Color.parseColor((if (night) ZD else ZL).getOrElse(o.optInt("c")) { ZL[0] })
                    val r = RectF(gut + i * colW, y(maxOf(lo, o.optInt("s"))), gut + (i + 1) * colW, y(minOf(hi, o.optInt("e"))))
                    if (r.height() <= 0) continue
                    p.color = a(zc, if (night) 0x2A else 0x22); cv.drawRect(r, p)
                    if (r.height() > 11 * dp && !narrow) {
                        tp.textSize = sp(9f); tp.color = deepen(zc, night)
                        val t = TextUtils.ellipsize(o.optString("n"), tp, r.width() - 4 * dp, TextUtils.TruncateAt.END).toString()
                        cv.drawText(t, r.left + 3 * dp, r.top + tp.textSize + 1 * dp, tp)
                    }
                }
            }

            // time blocks, side by side where they overlap
            val bl = d.optJSONArray("blocks") ?: return@forEachIndexed
            val list = (0 until bl.length()).map { bl.getJSONObject(it) }.map {
                val s = mins(it.optString("s")); val e = maxOf(s + 15, mins(it.optString("e")))
                Blk(s, e, it.optString("t"), it.optString("s"), Widgets.color(it.optInt("pr", 4), it.optInt("ec")), it.optBoolean("done"))
            }.sortedBy { it.s }
            var cluster = mutableListOf<Blk>(); var clusterEnd = -1
            val laneEnds = mutableListOf<Int>()
            fun close() { val k = laneEnds.size.coerceAtLeast(1); cluster.forEach { it.lanes = k }; cluster = mutableListOf(); laneEnds.clear() }
            for (b in list) {
                if (b.s >= clusterEnd && cluster.isNotEmpty()) close()
                var lane = laneEnds.indexOfFirst { it <= b.s }
                if (lane < 0) { laneEnds.add(b.e); lane = laneEnds.size - 1 } else laneEnds[lane] = b.e
                b.lane = lane; cluster.add(b); clusterEnd = maxOf(clusterEnd, b.e)
            }
            close()

            for (b in list) {
                if (b.e <= lo || b.s >= hi) continue
                val lw = (x1 - x0) / b.lanes
                val r = RectF(x0 + b.lane * lw, y(maxOf(lo, b.s)) + 0.5f * dp, x0 + (b.lane + 1) * lw - 1 * dp, y(minOf(hi, b.e)) - 0.5f * dp)
                tp.clearShadowLayer()
                p.color = a(b.color, if (b.done) 0x3A else 0xA8)
                cv.drawRoundRect(r, 4 * dp, 4 * dp, p)
                p.color = a(b.color, if (b.done) 0x60 else 0xFF)
                cv.drawRect(r.left, r.top + 1 * dp, r.left + 3 * dp, r.bottom - 1 * dp, p)
                tp.textSize = sp(if (narrow) 9.5f else 11.5f)
                tp.typeface = Typeface.DEFAULT_BOLD
                tp.color = if (b.done) mute else textCol
                tp.isStrikeThruText = b.done
                val room = r.width() - 5 * dp
                if (room > 6 * dp && r.height() > tp.textSize * 0.9f) {
                    val ring = !narrow && room > 40 * dp
                    val tx = r.left + if (ring) 5 * dp + tp.textSize + 3 * dp else 5 * dp
                    val t = TextUtils.ellipsize(b.title, tp, r.right - tx - 2 * dp, TextUtils.TruncateAt.END).toString()
                    cv.save(); cv.clipRect(r)
                    if (ring) {
                        val rr = tp.textSize * 0.40f
                        val ring2 = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.4f * dp; color = Widgets.ringColor(c, b.color) }
                        cv.drawCircle(r.left + 5 * dp + rr, r.top + 0.5f * dp + tp.textSize * 0.62f, rr, ring2)
                    }
                    cv.drawText(t, tx, r.top + tp.textSize + 0.5f * dp, tp)
                    if (!narrow && r.height() > tp.textSize * 2.3f) {
                        tp.textSize = sp(9.5f); tp.color = textCol; tp.typeface = Typeface.DEFAULT; tp.isStrikeThruText = false
                        cv.drawText(b.time, tx, r.top + sp(11.5f) + tp.textSize + 2 * dp, tp)
                    }
                    cv.restore()
                }
                tp.isStrikeThruText = false; tp.typeface = Typeface.DEFAULT
            }
        }

        // now
        val nowM = LocalTime.now().let { it.hour * 60 + it.minute }
        val ti = dates.indexOf(today)
        if (ti >= 0 && nowM in lo..hi) {
            p.color = accent; p.strokeWidth = 2f * dp
            val yy = y(nowM)
            cv.drawLine(gut + ti * colW, yy, gut + (ti + 1) * colW, yy, p)
            cv.drawCircle(gut + ti * colW + 2 * dp, yy, 3 * dp, p)
        }
        return bmp
    }
}
