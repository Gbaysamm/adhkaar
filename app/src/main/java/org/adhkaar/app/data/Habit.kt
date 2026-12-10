package org.adhkaar.app.data

import android.content.Context
import org.adhkaar.app.data.quran.QuranStore
import org.adhkaar.app.data.quran.ReadingGoal
import java.time.LocalDate

/**
 * The habit, day by day. A day is kept when one good thing was done in it: the morning or the
 * evening adhkaar (in full, or in part once their time ended), or some Qur'an while a goal runs.
 * See [kept].
 *
 * Keeping seven days in a row earns a grace day (up to [GRACE_MAX] held). A day missed while one
 * is held is spent from it: the streak carries on, so one hard day doesn't undo forty good ones.
 * Two misses in a row with nothing held end it. Pure, given what was done; the [of] helper reads
 * it from the stores.
 */
object Habit {
    const val GRACE_EVERY = 7
    const val GRACE_MAX = 2

    enum class Day { KEPT, GRACED, MISSED }

    data class Status(
        val streak: Int,
        val best: Int,
        /** Grace days held now. */
        val graces: Int,
        val keptToday: Boolean,
        /** Days missed in a row up to yesterday that no grace covered: how long since the habit broke. */
        val missedInARow: Int,
        /** Each day from the first up to yesterday, and today once kept. */
        val days: Map<LocalDate, Day>,
    )

    /** [kept] says whether a day was kept; days before [since] (the app's first day) aren't counted. */
    fun status(since: LocalDate, today: LocalDate, mended: Set<LocalDate> = emptySet(), kept: (LocalDate) -> Boolean): Status {
        val days = LinkedHashMap<LocalDate, Day>()
        var streak = 0
        var best = 0
        var graces = 0
        var keptRun = 0
        var missed = 0
        var day = maxOf(since, today.minusDays(400))
        while (day.isBefore(today)) {
            if (day in mended && !kept(day)) {
                // Mended: the streak runs on through it, as through a grace day, without spending one.
                days[day] = Day.GRACED
                keptRun = 0
            } else if (kept(day)) {
                days[day] = Day.KEPT
                streak++
                keptRun++
                missed = 0
                if (keptRun % GRACE_EVERY == 0 && graces < GRACE_MAX) graces++
            } else if (graces > 0 && streak > 0) {
                days[day] = Day.GRACED
                graces--
                keptRun = 0
            } else {
                days[day] = Day.MISSED
                streak = 0
                keptRun = 0
                missed++
            }
            best = maxOf(best, streak)
            day = day.plusDays(1)
        }
        val keptToday = !today.isBefore(since) && kept(today)
        if (keptToday) {
            days[today] = Day.KEPT
            streak++
            keptRun++
            if (keptRun % GRACE_EVERY == 0 && graces < GRACE_MAX) graces++
            best = maxOf(best, streak)
        }
        return Status(streak, best, graces, keptToday, missed, days)
    }

    /**
     * Whether [date] was kept. One good thing keeps a day, so a busy day never breaks a streak
     * that something was done on:
     * - the morning or the evening adhkaar read in full;
     * - or read in part (one dhikr said in full, see [SessionState.partialFlow]) once that
     *   session's time has ended ([closed]; while it is open the reminders still ask for the rest);
     * - or, while a Qur'an goal the user chose runs, some Qur'an read that day (two pages of
     *   three still count).
     */
    fun kept(
        date: LocalDate,
        today: LocalDate,
        settings: AppSettings,
        history: Set<String>,
        quranLog: Set<String>,
        goal: ReadingGoal?,
        partial: Set<String> = emptySet(),
        closed: (SessionType) -> Boolean = { true },
    ): Boolean {
        val sessions = SessionType.entries.filter { settings.schedule(it).enabled }
        if (sessions.isEmpty() && goal == null) return false
        val adhkaar = SessionType.entries.any { type ->
            Streaks.isDone(history, date, type) ||
                (Streaks.key(date, type) in partial && (date.isBefore(today) || closed(type)))
        }
        if (adhkaar) return true
        if (goal == null || date.isBefore(goal.start) || (goal.end != null && date.isAfter(goal.end))) return false
        return quranLog.any { it.startsWith("$date|") }
    }

    /** Whether today's [type] session's adhkaar time has ended (so a part read of it now counts). */
    fun closedNow(settings: AppSettings, type: SessionType, now: java.time.ZonedDateTime = java.time.ZonedDateTime.now()): Boolean =
        !now.isBefore(AdhkaarWindows.window(settings, type, now.toLocalDate(), now.zone).closes)

