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
 * - when days go by with nothing done (or the Qur'an goal left), one daily word that it is slipping
 *   (see [lapse]): from the second day, firmer as it goes on, then once a week.
 * Never more than [DAILY_MAX] nudges a day. Each alarm is inexact: a few minutes either way is
 * fine for a nudge, and it lets the phone batch the wake-up.
 */
object HabitNudges {
    const val LEAD_MINUTES = 45L
    const val DAILY_MAX = 4
    private const val NUDGE_ID = 1009
    private const val LAPSE_ID = 1010

    /** What the daily lapse check says. Pure, for tests. */
    sealed interface Lapse {
        /** Nothing done (no adhkaar, no Qur'an) for [days] days up to yesterday. */
        data class Habit(val days: Int) : Lapse
        /** The adhkaar are kept but the Qur'an goal hasn't been read for [days] days. */
        data class Quran(val days: Int) : Lapse
    }

    /** On which days of a lapse to speak: the 2nd, 3rd, 5th and 7th, then once a week. */
    internal fun speaksOn(days: Int) = days in setOf(2, 3, 5, 7) || (days > 7 && days % 7 == 0)

    /** What else is known when a lapse speaks. */
    data class LapseContext(
        /** A Qur'an goal runs and was left as long too. */
        val goalToo: Boolean,
        /** The streak still standing (a grace day holds it), or 0. */
        val heldStreak: Int,
        /** The streak these days ended, or 0. */
        val endedStreak: Int,
        /** Turns between wordings on days with more than one (the day of the year). */
        val turn: Int,
        /** A mend can be offered (none used in the last [org.adhkaar.app.data.Habit.MEND_EVERY_DAYS] days). */
        val canMend: Boolean = true,
    )

    /** The words of a lapse note, as resources. Pure, for tests. */
    data class Words(val title: Text, val text: Text) {
        sealed interface Text {
            data class Plain(val res: Int) : Text
            data class Count(val res: Int, val n: Int) : Text
            data class Plural(val res: Int, val n: Int) : Text
        }
    }

    fun words(lapse: Lapse, c: LapseContext): Words {
        fun plain(res: Int) = Words.Text.Plain(res)
        fun count(res: Int, n: Int) = Words.Text.Count(res, n)
        fun plural(res: Int, n: Int) = Words.Text.Plural(res, n)
        fun <T> pick(vararg options: T) = options[c.turn % options.size]
        return when (lapse) {
            is Lapse.Quran -> when {
                lapse.days == 2 -> Words(plain(R.string.lapse_quran_two_title), plain(R.string.lapse_quran_two_text))
                lapse.days < 7 -> Words(plural(R.plurals.lapse_quran_title, lapse.days), count(R.string.lapse_quran_text_few, lapse.days))
                else -> Words(plural(R.plurals.lapse_quran_title, lapse.days), plain(R.string.lapse_quran_text_week))
            }
            is Lapse.Habit -> {
                val d = lapse.days
                when {
                    c.heldStreak > 0 -> Words(plural(R.plurals.lapse_grace_title, c.heldStreak), plain(R.string.lapse_grace_text))
                    d == 2 && c.endedStreak >= 3 -> Words(plural(R.plurals.lapse_ended_title, c.endedStreak), plain(if (c.canMend) R.string.lapse_ended_text else R.string.lapse_ended_text_no_mend))
                    d == 2 -> Words(plain(R.string.lapse_two_title), plain(if (c.goalToo) R.string.lapse_two_text_goal else R.string.lapse_two_text))
                    d == 3 -> Words(plain(R.string.lapse_three_title), plain(if (c.goalToo) R.string.lapse_three_text_goal else R.string.lapse_three_text))
                    d < 7 -> Words(plural(R.plurals.lapse_days_title, d), pick(count(R.string.lapse_few_text_shield, d), plain(R.string.lapse_few_text_back)))
                    d < 14 -> Words(
                        if (d == 7) plain(R.string.lapse_week_title) else plural(R.plurals.lapse_days_title, d),
                        pick(plain(R.string.lapse_week_text_hadith), count(R.string.lapse_week_text_sky, d)),
                    )
                    d < 28 -> Words(if (d == 14) plain(R.string.lapse_two_weeks_title) else plural(R.plurals.lapse_days_title, d), plain(R.string.lapse_long_text))
                    else -> Words(plural(R.plurals.lapse_days_title, d), plain(R.string.lapse_month_text))
                }
            }
        }
    }

    fun lapse(habitDays: Int, quranDays: Int?): Lapse? = when {
        habitDays >= 2 -> if (speaksOn(habitDays)) Lapse.Habit(habitDays) else null
        quranDays != null && quranDays >= 2 && speaksOn(quranDays) -> Lapse.Quran(quranDays)
        else -> null
    }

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
        scheduleLapseCheck(context)
    }

    /**
     * Once a day, an hour into the morning's adhkaar time (noon with mornings off): the lapse check.
     * Mornings are when starting again is easiest; the morning reminder has rung by then.
     */
    private fun scheduleLapseCheck(context: Context) {
        val settings = SettingsStore.get(context).current
        val now = ZonedDateTime.now()
        val at = listOf(now.toLocalDate(), now.toLocalDate().plusDays(1)).map { day ->
            if (settings.schedule(SessionType.MORNING).enabled) {
                AdhkaarWindows.window(settings, SessionType.MORNING, day).opens.plusMinutes(60)
            } else {
                day.atTime(12, 0).atZone(now.zone)
            }
        }.firstOrNull { it.isAfter(now) } ?: return
        context.getSystemService(AlarmManager::class.java)
            .setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at.toInstant().toEpochMilli(), lapseIntent(context))
    }

    fun onLapseCheck(context: Context) {
        scheduleLapseCheck(context)
        val today = LocalDate.now()
        val prefs = prefs(context)
        if (prefs.getString("lapse_day", null) == today.toString()) return
        val habit = Habit.of(context, today)
        // Days up to yesterday with nothing done (a grace day covers the streak, not the slipping).
        var habitDays = 0
        var day = today.minusDays(1)
        while (habit.days[day].let { it != null && it != Habit.Day.KEPT }) { habitDays++; day = day.minusDays(1) }
        val quran = org.adhkaar.app.data.quran.QuranStore.get(context)
        val goal = quran.goal.value.takeIf { quran.goalChosen }
        val quranDays = goal?.takeIf { it.end == null || !it.end.isBefore(today.minusDays(1)) }?.let { g ->
            val log = quran.log.value
            var n = 0
            var d = today.minusDays(1)
            while (!d.isBefore(g.start) && !d.isBefore(today.minusDays(60)) && log.none { it.startsWith("$d|") }) { n++; d = d.minusDays(1) }
            n
        }
        val lapse = lapse(habitDays, quranDays) ?: return
        // How long the streak ran before these days: a streak just lost is worth naming.
        var ran = 0
        var back = today.minusDays(habitDays + 1L)
        while (habit.days[back] == Habit.Day.KEPT) { ran++; back = back.minusDays(1) }
        val words = words(lapse, LapseContext(
            goalToo = quranDays != null && quranDays >= habitDays,
            heldStreak = habit.streak,
            endedStreak = if (habit.streak == 0) ran else 0,
            turn = today.dayOfYear,
            canMend = Habit.canMend(context, today),
        ))
        val res = context.resources
        fun say(w: Words.Text) = when (w) {
            is Words.Text.Plain -> context.getString(w.res)
            is Words.Text.Count -> context.getString(w.res, w.n)
            is Words.Text.Plural -> res.getQuantityString(w.res, w.n, w.n)
        }
        val title = say(words.title)
        val text = say(words.text)
        Notifications.showNudge(context, LAPSE_ID, title, text)
        prefs.edit().putString("lapse_day", today.toString()).apply()
    }

    private fun lapseIntent(context: Context): PendingIntent =
        PendingIntent.getBroadcast(
            context, 160,
            Intent(context, SessionAlarmReceiver::class.java).setAction(SessionAlarmReceiver.ACTION_LAPSE),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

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
            else -> {
                // The way back, made concrete: the set is already lighter after the days away.
                val pace = org.adhkaar.app.data.PaceStore.get(context)
                val (size, total) = pace.progress(type)
                if (size < total) {
                    context.getString(R.string.nudge_comeback_short, size, pace.minutesFor(type, size))
                } else {
                    context.getString(R.string.nudge_comeback_more)
                }
            }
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
