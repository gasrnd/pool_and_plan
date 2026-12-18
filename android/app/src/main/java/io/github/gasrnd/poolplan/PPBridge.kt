package io.github.gasrnd.poolplan

import android.content.Context
import android.webkit.JavascriptInterface

/** window.PPAndroid in the page: Pool & Plan hands over the widgets' picture, and says when a background refresh is done. */
class PPBridge(private val ctx: Context, private val onDone: (() -> Unit)? = null, private val onDictate: ((String) -> Unit)? = null, private val onKeyboard: (() -> Unit)? = null) {
    @JavascriptInterface
    fun setSnapshot(json: String) {
        Store.saveSnapshot(ctx, json)
        Widgets.refreshAll(ctx)
    }

    /** The page's mic: start the phone's own speech recognizer (only in the app window). */
    @JavascriptInterface
    fun dictate(key: String) {
        onDictate?.invoke(key)
    }

    @JavascriptInterface
    fun snapshotDone() {
        onDone?.invoke()
    }

    /** The page put the cursor in a field (a new task's name): bring up the keyboard, which a page can't do by itself. */
    @JavascriptInterface
    fun showKeyboard() {
        onKeyboard?.invoke()
    }
}
