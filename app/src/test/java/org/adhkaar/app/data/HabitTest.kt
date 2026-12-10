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

    /** One good thing keeps a day: a session in full, a session in part once its time ended, or some Qur'an. */
    @Test
    fun oneGoodThingKeepsTheDay() {
        val settings = org.adhkaar.app.schedule.testSettings()
        val day = today.minusDays(1)
        val morning = Streaks.key(day, SessionType.MORNING)
        val evening = Streaks.key(today, SessionType.EVENING)
        // The evening alone, in full.
        assertTrue(Habit.kept(day, today, settings, setOf(Streaks.key(day, SessionType.EVENING)), emptySet(), null))
        // Nothing at all.
        assertFalse(Habit.kept(day, today, settings, emptySet(), emptySet(), null))
        // A morning read in part, on a past day.
        assertTrue(Habit.kept(day, today, settings, emptySet(), emptySet(), null, partial = setOf(morning)))
        // Today's evening in part: only once its time has ended.
        assertFalse(Habit.kept(today, today, settings, emptySet(), emptySet(), null, partial = setOf(evening)) { false })
        assertTrue(Habit.kept(today, today, settings, emptySet(), emptySet(), null, partial = setOf(evening)) { true })
        // Some Qur'an while a goal runs, even short of the day's share; none without a goal.
        val goal = org.adhkaar.app.data.quran.ReadingGoal(org.adhkaar.app.data.quran.GoalKind.entries.first(), 3, today.minusDays(10))
        val log = setOf("$day|12")
        assertTrue(Habit.kept(day, today, settings, emptySet(), log, goal))
        assertFalse(Habit.kept(day, today, settings, emptySet(), log, null))
    }

    /** [pattern] from oldest to today; F days were kept in full. */
    private fun mendOf(pattern: String, full: String = pattern): Habit.Mend? {
        val since = today.minusDays((pattern.length - 1).toLong())
        val at = { d: LocalDate -> (d.toEpochDay() - since.toEpochDay()).toInt() }
        val s = Habit.status(since, today) { d -> pattern[at(d)] == 'K' }
        return Habit.mend(s, today) { d -> at(d) in full.indices && full[at(d)] == 'F' }
    }

    @Test
    fun aBrokenStreakCanBeMendedByTwoFullDays() {
        // Five kept, two empty, today not yet kept: the mend is open, nothing done yet.
        val open = mendOf("KKKKKxxx")
        assertEquals(5, open!!.lost)
        assertEquals(2, open.gap.size)
        assertEquals(0, open.doneDays)
        // Yesterday and today kept in full: complete.
        val done = mendOf("KKKKKxxKK", "KKKKKxxFF")
        assertTrue(done!!.complete)
        // Kept, but not in full, doesn't mend.
        assertEquals(0, mendOf("KKKKKxxK", "KKKKKxxK")!!.doneDays)
        // Too short a streak, or too long a gap: nothing to mend.
        assertEquals(null, mendOf("KKxxx"))
        assertEquals(null, mendOf("KKKKKxxxxx"))
        // Mended days carry the streak on: 5 + 2 kept after.
        val since = today.minusDays(8)
        val gap = setOf(since.plusDays(5), since.plusDays(6))
        val mended = Habit.status(since, today, gap) { d -> "KKKKKxxKK"[(d.toEpochDay() - since.toEpochDay()).toInt()] == 'K' }
        assertEquals(7, mended.streak)
    }
}
