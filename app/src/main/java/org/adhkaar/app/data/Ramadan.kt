package org.adhkaar.app.data

import android.content.Context
import org.adhkaar.app.schedule.PrayerClock
import java.time.LocalDate
import java.time.LocalTime

/**
 * Ramadan mode: every Ramadan, found from the (moon-sighted or adjusted) Hijri date, so it comes
 * back each year by itself. What part of the fasting day it is, how long until suhoor ends or
 * iftar, and which night of the last ten. Pure apart from [times], so it can be unit tested.
 */
object Ramadan {
    /** Suhoor reminder this long before Fajr. */
    const val SUHOOR_LEAD_MINUTES = 40L
    /** The iftar moment: from a little before Maghrib until a while after. */
    const val IFTAR_BEFORE_MINUTES = 20L
    const val IFTAR_AFTER_MINUTES = 40L

    enum class Phase {
        /** The night before the first fast: Ramadan begins with tonight's tarawih. */
        EVE,
        /** Before Fajr: suhoor. */
        SUHOOR,
        /** Fajr to a little before Maghrib. */
        FASTING,
        /** Around Maghrib: the dua for breaking the fast. */
        IFTAR,
        /** After iftar until midnight-ish: tarawih, and in the last ten, the night. */
        NIGHT,
    }

    /**
     * Today in Ramadan. [day] is the day of the fast (1–30; 0 on the eve). [night] is the night of
     * the last ten we're in (21–30), counting a night from the Maghrib before its day, as the
     * Hijri day does. [exact] says the times are calculated for the person's location; otherwise
     * they're the person's own times and the card says so.
     */
    data class Today(
        val day: Int,
        val phase: Phase,
        val fajr: LocalTime,
        val maghrib: LocalTime,
        val exact: Boolean,
        val night: Int?,
    ) {
        val lastTen get() = day >= 21 || (night ?: 0) >= 21
        val oddNight get() = night != null && night % 2 == 1
    }

    /**
     * [hijri] is today's date, [tomorrow] tomorrow's (to see the eve). Null outside Ramadan and
     * its eve.
     */
    fun today(hijri: HijriDay, tomorrow: HijriDay, now: LocalTime, fajr: LocalTime, maghrib: LocalTime, exact: Boolean): Today? {
        if (hijri.month != 9) {
            // The eve: Maghrib on the last day of Sha'ban, when tomorrow is the first fast.
            if (tomorrow.month == 9 && tomorrow.day == 1 && now >= maghrib) return Today(0, Phase.EVE, fajr, maghrib, exact, null)
            return null
        }
        val phase = when {
            now < fajr -> Phase.SUHOOR
            now < maghrib.minusMinutes(IFTAR_BEFORE_MINUTES) -> Phase.FASTING
            now < maghrib.plusMinutes(IFTAR_AFTER_MINUTES) -> Phase.IFTAR
            else -> Phase.NIGHT
        }
        // After Maghrib the night belongs to tomorrow; before Fajr, it's still today's.
        val night = when {
            now >= maghrib -> if (tomorrow.month == 9) tomorrow.day else null
            now < fajr -> hijri.day
            else -> null
        }?.takeIf { it in 21..30 }
        return Today(hijri.day, phase, fajr, maghrib, exact, night)
    }

    /**
     * Fajr and Maghrib for [date]: calculated for the person's location when there is one (the
     * fast must never be broken early on a guess), else their own prayer times. The Boolean says
     * which.
     */
    fun times(settings: AppSettings, date: LocalDate): Triple<LocalTime, LocalTime, Boolean> {
        val calculated = PrayerClock.calculated(settings, date)
        val fajr = calculated?.get(Prayer.FAJR)
        val maghrib = calculated?.get(Prayer.MAGHRIB)
        return if (fajr != null && maghrib != null) Triple(fajr, maghrib, true)
        else Triple(PrayerClock.time(settings, Prayer.FAJR), PrayerClock.time(settings, Prayer.MAGHRIB), false)
    }

    /** For renders: Ramadan as though it were now. */
    @androidx.annotation.VisibleForTesting var preview: Today? = null

    /** Today in Ramadan for the app as it is now, or null. */
    fun now(context: Context, settings: AppSettings, date: LocalDate = LocalDate.now(), at: LocalTime = LocalTime.now()): Today? {
        preview?.let { return it }
        val hijri = MoonSighting.hijriFor(context, date, settings)
        val tomorrow = MoonSighting.hijriFor(context, date.plusDays(1), settings)
        if (hijri.month != 9 && tomorrow.month != 9) return null
        val (fajr, maghrib, exact) = times(settings, date)
        return today(hijri, tomorrow, at, fajr, maghrib, exact)
    }

    /** The note for a night of the last ten comes this long after Isha. */
    const val NIGHT_AFTER_ISHA_MINUTES = 30L

    /** [NIGHT]: one of the last ten nights has begun (the odd ones may be Laylat al-Qadr). */
    enum class Note { SUHOOR, IFTAR, NIGHT }

    /**
     * The next Ramadan note after [now] within the next two days: suhoor [SUHOOR_LEAD_MINUTES]
     * before Fajr on a fasting day, the iftar dua at Maghrib, and on the evenings that begin the
     * last ten nights, a word [NIGHT_AFTER_ISHA_MINUTES] after Isha. [isFast] says whether a date
     * is a day of Ramadan; [timesOn] gives its Fajr and Maghrib; [nightAfter] the night of the last
     * ten that begins on a date's evening (21–30), or null; [ishaOn] that evening's Isha.
     */
    fun nextNote(
        now: java.time.LocalDateTime,
        isFast: (LocalDate) -> Boolean,
        timesOn: (LocalDate) -> Pair<LocalTime, LocalTime>,
        nightAfter: (LocalDate) -> Int? = { null },
        ishaOn: (LocalDate) -> LocalTime? = { null },
    ): Pair<Note, java.time.LocalDateTime>? {
        for (offset in 0L..1L) {
            val date = now.toLocalDate().plusDays(offset)
            if (!isFast(date)) continue
            val (fajr, maghrib) = timesOn(date)
            val suhoor = date.atTime(fajr).minusMinutes(SUHOOR_LEAD_MINUTES)
            if (suhoor.isAfter(now)) return Note.SUHOOR to suhoor
            val iftar = date.atTime(maghrib)
            if (iftar.isAfter(now)) return Note.IFTAR to iftar
            if (nightAfter(date) != null) {
                val isha = ishaOn(date) ?: continue
                val night = date.atTime(isha).plusMinutes(NIGHT_AFTER_ISHA_MINUTES)
                if (night.isAfter(now)) return Note.NIGHT to night
            }
        }
        return null
    }

    /** The night of the last ten (21–30) that begins on the evening of [date], from [tomorrow]'s Hijri date. */
    fun nightAfter(tomorrow: HijriDay): Int? = tomorrow.day.takeIf { tomorrow.month == 9 && it >= 21 }

    /** Isha on [date]: calculated for the location when there is one, else the person's own time. */
    fun isha(settings: AppSettings, date: LocalDate): LocalTime =
        PrayerClock.calculated(settings, date)?.get(Prayer.ISHA) ?: PrayerClock.time(settings, Prayer.ISHA)
}
