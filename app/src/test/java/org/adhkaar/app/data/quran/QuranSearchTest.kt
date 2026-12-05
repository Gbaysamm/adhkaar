package org.adhkaar.app.data.quran

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class QuranSearchTest {
    // A Qur'an of empty ayahs but for a few, so the search's own rules are what's tested.
    private val fatihah1 = listOf("بِسْمِ", "ٱللَّهِ", "ٱلرَّحْمَٰنِ", "ٱلرَّحِيمِ")
    private val arabic = List(6236) { i -> if (i == 0) fatihah1 else emptyList() }
    private val english = { i: Int -> if (i == 1) "All praise is for Allah, Lord of all worlds, the Most Compassionate, Most Merciful" else "" }
    private val search = QuranSearch(arabic, english)

    @Test
    fun aReferenceGoesStraightToTheAyah() {
        val r = search.search("2:255")
        assertEquals(listOf<QuranSearch.Place>(QuranSearch.Place.Ayah(Quran.index(2, 255))), r.places)
        assertTrue(r.ayahs.isEmpty())
    }

    @Test
    fun anAyahPastTheSurahsEndIsNothing() {
        assertTrue(search.search("1:8").places.isEmpty())
    }

    @Test
    fun aNumberIsASurahAndAPage() {
        val r = search.search("18")
        assertEquals(18, r.surahs.first())
        assertTrue(QuranSearch.Place.Page(18) in r.places)
    }

    @Test
    fun pageAndJuzByName() {
        assertEquals(listOf<QuranSearch.Place>(QuranSearch.Place.Page(300)), search.search("page 300").places)
        assertEquals(listOf<QuranSearch.Place>(QuranSearch.Place.Juz(5)), search.search("Juz 5").places)
    }

    @Test
    fun surahNamesWithoutMarksOrTheArticle() {
        assertEquals(18, search.search("kahf").surahs.first())
        assertEquals(67, search.search("al mulk").surahs.first())
        assertTrue(55 in search.search("الرحمن").surahs)
    }

    @Test
    fun arabicWordsWithoutHarakatOrWasla() {
        val r = search.search("الرحمن الرحيم")
        assertEquals(0, r.ayahs.single().index)
        assertEquals(2..3, r.ayahs.single().hit)
    }

    @Test
    fun englishWordsAnyCase() {
        val r = search.search("merciful")
        val found = r.ayahs.single()
        assertEquals(1, found.index)
        assertEquals("Merciful", found.text.substring(found.range.first, found.range.last + 1))
    }
}
