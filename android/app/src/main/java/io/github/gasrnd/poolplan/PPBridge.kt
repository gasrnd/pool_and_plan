package io.github.gasrnd.poolplan

import android.content.Context
import android.webkit.JavascriptInterface

/** window.PPAndroid in the page: Pool & Plan hands over the widgets' picture, and says when a background refresh is done. */
class PPBridge(private val ctx: Context, private val onDone: (() -> Unit)? = null) {
    @JavascriptInterface
    fun setSnapshot(json: String) {
        Store.saveSnapshot(ctx, json)
        Widgets.refreshAll(ctx)
    }

    @JavascriptInterface
    fun snapshotDone() {
        onDone?.invoke()
    }
}
