package org.adhkaar.app.ui.quran

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class KashidaTest {
    private fun plain(s: String) = s.replace(Kashida.TATWEEL.toString(), "")

    @Test
    fun `the name of Allah is never drawn out`() {
        assertNull(Kashida.slot("ٱللَّهِ"))
        assertNull(Kashida.slot("لِلَّهِ"))
        assertNull(Kashida.slot("ٱللَّهُمَّ"))
    }

    @Test
    fun `lam-alif stays one letter`() {
        // "لَا" has no other place to go.
        assertNull(Kashida.slot("لَا"))
        assertNull(Kashida.slot("ٱلْأَرْضِ"))
        // "فَلَا" is drawn out before the lam, never between the lam and its alif.
        val word = "فَلَا"
        assertEquals('ل', word[Kashida.slot(word)!!.at])
    }

    @Test
    fun `never into an alif, never a two-letter word`() {
        assertNull(Kashida.slot("كَانَ"))
        assertNull(Kashida.slot("بِٱلْمَعْرُوفِ")?.takeIf { "بِٱلْمَعْرُوفِ"[it.at] == 'ٱ' })
        assertNull(Kashida.slot("مَا"))
        assertNull(Kashida.slot("إِلَىٰ"))
        assertNull(Kashida.slot("لَهُۥ"))
        val word = "رَحِيمًا"
        assertTrue(word[Kashida.slot(word)!!.at] !in "اأإآٱ")
    }

    @Test
    fun `an existing tatweel is drawn out first`() {
        val word = "يَـٰٓأَيُّهَا"
        val slot = Kashida.slot(word)!!
        assertEquals(0, slot.rank)
        assertEquals(Kashida.TATWEEL, word[slot.at])
    }

    @Test
    fun `seen and sad are drawn long before other letters`() {
        assertEquals(1, Kashida.slot("ٱلصَّٰلِحَٰتِ")!!.rank)
        assertEquals(1, Kashida.slot("يَسْتَهْزِئُ")!!.rank)
    }

    @Test
    fun `only tatweel is added, and never more than asked`() {
        val words = listOf("فَسَيَكْفِيكَهُمُ", "ٱللَّهُ", "وَهُوَ", "ٱلسَّمِيعُ", "ٱلْعَلِيمُ", "١٣٧")
        val out = Kashida.elongate(words, short = 10.3f, unit = 1f, longest = 4f)
        assertEquals(words, out.map(::plain))
        val added = out.sumOf { it.count { c -> c == Kashida.TATWEEL } } - words.sumOf { it.count { c -> c == Kashida.TATWEEL } }
        assertEquals(10, added)
        // At most four words drawn out, none past the longest.
        val grown = out.zip(words).filter { (a, b) -> a != b }
        assertTrue(grown.size <= 4)
        grown.forEach { (a, b) -> assertTrue(a.length - b.length <= 4) }
        assertEquals("ٱللَّهُ", out[1])
        assertEquals("١٣٧", out[5])
    }

    @Test
    fun `a line already full is left alone`() {
        val words = listOf("قُلْ", "هُوَ", "ٱللَّهُ", "أَحَدٌ")
        assertEquals(words, Kashida.elongate(words, short = 0.5f, unit = 1f))
    }
}
