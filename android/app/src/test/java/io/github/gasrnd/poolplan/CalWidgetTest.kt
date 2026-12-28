package io.github.gasrnd.poolplan

import android.content.Context
import android.os.Parcel
import android.widget.RemoteViews
import android.widget.FrameLayout
import androidx.test.core.app.ApplicationProvider
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Test
import org.robolectric.shadows.ShadowLooper
import java.util.concurrent.Executor
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.YearMonth

/** Builds the calendar widget in every view and applies it like a home screen would: an error here is "can't load widget". */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CalWidgetTest {
    private val c: Context = ApplicationProvider.getApplicationContext()

    private fun picture() {
        val now = LocalDate.now()
        val first = YearMonth.now().minusMonths(1).atDay(1).let { it.minusDays((it.dayOfWeek.value - 1).toLong()) }
        val keys = JSONArray(); val days = JSONArray()
        for (i in 0 until 260) {
            val d = first.plusDays(i.toLong()); keys.put(d.toString())
            val bl = JSONArray()
            if (i % 3 == 0) for (j in 0 until 4) bl.put(JSONObject().put("id", "T$i$j").put("t", "Block $j with a long name").put("s", "0${8 + j}:00").put("e", "0${9 + j}:00").put("pr", 2).put("ec", 0).put("done", false))
            days.put(JSONObject().put("k", d.toString()).put("label", d.toString()).put("blocks", bl).put("zones", JSONArray()))
        }
        val bars = JSONArray()
        for (i in 0 until 30) bars.put(JSONObject().put("id", "E$i").put("t", "Trip $i").put("a", i * 7).put("b", i * 7 + 2).put("cs", false).put("ec", 1).put("pr", 4).put("done", i % 2 == 0))
        val cal = JSONObject().put("keys", keys).put("bars", bars).put("days", days).put("s0", 360).put("e0", 1380)
        Store.saveSnapshot(c, JSONObject().put("v", 1).put("today", now.toString()).put("lists", JSONArray()).put("cal", cal).toString())
    }

    private fun applyAll(label: String) {
        for ((w, h) in listOf(250 to 180, 330 to 300, 400 to 520, 180 to 110)) {
            val built = CalWidget.build(c, 1, w, h)
            // through a parcel, as it travels to the home screen
            val p = Parcel.obtain(); built.writeToParcel(p, 0); val size = p.dataSize(); p.setDataPosition(0)
            val rv = RemoteViews.CREATOR.createFromParcel(p); p.recycle()
            print("size ${size / 1024} KB  ")
            try {
                rv.apply(c, FrameLayout(c))
                println("OK   $label ${w}x$h")
            } catch (e: Throwable) {
                println("FAIL $label ${w}x$h: $e")
                var x: Throwable? = e.cause; while (x != null) { println("     caused by $x"); x = x.cause }
                throw e
            }
        }
    }

    @Test fun dayViews() { picture(); for (m in listOf("1", "3", "5", "w")) { Store.setCalMode(c, 1, m); applyAll("mode $m") } }

    @Test fun monthNow() { picture(); Store.setCalMode(c, 1, "m"); Store.setCalMonth(c, 1, null); applyAll("month now") }

    @Test fun monthOthers() {
        picture(); Store.setCalMode(c, 1, "m")
        for (k in listOf(-1, 1, 2, 6)) { Store.setCalMonth(c, 1, YearMonth.now().plusMonths(k.toLong()).toString()); applyAll("month $k") }
    }

    @Test fun monthEmpty() { Store.saveSnapshot(c, "{}"); Store.setCalMode(c, 1, "m"); applyAll("month without picture") }

    private fun parcelled(rv: RemoteViews): RemoteViews { val p = Parcel.obtain(); rv.writeToParcel(p, 0); p.setDataPosition(0); val r = RemoteViews.CREATOR.createFromParcel(p); p.recycle(); return r }

    /** What a home screen does on later updates: redraws the same view (reapply), and inflates in the background (applyAsync). */
    @Test fun redraws() {
        picture()
        val steps = listOf("m" to null, "m" to YearMonth.now().plusMonths(1).toString(), "m" to null, "3" to null, "m" to null, "w" to null, "m" to YearMonth.now().minusMonths(1).toString())
        val parent = FrameLayout(c)
        var view: android.view.View? = null
        var lastLayout = -1
        for ((m, ym) in steps) {
            Store.setCalMode(c, 1, m); Store.setCalMonth(c, 1, ym)
            val rv = parcelled(CalWidget.build(c, 1, 330, 300))
            try {
                if (view != null && rv.layoutId == lastLayout) { rv.reapply(c, view); println("OK   reapply $m $ym") }
                else { parent.removeAllViews(); view = rv.apply(c, parent); parent.addView(view); println("OK   apply $m $ym") }
                lastLayout = rv.layoutId
            } catch (e: Throwable) { println("FAIL redraw $m $ym: $e"); var x = e.cause; while (x != null) { println("     caused by $x"); x = x.cause }; throw e }
            // and the background way
            var err: Exception? = null; var ok = false
            parcelled(CalWidget.build(c, 1, 330, 300)).applyAsync(c, FrameLayout(c), Executor { it.run() }, object : RemoteViews.OnViewAppliedListener {
                override fun onViewApplied(v: android.view.View) { ok = true }
                override fun onError(e: Exception) { err = e }
            })
            ShadowLooper.idleMainLooper()
            println(if (err != null) "FAIL async $m $ym: $err ${err!!.cause}" else "OK   async $m $ym applied=$ok")
            if (err != null) throw err!!
        }
    }
}
