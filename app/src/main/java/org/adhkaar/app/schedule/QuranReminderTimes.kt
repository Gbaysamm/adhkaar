package org.adhkaar.app.schedule

import java.time.LocalDate
import java.time.ZonedDateTime
import kotlin.random.Random

/** When the Qur'an reminders fire, and whether they should. Pure, so it can be unit tested. */
object QuranReminderTimes {
    /** al-Mulk's default: this long after the user's Isha time. */
    const val MULK_AFTER_ISHA_MINUTES = 30

    /** al-Mulk's pages in the Madinah mushaf (1421 AH print), the one the reader shows. */
    val MULK_PAGES = 562..564

    /** al-Kahf's pages, likewise. */
    val KAHF_PAGES = 293..304

    /**
     * The minute of the day a random-time reminder fires on [date]: somewhere in the window from
     * [startMinute] to [endMinute], picked from the date so it doesn't move when the alarms are
     * re-armed (boot, a settings change) but differs from one day to the next. A window that ends
     * before it starts runs past midnight; the result can then be past 1440, i.e. after midnight
     * of the next day. An empty window is its start.
     */
    fun randomMinute(date: LocalDate, startMinute: Int, endMinute: Int): Int {
        val length = Math.floorMod(endMinute - startMinute, MINUTES_PER_DAY)
        if (length == 0) return startMinute
        return startMinute + Random(date.toEpochDay() * 7919 + startMinute * 31 + endMinute).nextInt(length + 1)
    }

    /**
     * The next daily reminder strictly after [now], never on a day already reminded
     * ([lastShown]), so changing the time after today's reminder doesn't bring a second one.
     * [minuteOn] gives the minute of the day for a date (fixed or [randomMinute]); minutes past
     * 1440 roll into the next day. Returns the day the reminder is for (what [lastShown] records)
     * and when it fires.
     */
    fun next(now: ZonedDateTime, lastShown: LocalDate?, minuteOn: (LocalDate) -> Int): Pair<LocalDate, ZonedDateTime> {
        var day = now.toLocalDate().minusDays(1)
        while (true) {
            if (lastShown == null || day.isAfter(lastShown)) {
                val at = day.atStartOfDay(now.zone).plusMinutes(minuteOn(day).toLong())
                if (at.isAfter(now)) return day to at
            }
            day = day.plusDays(1)
        }
    }

    /** al-Mulk's minute of the day: the user's own ([chosenMinute] ≥ 0), or [MULK_AFTER_ISHA_MINUTES] after Isha. */
    fun mulkMinute(chosenMinute: Int, ishaMinute: Int): Int =
        if (chosenMinute >= 0) chosenMinute else Math.floorMod(ishaMinute + MULK_AFTER_ISHA_MINUTES, MINUTES_PER_DAY)

    /** Pages still to read today, 0 when today's target is met: then the reminder stays quiet. */
    fun pagesLeft(target: Int, readToday: Int): Int = (target - readToday).coerceAtLeast(0)

    /** Every page of [pages] was read on [date] ("date|page" entries, as QuranStore.log keeps them). */
    fun allRead(log: Set<String>, date: LocalDate, pages: IntRange): Boolean = pages.all { "$date|$it" in log }

    private const val MINUTES_PER_DAY = 24 * 60
}
