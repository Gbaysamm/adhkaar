package org.adhkaar.app.data.quran

import org.adhkaar.app.schedule.QuranReminderTimes
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * The surah the sunnah asks for now, offered on the home page as the after-salah adhkaar are:
 * al-Mulk at night, from Isha until Fajr, and al-Kahf on Friday, from Fajr until Maghrib. Each
 * goes away once its pages are read. Pure, so it can be unit tested.
 */
object SunnahSurahs {
    enum class Kind(val surah: Int, val pages: IntRange) {
        MULK(67, QuranReminderTimes.MULK_PAGES),
        KAHF(18, QuranReminderTimes.KAHF_PAGES),
    }

    /** [startsAt] is the time it's meant for, while that's still to come tonight; null once it's time. */
    data class Due(val kind: Kind, val startsAt: LocalTime? = null)

    fun due(now: LocalDateTime, fajr: LocalTime, maghrib: LocalTime, isha: LocalTime, mulkAt: LocalTime, log: Set<String>): Due? {
        val t = now.toLocalTime()
        val date = now.toLocalDate()
        if (t >= isha || t < fajr) {
            // The night belongs to the day it began on.
            val night = if (t < fajr) date.minusDays(1) else date
            val read = QuranReminderTimes.allRead(log, night, Kind.MULK.pages) || QuranReminderTimes.allRead(log, date, Kind.MULK.pages)
            if (read) return null
            return Due(Kind.MULK, mulkAt.takeIf { t >= isha && t < it })
        }
        if (date.dayOfWeek == DayOfWeek.FRIDAY && t >= fajr && t < maghrib && !QuranReminderTimes.allRead(log, date, Kind.KAHF.pages)) {
            return Due(Kind.KAHF)
        }
        return null
    }
}
