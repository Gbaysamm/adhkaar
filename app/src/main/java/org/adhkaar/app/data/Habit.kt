package org.adhkaar.app.data

import android.content.Context
import org.adhkaar.app.data.quran.GoalMath
import org.adhkaar.app.data.quran.QuranStore
import org.adhkaar.app.data.quran.ReadingGoal
import java.time.LocalDate

/**
 * The habit, day by day. A day is kept when its adhkaar were read (morning and evening, those
 * switched on) and, while a Qur'an goal the user chose is running, some Qur'an was read; today,
 * today's share of it.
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
    fun status(since: LocalDate, today: LocalDate, kept: (LocalDate) -> Boolean): Status {
        val days = LinkedHashMap<LocalDate, Day>()
        var streak = 0
        var best = 0
        var graces = 0
        var keptRun = 0
        var missed = 0
        var day = maxOf(since, today.minusDays(400))
        while (day.isBefore(today)) {
            if (kept(day)) {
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
     * Whether [date] was kept: the adhkaar switched on that were read, and the Qur'an when a goal
     * the user chose runs that day (some reading on a past day; today, today's share).
     */
    fun kept(
        date: LocalDate,
        today: LocalDate,
        settings: AppSettings,
        history: Set<String>,
        quranLog: Set<String>,
        goal: ReadingGoal?,
    ): Boolean {
        val sessions = SessionType.entries.filter { settings.schedule(it).enabled }
        if (sessions.isEmpty() && goal == null) return false
        if (!sessions.all { Streaks.isDone(history, date, it) }) return false
        if (goal == null || date.isBefore(goal.start) || (goal.end != null && date.isAfter(goal.end))) return true
        return if (date == today) {
            val status = GoalMath.status(goal, quranLog, today)
            status.complete || status.share == 0 || status.todayLeft == 0
        } else {
            quranLog.any { it.startsWith("$date|") }
        }
    }

    /** The status as it stands, read from the stores. */
    fun of(context: Context, today: LocalDate = LocalDate.now()): Status {
        val settings = SettingsStore.get(context).current
        val state = SessionState.get(context)
        val quran = QuranStore.get(context)
        val history = state.historyFlow.value
        val log = quran.log.value
        val goal = quran.goal.value.takeIf { quran.goalChosen }
        // The first day counts only if it was kept: installed in the evening, it can't break a streak.
        val first = state.firstSeen()
        val since = if (kept(first, today, settings, history, log, goal)) first else first.plusDays(1)
        return status(minOf(since, today), today) { kept(it, today, settings, history, log, goal) }
    }
}
