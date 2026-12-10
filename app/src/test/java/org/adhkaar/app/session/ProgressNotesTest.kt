package org.adhkaar.app.session

import org.adhkaar.app.data.quran.GoalKind
import org.adhkaar.app.data.quran.GoalMath
import org.adhkaar.app.data.quran.ReadingGoal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class ProgressNotesTest {
    private val start = LocalDate.of(2027, 1, 1)
    private val goal = ReadingGoal(GoalKind.PAGES, 20, start, end = start.plusDays(9))

    private fun log(pages: Int) = (1..pages).map { "$start|$it" }.toSet()

    private fun note(goal: ReadingGoal, pages: Int, today: LocalDate = start) =
        ProgressNotes.goalNote(goal, GoalMath.status(goal, log(pages), today))

    @Test
    fun aGoalSpeaksAtHalfAndWhenDone() {
        assertNull(note(goal, 9))
        assertEquals(ProgressNotes.GoalNote.HALF, note(goal, 10))
        assertEquals(ProgressNotes.GoalNote.HALF, note(goal, 19))
        assertEquals(ProgressNotes.GoalNote.DONE, note(goal, 20))
    }

    @Test
    fun aDailyHabitATinyGoalAndOneNotBegunSayNothing() {
        assertNull(note(ReadingGoal.daily(2, start), 2))
        assertNull(note(ReadingGoal(GoalKind.PAGES, 3, start, end = start.plusDays(2)), 2))
        assertNull(note(ReadingGoal(GoalKind.PAGES, 20, start.plusDays(5), end = start.plusDays(9)), 15))
    }
}
