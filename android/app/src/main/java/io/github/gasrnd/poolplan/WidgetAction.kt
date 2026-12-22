package io.github.gasrnd.poolplan

import android.app.Activity
import android.content.Intent
import android.os.Bundle

/**
 * Every tap on a list-widget row comes here first (a widget list has a single tap target for all its rows).
 * The ring completes the task without opening the app; anything else opens the app as before.
 * Invisible: it never shows a window and finishes at once.
 */
class WidgetAction : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val i = intent
        if (i?.getStringExtra("open") == "complete") {
            val id = i.getStringExtra("id")
            if (!id.isNullOrEmpty()) Complete.task(applicationContext, id)
        } else if (i != null) {
            startActivity(Intent(this, MainActivity::class.java).putExtras(i)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP))
        }
        finish()
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)
    }
}
