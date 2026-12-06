package org.adhkaar.app.session

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import org.adhkaar.app.R
import org.adhkaar.app.data.AdhkaarWindows
import org.adhkaar.app.data.Habit
import org.adhkaar.app.data.SessionState
import org.adhkaar.app.data.SessionType
import org.adhkaar.app.data.SettingsStore
import org.adhkaar.app.data.Streaks
import org.adhkaar.app.schedule.SessionAlarmReceiver
import org.adhkaar.app.ui.components.formatTime
import java.time.LocalDate
import java.time.ZonedDateTime

/**
 * The habit's gentle nudges, beside the reminders the user set:
 * - [LEAD_MINUTES] before a morning's or evening's time ends with its adhkaar unread, one note
 *   that they're still open (and, with a streak going, that it rests on them);
 * - the morning after a day slipped, the morning reminder says to start again (see [comeback]).
 * Never more than [DAILY_MAX] nudges a day. Each alarm is inexact: a few minutes either way is
 * fine for a nudge, and it lets the phone batch the wake-up.
 */
object HabitNudges {
    const val LEAD_MINUTES = 45L
    const val DAILY_MAX = 4
    private const val NUDGE_ID = 1009

    /** What a nudge says, or null to stay quiet. Pure, for tests. */
    sealed interface Nudge {
        data class StillOpen(val type: SessionType, val until: ZonedDateTime, val streak: Int) : Nudge
    }

    fun decide(type: SessionType, done: Boolean, reading: Boolean, sentToday: Int, streak: Int, keptToday: Boolean, until: ZonedDateTime): Nudge? {
        if (done || reading || sentToday >= DAILY_MAX) return null
        return Nudge.StillOpen(type, until, if (keptToday) 0 else streak)
    }

    /** Arms the next nudge for each morning and evening switched on. */
    fun schedule(context: Context) {
        val settings = SettingsStore.get(context).current
        val am = context.getSystemService(AlarmManager::class.java)
        val now = ZonedDateTime.now()
        SessionType.entries.forEach { type ->
            val operation = intent(context, type)
            if (!settings.schedule(type).enabled) {
                am.cancel(operation)
                return@forEach
            }
            val at = listOf(now.toLocalDate(), now.toLocalDate().plusDays(1))
                .map { AdhkaarWindows.window(settings, type, it).let { w -> maxOf(w.closes.minusMinutes(LEAD_MINUTES), w.opens.plusMinutes(10)) } }
                .firstOrNull { it.isAfter(now) } ?: return@forEach
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at.toInstant().toEpochMilli(), operation)
        }
    }

    fun onNudge(context: Context, type: SessionType) {
        schedule(context)
        val state = SessionState.get(context)
        val today = LocalDate.now()
        val settings = SettingsStore.get(context).current
        val pending = state.pending
        val reading = pending != null && pending.type == type && pending.collection == null &&
            (org.adhkaar.app.ui.SessionActivity.isVisible || state.progress().values.any { it > 0 })
        val habit = Habit.of(context, today)
        val until = AdhkaarWindows.window(settings, type, today).closes
        val nudge = decide(type, Streaks.isDone(state.historyFlow.value, today, type), reading, sentToday(context, today), habit.streak, habit.keptToday, until)
            ?: return
        when (nudge) {
            is Nudge.StillOpen -> {
                val clock = formatTime(context, nudge.until)
                val title = if (nudge.streak > 0) {
                    context.resources.getQuantityString(R.plurals.nudge_streak_title, nudge.streak, nudge.streak)
                } else {
                    context.getString(if (type == SessionType.MORNING) R.string.nudge_open_morning else R.string.nudge_open_evening)
                }
                val text = context.getString(
                    if (nudge.streak > 0) {
                        if (type == SessionType.MORNING) R.string.nudge_streak_text_morning else R.string.nudge_streak_text_evening
                    } else {
                        R.string.nudge_open_text
                    },
                    clock,
                )
                Notifications.showNudge(context, NUDGE_ID, title, text)
            }
        }
        count(context, today)
    }

    /**
     * The morning reminder's words after a day slipped: start again, kindly. Null when nothing
     * slipped (the usual words stand).
     */
    fun comeback(context: Context, type: SessionType): String? {
        if (type != SessionType.MORNING) return null
        val habit = Habit.of(context)
        return when {
            habit.streak > 0 || habit.missedInARow == 0 -> null
            habit.missedInARow == 1 -> context.getString(R.string.nudge_comeback_one)
            else -> context.getString(R.string.nudge_comeback_more)
        }
    }

    private fun prefs(context: Context) = context.getSharedPreferences("habit", Context.MODE_PRIVATE)

    private fun sentToday(context: Context, today: LocalDate): Int =
        prefs(context).let { if (it.getString("day", null) == today.toString()) it.getInt("count", 0) else 0 }

    private fun count(context: Context, today: LocalDate) {
        prefs(context).edit().putString("day", today.toString()).putInt("count", sentToday(context, today) + 1).apply()
    }

    private fun intent(context: Context, type: SessionType): PendingIntent =
        PendingIntent.getBroadcast(
            context, 150 + type.ordinal,
            Intent(context, SessionAlarmReceiver::class.java)
                .setAction(SessionAlarmReceiver.ACTION_NUDGE)
                .putExtra(SessionAlarmReceiver.EXTRA_TYPE, type.key),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
}
