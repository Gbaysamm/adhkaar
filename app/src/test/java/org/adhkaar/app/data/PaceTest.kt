package org.adhkaar.app.data

import org.adhkaar.app.data.Pace.Outcome
import org.junit.Assert.assertEquals
import org.junit.Test

class PaceTest {
    private val total = 25
    private val floor = 6

    private fun run(start: Pace.State, vararg outcomes: Outcome) = outcomes.fold(start) { s, o -> Pace.step(s, o, total, floor) }

    @Test
    fun keptSetsGrowFasterWithConsistency() {
        val s = run(Pace.State(6), Outcome.Full(), Outcome.Full(), Outcome.Full())
        // +1, +1, then +2 on the third in a row.
        assertEquals(10, s.size)
        // Reading past the set counts: 4 extra beat the usual +1.
        assertEquals(14, run(Pace.State(10), Outcome.Full(extra = 4)).size)
        // Growing past the end is the complete adhkaar.
        assertEquals(Pace.ALL, run(Pace.State(24), Outcome.Full()).size)
    }

    @Test
    fun twoSlipsInARowMakeItLighterNeverBelowTheEssentials() {
        // One slip changes nothing.
        assertEquals(Pace.ALL, run(Pace.State(), Outcome.Part(0)).size)
        // Two missed: half of the complete set.
        assertEquals(13, run(Pace.State(), Outcome.Part(0), Outcome.Part(0)).size)
        // Two read in part: what was managed plus one, if more than half.
        assertEquals(21, run(Pace.State(), Outcome.Part(20), Outcome.Part(20)).size)
        // Slipping on: lighter again, down to the essentials.
        assertEquals(floor, run(Pace.State(), *Array(10) { Outcome.Part(0) }).size)
        // A kept set in between resets the slips.
        assertEquals(Pace.ALL, run(Pace.State(), Outcome.Part(0), Outcome.Full(), Outcome.Part(0)).size)
    }

    @Test
    fun theSetIsTheMostImportantInTheirUsualOrder() {
        val ids = listOf("adada_khalqihi", "ayat_al_kursi", "tahlil_100", "al_ikhlas", "hasbiyallah")
        assertEquals(listOf("ayat_al_kursi", "al_ikhlas", "hasbiyallah"), Pace.select(ids, { it }, 3))
        assertEquals(ids, Pace.select(ids, { it }, Pace.ALL))
    }

    @Test
    fun yourOwnEssentialsComeFirstAndAlwaysStay() {
        val ids = listOf("adada_khalqihi", "ayat_al_kursi", "tahlil_100", "al_ikhlas", "hasbiyallah")
        // Chosen: the hundred tahlil and adada khalqihi. They lead, in their usual order.
        val mine = setOf("tahlil_100", "adada_khalqihi")
        assertEquals(listOf("adada_khalqihi", "ayat_al_kursi", "tahlil_100"), Pace.select(ids, { it }, 3, essentials = mine))
        // A set smaller than the essentials still holds them all.
        assertEquals(listOf("adada_khalqihi", "tahlil_100"), Pace.select(ids, { it }, 1, essentials = mine))
        // Hard ones wait, but never an essential.
        assertEquals(listOf("adada_khalqihi", "ayat_al_kursi", "tahlil_100"), Pace.select(ids, { it }, 3, later = setOf("tahlil_100"), essentials = mine))
        // The floor counts the chosen ones (three at least).
        assertEquals(3, Pace.floor(ids, mine))
        assertEquals(4, Pace.floor(ids, setOf("adada_khalqihi", "ayat_al_kursi", "tahlil_100", "al_ikhlas")))
    }
}
