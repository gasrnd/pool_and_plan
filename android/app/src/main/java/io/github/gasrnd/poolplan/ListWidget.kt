package io.github.gasrnd.poolplan

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.RemoteViews

/** Home-screen widget with one of Pool & Plan's lists (Today, Upcoming or a board), chosen when it is added. */
class ListWidget : AppWidgetProvider() {

    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) {
        ids.forEach { update(c, m, it) }
        @Suppress("DEPRECATION")
        m.notifyAppWidgetViewDataChanged(ids, R.id.w_list)
        Refresh.schedule(c)
    }

    override fun onEnabled(c: Context) = Refresh.schedule(c)

    override fun onDeleted(c: Context, ids: IntArray) = ids.forEach { Store.forget(c, it) }

    override fun onReceive(c: Context, intent: Intent) {
        super.onReceive(c, intent)
        if (intent.action == ACTION_REFRESH) Refresh.now(c)
    }

    companion object {
        const val ACTION_REFRESH = "io.github.gasrnd.poolplan.REFRESH"

        fun update(c: Context, m: AppWidgetManager, id: Int) {
            val key = Store.listFor(c, id)
            val list = Store.list(c, key)
            val rv = RemoteViews(c.packageName, R.layout.widget_list)
            rv.setTextViewText(R.id.w_title, list?.optString("name") ?: if (key == "@days") "Upcoming" else "Today")
            rv.setTextViewText(R.id.w_count, list?.optInt("count")?.toString() ?: "")
            rv.setTextViewText(R.id.w_updated, Widgets.updatedText(c))

            val svc = Intent(c, ListWidgetService::class.java).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
            svc.data = Uri.parse(svc.toUri(Intent.URI_INTENT_SCHEME))
            @Suppress("DEPRECATION")
            rv.setRemoteAdapter(R.id.w_list, svc)
            rv.setEmptyView(R.id.w_list, R.id.w_empty)
            rv.setTextViewText(R.id.w_empty, if (Store.snapshot(c) == null) "Open Pool & Plan once to fill this widget." else "Nothing here.")

            // a tapped row opens its task, a tapped ring completes it (the row adds which one; WidgetAction sorts them out)
            val rowTap = Intent(c, WidgetAction::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
                .putExtra("from", "list").putExtra("list", key)
            rv.setPendingIntentTemplate(R.id.w_list,
                PendingIntent.getActivity(c, id, rowTap, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE))
            // the title opens the whole list (opening the app also refreshes the widget)
            rv.setOnClickPendingIntent(R.id.w_head,
                PendingIntent.getActivity(c, 100000 + id, MainActivity.openIntent(c, "list", key, "list", key), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
            // + opens the app on a new task for this list (dated today for Today and Upcoming, in the board for a board)
            rv.setOnClickPendingIntent(R.id.w_add,
                PendingIntent.getActivity(c, 300000 + id, MainActivity.openIntent(c, "new", key, "list", key), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
            // the mic: straight to a new chat in Claude, where the task is dictated
            rv.setOnClickPendingIntent(R.id.w_mic,
                PendingIntent.getActivity(c, 350000 + id, MainActivity.claudeIntent(c) ?: MainActivity.openIntent(c, "dictate", key, "list", key), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
            m.updateAppWidget(id, rv)
        }
    }
}
