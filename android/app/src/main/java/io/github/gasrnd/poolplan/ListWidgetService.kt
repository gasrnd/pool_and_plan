package io.github.gasrnd.poolplan

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.widget.RemoteViews
import android.widget.RemoteViewsService

/** The rows of a list widget: a heading per group (Overdue, Today, a day, a list) and its tasks. */
class ListWidgetService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory =
        Rows(applicationContext, intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 0))

    private data class Row(val head: Boolean, val text: String, val meta: String = "", val color: Int = 0,
                           val id: String = "", val late: Boolean = false, val ev: Boolean = false)

    private class Rows(private val c: Context, private val widgetId: Int) : RemoteViewsFactory {
        private var rows: List<Row> = emptyList()

        override fun onCreate() {}
        override fun onDestroy() {}
        override fun onDataSetChanged() {
            val list = Store.list(c, Store.listFor(c, widgetId)) ?: run { rows = emptyList(); return }
            val out = mutableListOf<Row>()
            val groups = list.optJSONArray("groups") ?: return
            val many = groups.length() > 1
            for (g in 0 until groups.length()) {
                val grp = groups.getJSONObject(g)
                val its = grp.optJSONArray("items") ?: continue
                if (many) out.add(Row(true, grp.optString("name") + "  " + its.length(), late = grp.optBoolean("late")))
                for (i in 0 until its.length()) {
                    val it = its.getJSONObject(i)
                    val ev = it.optInt("ec")
                    out.add(Row(false, it.optString("t"), it.optString("m"), Widgets.color(it.optInt("pr", 4), ev), it.optString("id"),
                        late = grp.optBoolean("late"), ev = ev > 0))
                }
            }
            rows = out
        }

        override fun getCount() = rows.size
        override fun getViewTypeCount() = 2
        override fun getItemId(position: Int) = position.toLong()
        override fun hasStableIds() = false
        override fun getLoadingView(): RemoteViews? = null

        override fun getViewAt(position: Int): RemoteViews {
            val r = rows.getOrNull(position) ?: return RemoteViews(c.packageName, R.layout.widget_list_head)
            if (r.head) {
                val v = RemoteViews(c.packageName, R.layout.widget_list_head)
                v.setTextViewText(R.id.w_head_text, r.text)
                if (r.late) v.setTextColor(R.id.w_head_text, Color.parseColor("#D1453B"))
                return v
            }
            val v = RemoteViews(c.packageName, R.layout.widget_list_row)
            v.setTextViewText(R.id.w_row_title, r.text)
            v.setTextViewText(R.id.w_row_meta, r.meta)
            v.setViewVisibility(R.id.w_row_meta, if (r.meta.isEmpty()) android.view.View.GONE else android.view.View.VISIBLE)
            if (r.late) v.setTextColor(R.id.w_row_meta, Color.parseColor("#B3261E"))
            // the same look as a block in the calendar widget: tinted card, solid strip on the left
            v.setInt(R.id.w_row_bg, "setColorFilter", r.color)
            v.setInt(R.id.w_row_bg, "setImageAlpha", 0xA8)
            v.setInt(R.id.w_row_strip, "setColorFilter", r.color)
            v.setInt(R.id.w_row_dot, "setColorFilter", Widgets.ringColor(c, r.color))
            v.setOnClickFillInIntent(R.id.w_row, Intent().putExtra("open", "task").putExtra("id", r.id))
            v.setOnClickFillInIntent(R.id.w_row_tick, Intent().putExtra("open", "complete").putExtra("id", r.id))
            return v
        }
    }
}
