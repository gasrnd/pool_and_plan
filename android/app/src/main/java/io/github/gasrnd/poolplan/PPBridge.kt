package io.github.gasrnd.poolplan

import android.content.ClipboardManager
import android.content.Context
import android.provider.OpenableColumns
import android.util.Base64
import android.webkit.JavascriptInterface
import org.json.JSONObject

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

    /** The page's Paste image button: the first picture in the phone's clipboard, as {name,type,b64}; "" if there is none. */
    @JavascriptInterface
    fun clipImage(): String {
        return try {
            val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val clip = cm.primaryClip ?: return ""
            for (i in 0 until clip.itemCount) {
                val uri = clip.getItemAt(i).uri ?: continue
                val type = ctx.contentResolver.getType(uri) ?: continue
                if (!type.startsWith("image/")) continue
                val bytes = ctx.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: continue
                if (bytes.size > 25 * 1024 * 1024) return "{\"error\":\"big\"}"
                var name = ""
                try {
                    ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                        if (c.moveToFirst()) name = c.getString(0) ?: ""
                    }
                } catch (_: Exception) { }
                return JSONObject().put("name", name).put("type", type)
                    .put("b64", Base64.encodeToString(bytes, Base64.NO_WRAP)).toString()
            }
            ""
        } catch (_: Exception) { "{\"error\":\"read\"}" }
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

    /** "Check widgets" in the app menu: what breaks the calendar widget, with the phone's own data. */
    @JavascriptInterface
    fun widgetCheck(): String = try { WidgetCheck.run(ctx) } catch (e: Throwable) { "Check failed: $e" }
}
