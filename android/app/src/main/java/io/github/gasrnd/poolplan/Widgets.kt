package io.github.gasrnd.poolplan

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.graphics.Color
import java.text.DateFormat
import java.util.Date

object Widgets {
    /** Redraw every widget from the latest picture. */
    fun refreshAll(c: Context) {
        val m = AppWidgetManager.getInstance(c)
        val ids = m.getAppWidgetIds(ComponentName(c, ListWidget::class.java))
        ids.forEach { ListWidget.update(c, m, it) }
        if (ids.isNotEmpty()) {
            @Suppress("DEPRECATION")
            m.notifyAppWidgetViewDataChanged(ids, R.id.w_list)
        }
        m.getAppWidgetIds(ComponentName(c, CalWidget::class.java)).forEach { CalWidget.update(c, m, it) }
    }

    /** The same colours as the page: P1 first, then the event type (events keep it for P2–P4), then P2/P3, else grey. */
    fun color(pr: Int, ev: Int): Int = when {
        pr == 1 -> Color.parseColor("#D1453B")
        ev == 1 -> Color.parseColor("#8A4FD3")
        ev == 2 -> Color.parseColor("#A08A2E")
        ev == 3 -> Color.parseColor("#D1453B")
        ev == 4 -> Color.parseColor("#8A5A33")
        pr == 2 -> Color.parseColor("#EB8909")
        pr == 3 -> Color.parseColor("#246FE0")
        else -> Color.parseColor("#8D97A3")
    }

    /** The completion circle: the row's colour, a little deeper so it shows on its own tinted card. */
    fun ringColor(c: Context, color: Int): Int {
        val night = (c.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
            android.content.res.Configuration.UI_MODE_NIGHT_YES
        val t = if (night) 255 else 0; val k = 0.35f
        fun mix(v: Int) = (v + (t - v) * k).toInt()
        return Color.rgb(mix(Color.red(color)), mix(Color.green(color)), mix(Color.blue(color)))
    }

    fun updatedText(c: Context): String {
        val at = Store.snapAt(c)
        return if (at == 0L) "" else DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(at))
    }
}
