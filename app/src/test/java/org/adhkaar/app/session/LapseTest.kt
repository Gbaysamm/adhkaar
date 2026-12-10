package org.adhkaar.app.session

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LapseTest {
    @Test
    fun speaksFromTheSecondDayThenWeekly() {
        assertNull(HabitNudges.lapse(0, null))
        assertNull(HabitNudges.lapse(1, null))
        assertEquals(HabitNudges.Lapse.Habit(2), HabitNudges.lapse(2, null))
        assertEquals(HabitNudges.Lapse.Habit(3), HabitNudges.lapse(3, null))
        assertNull(HabitNudges.lapse(4, null))
        assertEquals(HabitNudges.Lapse.Habit(7), HabitNudges.lapse(7, null))
        assertNull(HabitNudges.lapse(10, null))
        assertEquals(HabitNudges.Lapse.Habit(14), HabitNudges.lapse(14, null))
    }

    @Test
    fun theQuranGoalSpeaksWhenTheAdhkaarAreKept() {
        assertEquals(HabitNudges.Lapse.Quran(2), HabitNudges.lapse(0, 2))
        assertNull(HabitNudges.lapse(0, 1))
        // Nothing done at all: the habit's word, not the goal's.
        assertEquals(HabitNudges.Lapse.Habit(3), HabitNudges.lapse(3, 3))
    }

    private fun ctx(goalToo: Boolean = false, held: Int = 0, ended: Int = 0, turn: Int = 0) =
        HabitNudges.LapseContext(goalToo, held, ended, turn)

    private fun title(w: HabitNudges.Words) = when (val t = w.title) {
        is HabitNudges.Words.Text.Plain -> t.res
        is HabitNudges.Words.Text.Count -> t.res
        is HabitNudges.Words.Text.Plural -> t.res
    }

    private fun text(w: HabitNudges.Words) = when (val t = w.text) {
        is HabitNudges.Words.Text.Plain -> t.res
        is HabitNudges.Words.Text.Count -> t.res
        is HabitNudges.Words.Text.Plural -> t.res
    }

    @Test
    fun theWordsFollowTheDaysTheStreakAndWhatSlipped() {
        val two = HabitNudges.Lapse.Habit(2)
        // A grace day holding the streak is said first.
        assertEquals(org.adhkaar.app.R.plurals.lapse_grace_title, title(HabitNudges.words(two, ctx(held = 12))))
        // A streak just lost is named.
        assertEquals(org.adhkaar.app.R.plurals.lapse_ended_title, title(HabitNudges.words(two, ctx(ended = 9))))
        // The Qur'an is spoken of only when its goal slipped too.
        assertEquals(org.adhkaar.app.R.string.lapse_two_text_goal, text(HabitNudges.words(two, ctx(goalToo = true))))
        assertEquals(org.adhkaar.app.R.string.lapse_two_text, text(HabitNudges.words(two, ctx())))
        // Days with two wordings turn between them.
        val five = HabitNudges.Lapse.Habit(5)
        val a = text(HabitNudges.words(five, ctx(turn = 0)))
        val b = text(HabitNudges.words(five, ctx(turn = 1)))
        assert(a != b)
        assertEquals(org.adhkaar.app.R.string.lapse_week_title, title(HabitNudges.words(HabitNudges.Lapse.Habit(7), ctx())))
        assertEquals(org.adhkaar.app.R.string.lapse_month_text, text(HabitNudges.words(HabitNudges.Lapse.Habit(35), ctx())))
        assertEquals(org.adhkaar.app.R.string.lapse_quran_two_title, title(HabitNudges.words(HabitNudges.Lapse.Quran(2), ctx())))
    }
}
