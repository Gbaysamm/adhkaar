package org.adhkaar.app.data.quran

import java.time.LocalDate
import java.time.YearMonth

/**
 * Figures about reading, from QuranStore's log ("date|page" for each page read on a day). A day
 * with at least one page read is a reading day. Pure, so it can be unit tested.
 */
object QuranInsights {
    private fun days(log: Set<String>): Map<LocalDate, Int> =
        log.mapNotNull { e -> runCatching { LocalDate.parse(e.substringBefore('|')) }.getOrNull() }
            .groupingBy { it }.eachCount()

    /** Reading days in a row up to today; today not read yet doesn't break it until the day is over. */
    fun streak(log: Set<String>, today: LocalDate): Int {
        val read = days(log).keys
        var day = if (today in read) today else today.minusDays(1)
        var n = 0
        while (day in read) {
            n++
            day = day.minusDays(1)
        }
        return n
    }

    fun best(log: Set<String>): Int {
        val read = days(log).keys.sorted()
        var best = 0
        var run = 0
        var prev: LocalDate? = null
        for (d in read) {
            run = if (prev != null && d == prev.plusDays(1)) run + 1 else 1
            best = maxOf(best, run)
            prev = d
        }
        return best
    }

    fun pagesIn(log: Set<String>, month: YearMonth): Int = days(log).filterKeys { YearMonth.from(it) == month }.values.sum()

    fun daysIn(log: Set<String>, month: YearMonth): Int = days(log).keys.count { YearMonth.from(it) == month }

    /** Pages read on each of the last [n] days, oldest first, today last. */
    fun lastDays(log: Set<String>, today: LocalDate, n: Int): List<Int> {
        val byDay = days(log)
        return (n - 1 downTo 0).map { byDay[today.minusDays(it.toLong())] ?: 0 }
    }
}
