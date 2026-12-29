package io.github.gasrnd.poolplan

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Handler
import android.os.Looper
import android.os.Parcel
import android.view.View
import android.widget.FrameLayout
import android.widget.RemoteViews
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * "Check widgets" in the app menu: builds the calendar widget in every view with the phone's own data and sizes,
 * sends it through a parcel and draws it here, the way the home screen does, and reports what breaks.
 * ("Can't load widget" on the home screen hides the real error.)
 */
object WidgetCheck {
    fun run(c: Context): String {
        val out = StringBuilder()
        val m = AppWidgetManager.getInstance(c)
        val ids = m.getAppWidgetIds(ComponentName(c, CalWidget::class.java)).toList()
        out.append("Android ${android.os.Build.VERSION.RELEASE} (SDK ${android.os.Build.VERSION.SDK_INT}), app ${BuildConfig.VERSION_NAME}\n")
        out.append("Calendar widgets on the home screen: ${ids.size}\n")
        val snap = Store.snapshot(c)
        out.append("Widget data: ${if (snap == null) "none" else "${(snap.toString().length / 1024)} KB"}\n")
        val sizes = ids.map { id ->
            val o = m.getAppWidgetOptions(id)
            Triple(id, o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 250), o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 180))
        }.ifEmpty { listOf(Triple(-1, 250, 180)) }
        for ((id, w, h) in sizes) {
            out.append("\nWidget $id, ${w}x$h dp\n")
            val keepMode = Store.calMode(c, id); val keepMonth = Store.calMonth(c, id)
            for (mode in listOf("1", "3", "5", "w", "m")) {
                Store.setCalMode(c, id, mode); Store.setCalMonth(c, id, null)
                out.append("  $mode: ").append(check(c, id, w, h)).append('\n')
            }
            if (keepMode != null) Store.setCalMode(c, id, keepMode)
            Store.setCalMonth(c, id, keepMonth)
        }
        return out.toString()
    }

    private fun check(c: Context, id: Int, w: Int, h: Int): String {
        val rv = try { CalWidget.build(c, id, w, h) } catch (e: Throwable) { return "BUILD FAILED " + trace(e) }
        val size: Int
        val copy = try {
            val p = Parcel.obtain(); rv.writeToParcel(p, 0); size = p.dataSize(); p.setDataPosition(0)
            val r = RemoteViews.CREATOR.createFromParcel(p); p.recycle(); r
        } catch (e: Throwable) { return "PARCEL FAILED " + trace(e) }
        var result = "?"
        val done = CountDownLatch(1)
        Handler(Looper.getMainLooper()).post {
            result = try {
                val v = copy.apply(c, FrameLayout(c))
                val dp = c.resources.displayMetrics.density
                val pw = (w * dp).toInt().coerceAtLeast(1); val ph = (h * dp).toInt().coerceAtLeast(1)
                v.measure(View.MeasureSpec.makeMeasureSpec(pw, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(ph, View.MeasureSpec.EXACTLY))
                v.layout(0, 0, pw, ph)
                v.draw(Canvas(Bitmap.createBitmap(pw, ph, Bitmap.Config.ARGB_8888)))
                "ok (${size / 1024} KB)"
            } catch (e: Throwable) { "APPLY FAILED (${size / 1024} KB) " + trace(e) }
            done.countDown()
        }
        done.await(20, TimeUnit.SECONDS)
        return result
    }

    private fun trace(e: Throwable): String {
        val sb = StringBuilder(e.toString())
        var x = e.cause
        while (x != null) { sb.append(" / caused by ").append(x.toString()); x = x.cause }
        e.stackTrace.take(4).forEach { sb.append("\n      at ").append(it.toString()) }
        return sb.toString()
    }
}
