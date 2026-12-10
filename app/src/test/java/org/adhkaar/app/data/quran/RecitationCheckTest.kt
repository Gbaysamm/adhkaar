package org.adhkaar.app.data.quran

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RecitationCheckTest {
    // Al-Ikhlas 1 and al-Fatihah 1–2 as the mushaf writes them.
    private val ikhlas = "قُلۡ هُوَ ٱللَّهُ أَحَدٌ".split(" ")
    private val fatihah = "بِسۡمِ ٱللَّهِ ٱلرَّحۡمَٰنِ ٱلرَّحِيمِ".split(" ")

    @Test
    fun plainSpellingMatchesTheMushaf() {
        assertEquals(setOf(0, 1, 2, 3), RecitationCheck.matched(ikhlas, "قل هو الله احد"))
        assertEquals(setOf(0, 1, 2, 3), RecitationCheck.matched(fatihah, "بسم الله الرحمن الرحيم"))
        assertTrue(RecitationCheck.close(RecitationCheck.skeleton("ٱلصَّلَوٰةَ"), RecitationCheck.skeleton("الصلاة")))
    }

    @Test
    fun aMissedWordStaysUnmatchedAndOrderHolds() {
        // "الله" not heard.
        assertEquals(setOf(0, 1, 3), RecitationCheck.matched(ikhlas, "قل هو احد"))
        // Said out of order: a word too far ahead is passed over, then the order goes on.
        assertEquals(setOf(0), RecitationCheck.matched(ikhlas, "احد قل"))
        // Halfway through.
        assertEquals(setOf(0, 1), RecitationCheck.matched(ikhlas, "قل هو"))
    }

    @Test
    fun anotherWordIsNotTakenForIt() {
        assertFalse(RecitationCheck.close(RecitationCheck.skeleton("ٱلرَّحِيمِ"), RecitationCheck.skeleton("العظيم")))
        assertEquals(emptySet<Int>(), RecitationCheck.matched(ikhlas, "سبحان ربي"))
    }
}
