package org.adhkaar.app.ui

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.addCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.adhkaar.app.R
import org.adhkaar.app.data.SessionState
import org.adhkaar.app.data.SessionType
import org.adhkaar.app.session.QuranReminders
import org.adhkaar.app.session.SessionLauncher
import org.adhkaar.app.ui.session.SessionScreen
import org.adhkaar.app.ui.theme.AdhkaarTheme
import org.adhkaar.app.ui.theme.Auras
import java.time.LocalTime

/**
 * Full-screen session. Opens over the lock screen and keeps the screen on. It shares the app's
 * task, so the launcher icon returns to it, and it reopens on the same page after the process is
 * killed (see [org.adhkaar.app.data.ResumeState]).
 */
class SessionActivity : ComponentActivity() {
    private var type by mutableStateOf(SessionType.MORNING)
    /** A collection held by its reminder (before sleep, after salah), shown instead of morning/evening. */
    private var collection by mutableStateOf<String?>(null)

    override fun attachBaseContext(base: android.content.Context) {
        super.attachBaseContext(org.adhkaar.app.data.Languages.wrap(base))
    }

    // Any touch on the session answers the alert, so the ringing stops.
    override fun onUserInteraction() {
        super.onUserInteraction()
        SessionLauncher.silence(this)
    }

    // Counting without looking: while a session counts with them, the volume keys count one.
    override fun onKeyDown(keyCode: Int, event: android.view.KeyEvent): Boolean {
        val volume = keyCode == android.view.KeyEvent.KEYCODE_VOLUME_UP || keyCode == android.view.KeyEvent.KEYCODE_VOLUME_DOWN
        if (volume && org.adhkaar.app.ui.session.CountKeys.active) {
            if (event.repeatCount == 0) org.adhkaar.app.ui.session.CountKeys.presses.tryEmit(Unit)
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: android.view.KeyEvent): Boolean {
        val volume = keyCode == android.view.KeyEvent.KEYCODE_VOLUME_UP || keyCode == android.view.KeyEvent.KEYCODE_VOLUME_DOWN
        return if (volume && org.adhkaar.app.ui.session.CountKeys.active) true else super.onKeyUp(keyCode, event)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        type = resolveType(intent)
        collection = intent?.getStringExtra(EXTRA_COLLECTION)

        onBackPressedDispatcher.addCallback(this) {
            if (SessionLauncher.isLockdownActive(this@SessionActivity)) {
                // With no break left, the toast doesn't point to one.
                val text = if (breakOptions().isEmpty()) R.string.session_lockdown_toast_last else R.string.session_lockdown_toast
                Toast.makeText(this@SessionActivity, getString(text), Toast.LENGTH_SHORT).show()
            } else {
                closeQuranReminder()
                finish()
            }
        }

        setContent {
            val held = collection
            if (held == QuranReminders.QURAN) {
                // The day's Qur'an: the reader, on the next page, counting. Its share read, it lets go.
                // Closed as a pop-up, it's dismissed; under Lockdown the way out is a pause.
                val today = java.time.LocalDate.now()
                val start = androidx.compose.runtime.remember { QuranReminders.startPage(this, today) }
                AdhkaarTheme(aura = Auras.of(type)) {
                    org.adhkaar.app.ui.quran.QuranReader(
                        start,
                        onClose = {
                            closeQuranReminder()
                            finish()
                        },
                        onTargetMet = { finish() },
                        counting = true,
                        locked = { SessionLauncher.isLockdownActive(this) },
                        breakOptions = { breakOptions() },
                        onBreak = { minutes ->
                            SessionLauncher.takeBreak(this, minutes)
                            finish()
                        },
                    )
                }
            } else if (held != null) {
                // Read or closed (with the usual confirmation), the reminder lets go.
                org.adhkaar.app.ui.session.CollectionSessionScreen(held, onFinish = {
                    SessionLauncher.endCollection(this, held)
                    finish()
                })
            } else {
                AdhkaarTheme(aura = Auras.of(type)) {
                    SessionScreen(type = type, onFinish = { finish() })
                }
            }
        }
    }

    /** A Qur'an pop-up closed without Lockdown: it was seen, so it lets go. */
    private fun closeQuranReminder() {
        if (collection == QuranReminders.QURAN && !SessionLauncher.isLockdownActive(this)) SessionLauncher.endCollection(this, QuranReminders.QURAN)
    }

    /** The pauses offered under Lockdown: the ones that end before the reminder's hour does. Empty otherwise. */
    private fun breakOptions(): List<Int> {
        if (!SessionLauncher.isLockdownActive(this)) return emptyList()
        val pending = SessionState.get(this).pending ?: return emptyList()
        val end = org.adhkaar.app.session.AlertPolicy.windowEndMillis(pending, SessionLauncher.windowMinutes(this, pending))
        return org.adhkaar.app.session.AlertPolicy.breakOptions(System.currentTimeMillis(), end)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        type = resolveType(intent)
        collection = intent.getStringExtra(EXTRA_COLLECTION)
    }

    override fun onResume() {
        super.onResume()
        isVisible = true
    }

    override fun onPause() {
        isVisible = false
        super.onPause()
    }

    private fun resolveType(intent: Intent?): SessionType =
        SessionType.fromKey(intent?.getStringExtra(EXTRA_TYPE))
            ?: SessionState.get(this).pending?.type
            ?: if (LocalTime.now().hour < 12) SessionType.MORNING else SessionType.EVENING

    companion object {
        const val EXTRA_TYPE = "type"
        const val EXTRA_COLLECTION = "collection"

        /** Read by the enforcement service: while this is on screen, nothing needs covering. */
        @Volatile
        var isVisible = false
            private set
    }
}
