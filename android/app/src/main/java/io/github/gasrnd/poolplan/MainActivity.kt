package io.github.gasrnd.poolplan

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.os.Message
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.view.inputmethod.InputMethodManager
import android.webkit.PermissionRequest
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
        private const val REQ_MIC = 9

        const val CLAUDE_PKG = "com.anthropic.claude"
        /** What the new chat starts with, so Claude knows it came from Pool & Plan's mic and must create a Todoist task. */
        const val CLAUDE_PROMPT = "Pool & Plan: crea en Todoist (cuenta gas_rnd, Inbox) la tarea que dicto a continuación. Si no digo fecha, para hoy; respeta hora, duración (como ↔ 1h en la descripción) y p1–p4 si los digo. No toques nada más de Todoist. Contesta en una sola línea con la tarea creada. Si este mensaje no trae la tarea, pregunta solo: «¿Qué tarea?». Tarea: "
        val CLAUDE_NEW: String = "https://claude.ai/new?q=" + Uri.encode(CLAUDE_PROMPT)

        /** The mic: a new chat in the Claude app (its link first, then the app itself, then the website). */
        fun claudeIntents(c: Context): List<Intent> = listOfNotNull(
            Intent(Intent.ACTION_VIEW, Uri.parse(CLAUDE_NEW)).setPackage(CLAUDE_PKG),
            c.packageManager.getLaunchIntentForPackage(CLAUDE_PKG),
            Intent(Intent.ACTION_VIEW, Uri.parse(CLAUDE_NEW))
        ).map { it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }

        /** The first of those this phone can open (for the widget's mic). */
        fun claudeIntent(c: Context): Intent? = claudeIntents(c).firstOrNull { it.resolveActivity(c.packageManager) != null }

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
            openClaude(); return
        }
        runJs("window.ppOpen&&ppOpen(" + JSONObject.quote(kind) + "," + JSONObject.quote(id) + "," + JSONObject.quote(from) + "," + JSONObject.quote(list) + ")")
    }

    private fun runJs(js: String) { if (pageReady) web.evaluateJavascript(js, null) else pendingJs = js }

    /** Dictation: the phone's own speech recognizer; what it heard goes to the page to check and save. */
    /** The mic opens Claude in a new chat; the task is dictated and created there. */
    private fun openClaude() {
        for (i in claudeIntents(this)) {
            try { startActivity(i); return } catch (_: Exception) { }
        }
        toastJs("Couldn\u2019t open Claude.")
    }

    private var dictateKey = ""
    private var recognizer: SpeechRecognizer? = null
    private fun toastJs(msg: String) = runJs("window.toast&&toast(" + JSONObject.quote(msg) + ")")
    private fun micState(on: Boolean) = runJs("(function(){var b=document.getElementById('btn-mic');if(b)b.classList.toggle('on'," + on + ")})()")

    /** Asks for the microphone the first time (Android shows its own question), then listens inside the app. */
    private fun startDictation(key: String) {
        dictateKey = key
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), REQ_MIC)
            return
        }
        listen()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode != REQ_MIC) return
        if (grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) listen()
        else {
            toastJs("Pool & Plan has no microphone permission. Using the phone's own voice input instead. To allow it: Settings › Apps › Pool & Plan › Permissions › Microphone.")
            googleDictation()
        }
    }

    /** Listens with the phone's speech service, without leaving the app. */
    private fun listen() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) { googleDictation(); return }
        recognizer?.destroy()
        val r = try { SpeechRecognizer.createSpeechRecognizer(this) } catch (_: Exception) { null }
        if (r == null) { googleDictation(); return }
        recognizer = r
        r.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) { micState(true); toastJs("Listening\u2026 say the task.") }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() { micState(false) }
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
            override fun onResults(results: Bundle?) {
                micState(false)
                val heard = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (!heard.isNullOrBlank()) runJs("window.ppDictated&&ppDictated(" + JSONObject.quote(heard) + "," + JSONObject.quote(dictateKey) + ")")
                else toastJs("Didn\u2019t hear anything.")
                r.destroy(); if (recognizer === r) recognizer = null
            }
            override fun onError(error: Int) {
                micState(false)
                r.destroy(); if (recognizer === r) recognizer = null
                when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> toastJs("Didn\u2019t hear anything.")
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                        toastJs("The phone's speech service has no microphone permission. Trying the phone's own voice input.")
                        googleDictation()
                    }
                    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> toastJs("No connection for voice input.")
                    else -> googleDictation()
                }
            }
        })
        val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, java.util.Locale.getDefault().toLanguageTag())
            .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        try { r.startListening(i) } catch (_: Exception) { r.destroy(); recognizer = null; googleDictation() }
    }

    /** Fallback: the phone's own voice-input window (Google's), which records with its own permission. */
    private fun googleDictation() {
        try {
            val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_PROMPT, "Say the task")
            @Suppress("DEPRECATION")
            startActivityForResult(i, DICTATE)
        } catch (_: Exception) {
            toastJs("No voice-input app on this phone. Install FUTO Voice Input (voiceinput.futo.org) or Marmalade STT (F-Droid), then tap the mic again.")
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
        web.addJavascriptInterface(PPBridge(applicationContext, null, { _ -> runOnUiThread { openClaude() } }) {
            runOnUiThread {
                web.requestFocus()
                web.postDelayed({ (getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager).showSoftInput(web, InputMethodManager.SHOW_IMPLICIT) }, 120)
            }
        }, "PPAndroid")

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

            // The site's own microphone use (only for Pool & Plan's pages, and only once the app has the permission).
            override fun onPermissionRequest(request: PermissionRequest) {
                val own = request.origin?.host == HOST
                val ok = own && request.resources.contains(PermissionRequest.RESOURCE_AUDIO_CAPTURE) &&
                    checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                runOnUiThread { if (ok) request.grant(arrayOf(PermissionRequest.RESOURCE_AUDIO_CAPTURE)) else request.deny() }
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

    override fun onDestroy() { recognizer?.destroy(); recognizer = null; super.onDestroy() }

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
