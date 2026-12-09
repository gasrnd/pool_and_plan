package io.github.gasrnd.poolplan

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.webkit.WebView
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** Keeps the widgets fresh while the app is closed: every ~30 minutes (Android may delay it to save battery). */
object Refresh {
    private val online = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

    fun schedule(c: Context) {
        WorkManager.getInstance(c).enqueueUniquePeriodicWork("pp-refresh", ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<RefreshWorker>(30, TimeUnit.MINUTES).setConstraints(online).build())
    }

    fun now(c: Context) {
        WorkManager.getInstance(c).enqueueUniqueWork("pp-refresh-now", ExistingWorkPolicy.REPLACE,
            OneTimeWorkRequestBuilder<RefreshWorker>().setConstraints(online).build())
    }
}

/**
 * Opens Pool & Plan invisibly (?snapshot=1) with the app's own saved accounts: it syncs with Todoist, hands the widgets a new
 * picture through the bridge and says when it is done. Skipped while the app is on screen, which keeps the picture fresh itself.
 */
class RefreshWorker(c: Context, p: WorkerParameters) : Worker(c, p) {
    override fun doWork(): Result {
        if (MainActivity.onScreen) return Result.success()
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
                w.loadUrl(MainActivity.SNAPSHOT)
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
