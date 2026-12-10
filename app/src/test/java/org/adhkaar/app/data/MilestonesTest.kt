package org.adhkaar.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MilestonesTest {
    private fun streak(n: Int) = Milestones.Moment(Milestones.Kind.STREAK, n)
    private fun pages(n: Int) = Milestones.Moment(Milestones.Kind.PAGES, n)

    @Test
    fun aStreakIsCelebratedWhenFresh() {
        assertEquals(streak(7), Milestones.due(7, 0, emptySet()))
        // Opened a day or two late, still shown.
        assertEquals(streak(7), Milestones.due(9, 0, emptySet()))
        // Too late: a streak of 45 doesn't bring back the 40.
        assertNull(Milestones.due(45, 0, emptySet()))
        // Not every road mark is a moment.
        assertNull(Milestones.due(14, 0, emptySet()))
        // Seen once, never again.
        assertNull(Milestones.due(7, 0, setOf(streak(7).id)))
        // Years past the first.
        assertEquals(streak(730), Milestones.due(730, 0, emptySet()))
    }

    @Test
    fun pagesAreCelebratedOnceEach() {
        assertEquals(pages(100), Milestones.due(0, 130, emptySet()))
        assertNull(Milestones.due(0, 130, setOf(pages(100).id)))
        assertEquals(pages(604), Milestones.due(0, 604, emptySet()))
        assertNull(Milestones.due(0, 49, emptySet()))
    }

    @Test
    fun theStreakComesFirstAndBaselineSkipsThePast() {
        assertEquals(streak(30), Milestones.due(30, 200, emptySet()))
        val passed = Milestones.passed(45, 230)
        assertNull(Milestones.due(45, 230, passed))
        assertEquals(pages(300), Milestones.due(45, 310, passed))
    }

    @Test
    fun theRoad() {
        assertEquals(7, Milestones.next(3))
        assertEquals(40, Milestones.next(30))
        assertEquals(730, Milestones.next(400))
        assertEquals(40, Milestones.previous(45))
        assertEquals(0, Milestones.previous(2))
    }

    @Test
    fun pagesReadCountsEachPageOnce() {
        assertEquals(2, Milestones.pagesRead(setOf("2026-01-01|5", "2026-01-02|5", "2026-01-02|6")))
    }
}
