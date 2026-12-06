package org.adhkaar.app.data

import org.adhkaar.app.data.quran.GoalKind
import org.adhkaar.app.data.quran.GoalMath
import org.adhkaar.app.data.quran.ReadingGoal
import org.adhkaar.app.session.HabitNudges
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.ZonedDateTime

class HabitNudgesTest {
    private val until = ZonedDateTime.parse("2026-12-05T19:50:00+01:00")

    @Test
    fun quietWhenDoneReadingOrOverTheDailyCap() {
        assertNull(HabitNudges.decide(SessionType.EVENING, done = true, reading = false, sentToday = 0, streak = 5, keptToday = false, until = until))
        assertNull(HabitNudges.decide(SessionType.EVENING, done = false, reading = true, sentToday = 0, streak = 5, keptToday = false, until = until))
        assertNull(HabitNudges.decide(SessionType.EVENING, done = false, reading = false, sentToday = HabitNudges.DAILY_MAX, streak = 5, keptToday = false, until = until))
    }

    @Test
    fun mentionsTheStreakOnlyWhenItRestsOnToday() {
        val atRisk = HabitNudges.decide(SessionType.EVENING, false, false, 0, streak = 12, keptToday = false, until = until) as HabitNudges.Nudge.StillOpen
        assertEquals(12, atRisk.streak)
        val noStreak = HabitNudges.decide(SessionType.MORNING, false, false, 0, streak = 0, keptToday = false, until = until) as HabitNudges.Nudge.StillOpen
        assertEquals(0, noStreak.streak)
    }

    @Test
    fun behindAnEvenPace() {
        val start = LocalDate.of(2026, 12, 1)
        // 30 pages over 10 days: 3 a day. By the 5th, four days gone: 12 expected.
        val goal = ReadingGoal(GoalKind.PAGES, 30, start, start.plusDays(9))
        val log = (1..5).map { "$start|$it" }.toSet()
        assertEquals(7, GoalMath.behind(goal, log, start.plusDays(4)))
        assertEquals(0, GoalMath.behind(goal, (1..12).map { "$start|$it" }.toSet(), start.plusDays(4)))
        assertEquals(0, GoalMath.behind(ReadingGoal.daily(3, start), emptySet(), start.plusDays(4)))
    }
}
