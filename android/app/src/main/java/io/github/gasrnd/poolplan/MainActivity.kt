package io.github.gasrnd.poolplan

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.os.Message
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient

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
        private const val PICK_FILES = 7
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

        web.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                if (isOwn(request.url)) return false
                openOutside(request.url)
                return true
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
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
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
