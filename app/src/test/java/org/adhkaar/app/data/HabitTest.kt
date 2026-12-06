package org.adhkaar.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class HabitTest {
    private val today = LocalDate.of(2026, 12, 20)

    /** [pattern] from oldest to today: K kept, x missed. */
    private fun status(pattern: String): Habit.Status {
        val since = today.minusDays((pattern.length - 1).toLong())
        return Habit.status(since, today) { d -> pattern[(d.toEpochDay() - since.toEpochDay()).toInt()] == 'K' }
    }

    @Test
    fun keptDaysRunAndTodayCountsOnceKept() {
        assertEquals(3, status("xKKK").streak)
        // Today not kept yet: the streak still stands on yesterday.
        val waiting = status("xKKKx")
        assertEquals(3, waiting.streak)
        assertFalse(waiting.keptToday)
        assertEquals(0, waiting.missedInARow)
    }

    @Test
    fun sevenKeptEarnAGraceThatCoversOneMiss() {
        val s = status("KKKKKKKxKKK")
        assertEquals(10, s.streak)
        assertEquals(0, s.graces)
        assertEquals(Habit.Day.GRACED, s.days[today.minusDays(3)])
    }

    @Test
    fun withoutGraceAMissBreaksIt() {
        val s = status("KKKKKxKK")
        assertEquals(2, s.streak)
        assertEquals(5, s.best)
    }

    @Test
    fun twoMissesOnOneGraceBreakIt() {
        val s = status("KKKKKKKxxK")
        assertEquals(1, s.streak)
        assertEquals(7, s.best)
    }

    @Test
    fun gracesAreCapped() {
        assertEquals(Habit.GRACE_MAX, status("K".repeat(30)).graces)
    }

    @Test
    fun missedInARowCountsUncoveredDaysUpToYesterday() {
        val s = status("KKKxxxx")
        assertEquals(3, s.missedInARow)
        assertTrue(s.streak == 0)
    }
}
