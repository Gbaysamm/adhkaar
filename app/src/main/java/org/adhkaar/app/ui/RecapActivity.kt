package org.adhkaar.app.ui

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import org.adhkaar.app.data.Recap
import org.adhkaar.app.ui.recap.RecapStories
import org.adhkaar.app.ui.recap.heldDhikr
import org.adhkaar.app.ui.theme.AdhkaarTheme
import org.adhkaar.app.ui.theme.Auras

/** The week as stories, full screen, from the Friday note or Home. Seen once opened. */
class RecapActivity : ComponentActivity() {
    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(org.adhkaar.app.data.Languages.wrap(base))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        // The kind asked for (a note opens its own), else the newest not yet seen, else the first.
        val all = Recap.available(this)
        val asked = intent.getStringExtra(EXTRA_KIND)?.let { k -> all.firstOrNull { it.kind.name == k } }
        val recap = asked ?: all.firstOrNull { !Recap.seen(this, it) } ?: all.firstOrNull()
        if (recap == null) {
            finish()
            return
        }
        Recap.markSeen(this, recap)
        val held = heldDhikr(this, recap)
        setContent {
            AdhkaarTheme(Auras.dawn) {
                RecapStories(recap, held, onClose = { finish() })
            }
        }
    }

    companion object {
        private const val EXTRA_KIND = "kind"

        fun intent(context: Context, kind: org.adhkaar.app.data.RecapKind? = null): Intent =
            Intent(context, RecapActivity::class.java).apply { kind?.let { putExtra(EXTRA_KIND, it.name) } }
    }
}
