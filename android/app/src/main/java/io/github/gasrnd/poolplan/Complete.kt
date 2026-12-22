package io.github.gasrnd.poolplan

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.webkit.WebView
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** Ticking a task in the list widget: it leaves the widget at once, and Pool & Plan completes it in Todoist in the background. */
object Complete {
    private val online = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

    fun task(c: Context, id: String) {
        Store.dropTask(c, id)
        Widgets.refreshAll(c)
        // one after another, so two quick ticks don't open two hidden pages at once
        WorkManager.getInstance(c).enqueueUniqueWork("pp-complete", ExistingWorkPolicy.APPEND_OR_REPLACE,
            OneTimeWorkRequestBuilder<CompleteWorker>().setConstraints(online).setInputData(workDataOf("id" to id)).build())
    }
}

/** Opens Pool & Plan invisibly (?snapshot=1&complete=ID) with the app's own saved accounts: it completes the task the way
 *  the app does (repeating and persistent tasks included), waits until Todoist has it, then hands the widgets a new picture. */
class CompleteWorker(c: Context, p: WorkerParameters) : Worker(c, p) {
    override fun doWork(): Result {
        val id = inputData.getString("id") ?: return Result.success()
        val done = CountDownLatch(1)
        val main = Handler(Looper.getMainLooper())
        var web: WebView? = null
        main.post {
            try {
                val w = WebView(applicationContext)
                web = w
                w.settings.javaScriptEnabled = true
                w.settings.domStorageEnabled = true
                w.settings.userAgentString = w.settings.userAgentString + " PoolPlanAndroid/" + BuildConfig.VERSION_NAME
                w.addJavascriptInterface(PPBridge(applicationContext) { done.countDown() }, "PPAndroid")
                w.loadUrl(MainActivity.SNAPSHOT + "&complete=" + android.net.Uri.encode(id))
            } catch (_: Exception) {
                done.countDown()
            }
        }
        done.await(90, TimeUnit.SECONDS)
        main.post { web?.destroy() }
        Widgets.refreshAll(applicationContext)
        return Result.success()
    }
}
