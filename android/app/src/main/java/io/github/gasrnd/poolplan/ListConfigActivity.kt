package io.github.gasrnd.poolplan

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.ListView
import android.widget.TextView

/** Shown when a list widget is added (or reconfigured): which list should it show? */
class ListConfigActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val id = intent?.extras?.getInt(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            ?: AppWidgetManager.INVALID_APPWIDGET_ID
        setResult(RESULT_CANCELED, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id))
        if (id == AppWidgetManager.INVALID_APPWIDGET_ID) { finish(); return }

        title = "Show in this widget"
        val lists = Store.lists(this)
        val view = ListView(this)
        val pad = (16 * resources.displayMetrics.density).toInt()
        val head = TextView(this).apply {
            text = if (Store.snapshot(this@ListConfigActivity) == null)
                "Your boards appear here once Pool & Plan has been opened. You can change it later."
            else "Pick the list for this widget. You can change it later by holding the widget."
            setPadding(pad, pad, pad, pad / 2)
        }
        view.addHeaderView(head, null, false)
        view.adapter = ArrayAdapter(this, android.R.layout.simple_list_item_1, lists.map { it.second })
        view.setOnItemClickListener { _, _, pos, _ ->
            val key = lists[pos - 1].first
            Store.setListFor(this, id, key)
            val m = AppWidgetManager.getInstance(this)
            ListWidget.update(this, m, id)
            @Suppress("DEPRECATION")
            m.notifyAppWidgetViewDataChanged(intArrayOf(id), R.id.w_list)
            setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id))
            finish()
        }
        setContentView(view)
    }
}
