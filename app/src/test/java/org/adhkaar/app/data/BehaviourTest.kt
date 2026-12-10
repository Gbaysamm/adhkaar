package org.adhkaar.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class BehaviourTest {
    private val today = LocalDate.of(2026, 12, 20)
    private val m = SessionType.MORNING

    private fun rec(daysAgo: Long, reminder: Int? = 360, start: Int? = null, done: Int = 5, end: Int? = 400, breaks: Int = 0,
                    stopped: String? = null, skipped: Set<String> = emptySet()) =
        SessionRecord(today.minusDays(daysAgo), m, true, reminder, start, end, breaks, done, 10, stopped, skipped)

    @Test
    fun aRecordSurvivesItsOwnEncoding() {
        val r = rec(1, start = 380, stopped = "x", skipped = setOf("a", "b")).copy(feel = Feel.HEAVY)
        assertEquals(r, SessionRecord.decode(r.encode()))
    }

    @Test
    fun hardOnlyWhenItRepeats() {
        val records = listOf(
            rec(1, end = null, stopped = "hasbiyallah"), rec(2, end = null, stopped = "hasbiyallah"),
            rec(3, skipped = setOf("hasbiyallah")), rec(4, end = null, stopped = "tahlil_100"),
            rec(30, end = null, stopped = "tahlil_100"), rec(31, end = null, stopped = "tahlil_100"),
        )
        // Three different days within two weeks; the old ones don't count.
        assertEquals(setOf("hasbiyallah"), Behaviour.hard(records, today))
        // A finished session's last place isn't a stop.
        assertTrue(Behaviour.hard(listOf(rec(1, stopped = "a"), rec(2, stopped = "a"), rec(3, stopped = "a")), today).isEmpty())
    }

    @Test
    fun theReminderMovesOnlyForASteadyGap() {
        // Read about 40 minutes after the ring, five times out of six.
        val late = listOf(400, 395, 405, 410, 398, 365).mapIndexed { i, s -> rec(i + 1L, start = s) }
        assertEquals(40, Behaviour.reminderShift(late, m))
        // Too few, or too close to the ring: leave it.
        assertNull(Behaviour.reminderShift(late.take(4), m))
        assertNull(Behaviour.reminderShift(listOf(370, 375, 380, 365, 372).mapIndexed { i, s -> rec(i + 1L, start = s) }, m))
        // Read before the ring.
        assertEquals(-45, Behaviour.reminderShift(listOf(315, 310, 320, 312, 318).mapIndexed { i, s -> rec(i + 1L, start = s) }, m))
    }

    @Test
    fun pausesCountWhenMostRecentHadThem() {
        assertTrue(Behaviour.pausesOften(listOf(rec(1, breaks = 1), rec(2, breaks = 2), rec(3, breaks = 1), rec(4), rec(5)), m))
        assertFalse(Behaviour.pausesOften(listOf(rec(1, breaks = 1), rec(2), rec(3), rec(4, breaks = 1), rec(5)), m))
    }

    @Test
    fun hardOnesWaitUnlessEssential() {
        val ids = listOf("ayat_al_kursi", "al_ikhlas", "hasbiyallah", "raditu_billahi")
        // hasbiyallah is hard: raditu takes its place in a set of three.
        assertEquals(listOf("ayat_al_kursi", "al_ikhlas", "raditu_billahi"), Pace.select(ids, { it }, 3, setOf("hasbiyallah")))
        // An essential stays, hard or not.
        assertEquals(listOf("ayat_al_kursi", "al_ikhlas", "hasbiyallah"), Pace.select(ids, { it }, 3, setOf("al_ikhlas")))
    }

    @Test
    fun aWeekOfAnswersAndMissesMakesAVerdict() {
        val easy = (1L..5L).map { rec(it).copy(feel = Feel.EASY) }
        assertEquals(Behaviour.Verdict.MORE, Behaviour.verdict(easy, m, today) { true })
        // Four answers aren't enough.
        assertNull(Behaviour.verdict(easy.take(4), m, today) { true })
        // Two "too much", two left halfway, one missed (no record): lighter.
        val heavy = listOf(rec(1).copy(feel = Feel.HEAVY), rec(2).copy(feel = Feel.HEAVY), rec(3, end = null), rec(4, end = null), rec(6))
        val finished = setOf(today.minusDays(6))
        assertEquals(Behaviour.Verdict.LIGHTER, Behaviour.verdict(heavy, m, today) { it in finished })
        // Mixed: nothing.
        val mixed = listOf(Feel.EASY, Feel.HEAVY, Feel.RIGHT, Feel.EASY, Feel.HEAVY).mapIndexed { i, f -> rec(i + 1L).copy(feel = f) }
        assertNull(Behaviour.verdict(mixed, m, today) { true })
    }
}
