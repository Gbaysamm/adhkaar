package org.adhkaar.app.data.quran

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class GoalMathTest {
    private val d1 = LocalDate.of(2026, 12, 1)

    private fun log(vararg entries: Pair<LocalDate, Int>) = entries.map { "${it.first}|${it.second}" }.toSet()

    @Test
    fun dailyCountsTodayOnly() {
        val goal = ReadingGoal.daily(3, d1)
        val st = GoalMath.status(goal, log(d1 to 1, d1.plusDays(1) to 2, d1.plusDays(1) to 3), d1.plusDays(1))
        assertEquals(2, st.today)
        assertEquals(3, st.share)
        assertEquals(1, st.todayLeft)
        assertFalse(st.complete)
        assertNull(st.daysLeft)
    }

    @Test
    fun juzShareIsWhatsLeftOverDaysLeft() {
        // 1 juz = 20 pages over 10 days: 2 a day.
        val goal = ReadingGoal(GoalKind.JUZ, 1, d1, d1.plusDays(9), GoalSpan.DATE)
        assertEquals(2, GoalMath.status(goal, emptySet(), d1).share)
        // Read 8 on the first day; on day 2, 12 left over 9 days: 2 (rounded up).
        val st = GoalMath.status(goal, (1..8).map { "$d1|$it" }.toSet(), d1.plusDays(1))
        assertEquals(8, st.done)
        assertEquals(2, st.share)
        assertEquals(9, st.daysLeft)
    }

    @Test
    fun todaysReadingDoesNotShrinkTodaysShare() {
        val goal = ReadingGoal(GoalKind.JUZ, 1, d1, d1.plusDays(9), GoalSpan.DATE)
        val st = GoalMath.status(goal, log(d1 to 1, d1 to 2), d1)
        assertEquals(2, st.share)
        assertEquals(2, st.today)
        assertEquals(0, st.todayLeft)
    }

    @Test
    fun readingBeforeTheStartDoesNotCount() {
        val goal = ReadingGoal(GoalKind.JUZ, 1, d1, d1.plusDays(9), GoalSpan.DATE)
        assertEquals(0, GoalMath.status(goal, log(d1.minusDays(1) to 5), d1).done)
    }

    @Test
    fun aGoalThatHasntBegunSaysWhen() {
        val goal = ReadingGoal(GoalKind.KHATM, 1, d1.plusDays(10), d1.plusDays(39), GoalSpan.RAMADAN)
        val st = GoalMath.status(goal, emptySet(), d1)
        assertEquals(10, st.startsIn)
        assertEquals(0, st.share)
    }

    @Test
    fun surahPagesCountOnceAndOnlyTheirs() {
        val goal = ReadingGoal(GoalKind.PORTIONS, 1, d1, d1.plusDays(1), GoalSpan.DATE, listOf(67), listOf(562..564))
        assertEquals(3, goal.total)
        val st = GoalMath.status(goal, log(d1 to 562, d1.plusDays(1) to 562, d1.plusDays(1) to 563, d1 to 1), d1.plusDays(1))
        assertEquals(2, st.done)
        assertEquals(1, st.today)
        assertFalse(st.complete)
    }

    @Test
    fun completeAndOverdue() {
        val goal = ReadingGoal(GoalKind.JUZ, 1, d1, d1.plusDays(1), GoalSpan.DATE)
        val all = (1..20).map { "$d1|$it" }.toSet()
        assertTrue(GoalMath.status(goal, all, d1).complete)
        val late = GoalMath.status(goal, log(d1 to 1), d1.plusDays(5))
        assertTrue(late.overdue)
        assertEquals(0, late.daysLeft)
    }

    @Test
    fun encodesAndDecodes() {
        val goal = ReadingGoal(GoalKind.PORTIONS, 2, d1, d1.plusDays(6), GoalSpan.WEEK, listOf(18, 67), listOf(293..304, 562..564), listOf(30), listOf(59))
        assertEquals(goal, ReadingGoal.decode(goal.encode()))
        val daily = ReadingGoal.daily(4, d1)
        assertEquals(daily, ReadingGoal.decode(daily.encode()))
        val record = GoalRecord(goal, false, 7, d1.plusDays(3))
        assertEquals(record, GoalRecord.decode(record.encode()))
    }

    @Test
    fun ramadanIsFoundAheadOrFromWithin() {
        // A made-up calendar: Ramadan from 10 to 39 days after d1.
        val first = d1.plusDays(10)
        val last = d1.plusDays(39)
        val month = { d: LocalDate -> if (d in first..last) 9 else 8 }
        assertEquals(first..last, GoalMath.ramadan(d1, month))
        assertEquals(first..last, GoalMath.ramadan(d1.plusDays(20), month))
    }

    @Test
    fun paceRoundsUp() {
        assertEquals(21, GoalMath.pace(604, d1, d1.plusDays(29)))
        assertEquals(30, GoalMath.days(d1, d1.plusDays(29)))
    }
}
