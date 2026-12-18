package io.github.gasrnd.poolplan

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.os.Message
import android.speech.RecognizerIntent
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import org.json.JSONObject

/**
 * Pool & Plan for Android: a window onto the live website, so every update to the site reaches the app
 * without reinstalling. The site keeps its data (Todoist accounts, settings) in this app's own storage,
 * which Android doesn't clear the way a browser can.
 */
class MainActivity : Activity() {

    companion object {
        const val HOST = "gasrnd.github.io"
        const val BASE = "/pool_and_plan"
        const val START = "https://$HOST$BASE/?app=1"
        const val SNAPSHOT = "https://$HOST$BASE/?snapshot=1"
        private const val PICK_FILES = 7
        private const val DICTATE = 8

        /** True while the app is on screen: it keeps the widgets' picture fresh itself. */
        @Volatile var onScreen = false

        /** Opens the app on a task, a list or a day (used by the widgets). */
        /** from: which widget asked ("list" opens the app in Board on that list, "cal" in Plan with the calendar). */
        fun openIntent(c: Context, kind: String, id: String, from: String = "", list: String = ""): Intent =
            Intent(c, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .putExtra("open", kind).putExtra("id", id).putExtra("from", from).putExtra("list", list)
    }

    private var pageReady = false
    private var pendingJs: String? = null

    /** A widget tap asks for a task, a list or a day: hand it to the page (now, or once it has loaded). */
    private fun handle(i: Intent?) {
        val kind = i?.getStringExtra("open") ?: return
        val id = i.getStringExtra("id") ?: return
        val from = i.getStringExtra("from") ?: ""
        val list = i.getStringExtra("list") ?: ""
        i.removeExtra("open")
        if (kind == "dictate") {
            if (from.isNotEmpty()) runJs("window.ppView&&ppView(" + JSONObject.quote(from) + "," + JSONObject.quote(list) + ")")
            startDictation(id); return
        }
        runJs("window.ppOpen&&ppOpen(" + JSONObject.quote(kind) + "," + JSONObject.quote(id) + "," + JSONObject.quote(from) + "," + JSONObject.quote(list) + ")")
    }

    private fun runJs(js: String) { if (pageReady) web.evaluateJavascript(js, null) else pendingJs = js }

    /** Dictation: the phone's own speech recognizer; what it heard goes to the page to check and save. */
    private var dictateKey = ""
    private fun startDictation(key: String) {
        dictateKey = key
        try {
            val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_PROMPT, "Say the task")
            @Suppress("DEPRECATION")
            startActivityForResult(i, DICTATE)
        } catch (_: Exception) {
            runJs("window.toast&&toast('This phone has no speech recognition installed.')")
        }
    }

    private lateinit var web: WebView
    private var fileCallback: ValueCallback<Array<Uri>>? = null

    /** Pages of Pool & Plan itself stay in the app; everything else opens outside it. */
    private fun isOwn(u: Uri?): Boolean =
        u != null && u.scheme == "https" && u.host == HOST && (u.path ?: "").startsWith(BASE)

    private fun openOutside(u: Uri?) {
        if (u == null) return
        try {
            startActivity(Intent(Intent.ACTION_VIEW, u).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Exception) {
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        web = WebView(this)
        setContentView(web)

        web.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            @Suppress("DEPRECATION")
            databaseEnabled = true
            setSupportMultipleWindows(true)
            javaScriptCanOpenWindowsAutomatically = true
            // lets the site know it runs inside the app (for the widgets later)
            userAgentString = "$userAgentString PoolPlanAndroid/${BuildConfig.VERSION_NAME}"
        }
        web.addJavascriptInterface(PPBridge(applicationContext, null) { key -> runOnUiThread { startDictation(key) } }, "PPAndroid")

        web.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                if (isOwn(request.url)) return false
                openOutside(request.url)
                return true
            }
            override fun onPageFinished(view: WebView, url: String?) {
                pageReady = true
                pendingJs?.let { view.evaluateJavascript(it, null); pendingJs = null }
            }
        }

        web.webChromeClient = object : WebChromeClient() {
            // Links with target="_blank" and window.open(): open them in the browser or the right app.
            override fun onCreateWindow(view: WebView, isDialog: Boolean, isUserGesture: Boolean, resultMsg: Message): Boolean {
                val probe = WebView(this@MainActivity)
                probe.webViewClient = object : WebViewClient() {
                    private var done = false
                    private fun go(u: Uri?) {
                        if (done || u == null) return
                        done = true
                        if (isOwn(u)) web.loadUrl(u.toString()) else openOutside(u)
                        probe.post { probe.destroy() }
                    }
                    override fun shouldOverrideUrlLoading(v: WebView, r: WebResourceRequest): Boolean { go(r.url); return true }
                    override fun onPageStarted(v: WebView, url: String?, favicon: Bitmap?) { go(url?.let { Uri.parse(it) }) }
                }
                (resultMsg.obj as WebView.WebViewTransport).webView = probe
                resultMsg.sendToTarget()
                return true
            }

            // Attachments: let the site pick files from the phone.
            override fun onShowFileChooser(view: WebView, callback: ValueCallback<Array<Uri>>, params: FileChooserParams): Boolean {
                fileCallback?.onReceiveValue(null)
                fileCallback = callback
                return try {
                    @Suppress("DEPRECATION")
                    startActivityForResult(params.createIntent(), PICK_FILES)
                    true
                } catch (_: Exception) {
                    fileCallback = null
                    false
                }
            }
        }

        if (savedInstanceState != null) web.restoreState(savedInstanceState) else web.loadUrl(START)
        handle(intent)
        Refresh.schedule(this)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handle(intent)
    }

    override fun onResume() { super.onResume(); onScreen = true }

    override fun onPause() {
        onScreen = false
        Widgets.refreshAll(applicationContext)
        super.onPause()
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (requestCode == DICTATE) {
            val heard = if (resultCode == RESULT_OK) data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull() else null
            if (!heard.isNullOrBlank()) runJs("window.ppDictated&&ppDictated(" + JSONObject.quote(heard) + "," + JSONObject.quote(dictateKey) + ")")
            return
        }
        if (requestCode == PICK_FILES) {
            fileCallback?.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(resultCode, data))
            fileCallback = null
            return
        }
        @Suppress("DEPRECATION")
        super.onActivityResult(requestCode, resultCode, data)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        web.saveState(outState)
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (web.canGoBack()) web.goBack() else {
            @Suppress("DEPRECATION")
            super.onBackPressed()
        }
    }
}
