package org.adhkaar.app.data.quran

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class QuranInsightsTest {
    private val today = LocalDate.of(2026, 12, 5)
    private fun log(vararg days: Pair<Long, Int>) = days.flatMap { (ago, pages) -> (1..pages).map { "${today.minusDays(ago)}|${ago * 10 + it}" } }.toSet()

    @Test
    fun streakCountsBackFromTodayOrYesterday() {
        assertEquals(3, QuranInsights.streak(log(0L to 1, 1L to 2, 2L to 1, 4L to 1), today))
        // Today not read yet: yesterday's run still stands.
        assertEquals(2, QuranInsights.streak(log(1L to 2, 2L to 1), today))
        assertEquals(0, QuranInsights.streak(log(2L to 1), today))
    }

    @Test
    fun bestRun() {
        assertEquals(3, QuranInsights.best(log(0L to 1, 5L to 1, 6L to 1, 7L to 1)))
    }

    @Test
    fun monthAndLastDays() {
        val l = log(0L to 2, 1L to 3, 10L to 1)
        assertEquals(5, QuranInsights.pagesIn(l, YearMonth.of(2026, 12)))
        assertEquals(2, QuranInsights.daysIn(l, YearMonth.of(2026, 12)))
        assertEquals(listOf(0, 3, 2), QuranInsights.lastDays(l, today, 3))
    }
}