    /** Mending a broken streak: keep two days in full and the days that broke it are covered. */
    const val MEND_GAP_MAX = 3
    const val MEND_LOST_MIN = 3
    const val MEND_DAYS = 2
    const val MEND_EVERY_DAYS = 30L

    /**
     * A streak that broke and can be mended: [lost] days long, broken by the empty days [gap].
     * Keeping [MEND_DAYS] days in full straight after (the morning and the evening adhkaar)
     * brings it back; [doneDays] are kept so far.
     */
    data class Mend(val lost: Int, val gap: List<LocalDate>, val doneDays: Int, val todayFull: Boolean = false) {
        val complete get() = doneDays >= MEND_DAYS
    }

    /** The mend open now, if any, from [status] and which days were kept in [full]. Pure. */
    fun mend(status: Status, today: LocalDate, full: (LocalDate) -> Boolean): Mend? {
        for (since in 0L until MEND_DAYS.toLong()) {
            // The first day of the mend: today, or yesterday if it was kept in full.
            val first = today.minusDays(since)
            val before = (0 until since).map { first.plusDays(it) }
            if (!before.all(full)) continue
            var day = first.minusDays(1)
            val gap = mutableListOf<LocalDate>()
            while (status.days[day] == Day.MISSED && gap.size <= MEND_GAP_MAX) { gap += day; day = day.minusDays(1) }
            if (gap.isEmpty() || gap.size > MEND_GAP_MAX) continue
            // The streak that stood before the gap: its kept days, through any grace days.
            var lost = 0
            while (status.days[day] == Day.KEPT || status.days[day] == Day.GRACED) {
                if (status.days[day] == Day.KEPT) lost++
                day = day.minusDays(1)
            }
            if (lost < MEND_LOST_MIN) continue
            val todayFull = full(today)
            return Mend(lost, gap.reversed(), before.size + if (todayFull) 1 else 0, todayFull)
        }
        return null
    }

    /** Whether [date] was kept in full: every session switched on, read to the end. */
    fun full(date: LocalDate, settings: AppSettings, history: Set<String>): Boolean {
        val sessions = SessionType.entries.filter { settings.schedule(it).enabled }
        return sessions.isNotEmpty() && sessions.all { Streaks.isDone(history, date, it) }
    }

    private fun prefs(context: Context) = context.getSharedPreferences("habit", Context.MODE_PRIVATE)

    fun mended(context: Context): Set<LocalDate> =
        prefs(context).getStringSet("mended", emptySet())!!.mapNotNull { runCatching { LocalDate.parse(it) }.getOrNull() }.toSet()

    /**
     * The status with its mends: a mend just completed is kept (once in [MEND_EVERY_DAYS]) and
     * counted at once. [compute] works the status out for a set of mended days.
     */
    fun withMends(context: Context, today: LocalDate, full: (LocalDate) -> Boolean, compute: (Set<LocalDate>) -> Status): Pair<Status, Mend?> {
        val mended = mended(context)
        val status = compute(mended)
        val offer = mend(status, today, full)?.takeIf { canMend(context, today) } ?: return status to null
        if (!offer.complete) return status to offer
        prefs(context).edit()
            .putStringSet("mended", (mended + offer.gap).map { it.toString() }.toSet())
            .putString("mended_on", today.toString())
            .apply()
        return compute(mended + offer.gap) to null
    }

    /** Whether a mend can be offered: one in [MEND_EVERY_DAYS] days. */
    fun canMend(context: Context, today: LocalDate): Boolean =
        prefs(context).getString("mended_on", null)?.let { LocalDate.parse(it).plusDays(MEND_EVERY_DAYS).isAfter(today) } != true

    /** The status as it stands, read from the stores. */
    fun of(context: Context, today: LocalDate = LocalDate.now()): Status {
        val settings = SettingsStore.get(context).current
        val state = SessionState.get(context)
        val quran = QuranStore.get(context)
        val history = state.historyFlow.value
        val partial = state.partialFlow.value
        val log = quran.log.value
        val goal = quran.goal.value.takeIf { quran.goalChosen }
        val closed = SessionType.entries.associateWith { closedNow(settings, it) }
        val keptOn = { d: LocalDate -> kept(d, today, settings, history, log, goal, partial) { closed.getValue(it) } }
        // The first day counts only if it was kept: installed in the evening, it can't break a streak.
        val first = state.firstSeen()
        val since = if (keptOn(first)) first else first.plusDays(1)
        return withMends(context, today, { full(it, settings, history) }) { mended -> status(minOf(since, today), today, mended, keptOn) }.first
    }
}
