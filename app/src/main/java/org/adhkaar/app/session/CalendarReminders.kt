package org.adhkaar.app.session

import android.content.Context
import org.adhkaar.app.R
import org.adhkaar.app.data.IslamicCalendar
import org.adhkaar.app.data.SettingsStore
import org.adhkaar.app.data.eveBody
import org.adhkaar.app.data.title
import org.adhkaar.app.schedule.AlarmScheduler
import java.time.LocalDate

/** Friday and fasting-day reminders, driven by the (user-adjusted) Hijri date. */
object CalendarReminders {

    /** 20:00 each day: remind about tomorrow's fast or Eid, so there's time for the intention and suhur. */
    fun onEveningCheck(context: Context) {
        AlarmScheduler.scheduleCalendar(context)
        // A milestone reached today and not yet seen (pages read in the reader, say).
        ProgressNotes.milestones(context)
        // A memorised surah whose review is waiting.
        HifzNotes.onEvening(context)
        val settings = SettingsStore.get(context).current
        if (!settings.calendarReminders) return
        val tomorrow = LocalDate.now().plusDays(1)
        val event = IslamicCalendar.eveReminder(tomorrow, org.adhkaar.app.data.MoonSighting.hijriFor(context, tomorrow, settings)) ?: return
        Notifications.showCalendar(context, context.getString(R.string.reminder_eve_title, event.title(context)), event.eveBody(context))
    }

    /**
     * Ramadan: before suhoor ends, at Maghrib the dua for breaking the fast, and after Isha on the
     * last ten nights a word that the night has come (the odd ones may be Laylat al-Qadr). [note]
     * is which, from the alarm; without it (an older alarm), whichever time is nearer now. Then
     * the next is set.
     */
    fun onRamadan(context: Context, note: String? = null) {
        AlarmScheduler.scheduleCalendar(context)
        val settings = SettingsStore.get(context).current
        if (!settings.calendarReminders || !settings.ramadanReminders) return
        val today = LocalDate.now()
        val (fajr, maghrib, _) = org.adhkaar.app.data.Ramadan.times(settings, today)
        val kind = org.adhkaar.app.data.Ramadan.Note.entries.firstOrNull { it.name == note } ?: run {
            val now = java.time.LocalTime.now()
            val minutes = { t: java.time.LocalTime -> kotlin.math.abs(java.time.Duration.between(now, t).toMinutes()) }
            if (minutes(fajr.minusMinutes(org.adhkaar.app.data.Ramadan.SUHOOR_LEAD_MINUTES)) < minutes(maghrib)) org.adhkaar.app.data.Ramadan.Note.SUHOOR
            else org.adhkaar.app.data.Ramadan.Note.IFTAR
        }
        val hijri = org.adhkaar.app.data.MoonSighting.hijriFor(context, today, settings)
        if (hijri.month != 9) return
        fun dua(id: String): String? = org.adhkaar.app.data.CollectionsRepository.get(context, "ramadan")?.items?.firstOrNull { it.id == id }
            ?.let { d -> listOf(d.arabic, d.transliteration, d.translation).filter { it.isNotBlank() }.joinToString("\n") }
        when (kind) {
            org.adhkaar.app.data.Ramadan.Note.SUHOOR -> Notifications.showCalendar(
                context, context.getString(R.string.ramadan_note_suhoor_title, org.adhkaar.app.ui.components.formatTime(context, java.time.ZonedDateTime.now().with(fajr))),
                context.getString(R.string.ramadan_note_suhoor_body), Notifications.RAMADAN_ID,
            )
            org.adhkaar.app.data.Ramadan.Note.IFTAR -> Notifications.showCalendar(
                context, context.getString(R.string.ramadan_note_iftar_title), dua("ramadan_iftar") ?: return, Notifications.RAMADAN_ID,
            )
            org.adhkaar.app.data.Ramadan.Note.NIGHT -> {
                val night = org.adhkaar.app.data.Ramadan.nightAfter(org.adhkaar.app.data.MoonSighting.hijriFor(context, today.plusDays(1), settings)) ?: return
                val words = ramadanNight(night)
                val body = context.getString(words.second) + (dua("ramadan_laylat_al_qadr")?.let { "\n\n$it" } ?: "")
                Notifications.showCalendar(context, context.getString(words.first, night), body, Notifications.RAMADAN_ID)
            }
        }
    }

    /** The title and opening line for a night of the last ten: the first, an odd one, or an even one. Pure, for tests. */
    internal fun ramadanNight(night: Int): Pair<Int, Int> = when {
        night == 21 -> R.string.ramadan_note_night_first_title to R.string.ramadan_note_night_first_body
        night % 2 == 1 -> R.string.ramadan_note_night_odd_title to R.string.ramadan_note_night_odd_body
        else -> R.string.ramadan_note_night_even_title to R.string.ramadan_note_night_even_body
    }

    /** Friday morning: Surah al-Kahf and salawat. */
    fun onFriday(context: Context) {
        AlarmScheduler.scheduleCalendar(context)
        if (!SettingsStore.get(context).current.calendarReminders) return
        Notifications.showCalendar(
            context, context.getString(R.string.reminder_friday_title),
            context.getString(R.string.reminder_friday_body),
        )
    }
}
