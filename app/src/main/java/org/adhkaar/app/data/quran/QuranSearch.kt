package org.adhkaar.app.data.quran

import java.text.Normalizer

/**
 * Finding a place in the Qur'an from one line of text: a surah by name or number, an ayah by
 * reference (2:255), a page or a juz, or words, in Arabic (marks and the forms of alif and ya
 * don't matter) or in the English meanings. Pure, given the texts, so it can be unit tested.
 */
class QuranSearch(
    /** Each ayah's words, as in the mushaf. */
    private val arabic: List<List<String>>,
    /** Each ayah's English meaning. */
    private val english: (Int) -> String,
) {
    /** A place to go straight to. */
    sealed interface Place {
        data class Ayah(val index: Int) : Place
        data class Page(val page: Int) : Place
        data class Juz(val juz: Int) : Place
    }

    /**
     * An ayah whose words matched. [words] are the ones to show (a window around the match) and
     * [hit] the matched ones among them, for Arabic; for English, [text] with the match at [range].
     */
    data class Found(val index: Int, val arabic: Boolean, val words: List<String> = emptyList(), val hit: IntRange = IntRange.EMPTY, val text: String = "", val range: IntRange = IntRange.EMPTY, val cut: Boolean = false)

    data class Results(val surahs: List<Int>, val places: List<Place>, val ayahs: List<Found>, val total: Int) {
        val isEmpty get() = surahs.isEmpty() && places.isEmpty() && ayahs.isEmpty()
    }

    // Each ayah's words made plain, once, the first time Arabic is searched.
    private val plainWords by lazy { arabic.map { words -> words.map(::plain) } }

    fun search(query: String, limit: Int = 60): Results {
        val q = query.trim()
        if (q.isEmpty()) return Results(emptyList(), emptyList(), emptyList(), 0)
        val places = mutableListOf<Place>()

        // 2:255, 2 255, 2.255
        Regex("""^(\d{1,3})\s*[:.\s]\s*(\d{1,3})$""").find(q)?.let { m ->
            val s = m.groupValues[1].toInt()
            val a = m.groupValues[2].toInt()
            if (s in 1..114 && a in 1..Quran.ayahCounts[s - 1]) places += Place.Ayah(Quran.index(s, a))
        }
        // page 45, p45, juz 5, j5
        Regex("""^(page|p|pg|صفحة)\s*(\d{1,3})$""", RegexOption.IGNORE_CASE).find(q)?.let { m ->
            m.groupValues[2].toInt().takeIf { it in 1..Quran.PAGES }?.let { places += Place.Page(it) }
        }
        Regex("""^(juz|juzʾ|juz'|j|para|جزء)\s*(\d{1,2})$""", RegexOption.IGNORE_CASE).find(q)?.let { m ->
            m.groupValues[2].toInt().takeIf { it in 1..30 }?.let { places += Place.Juz(it) }
        }
        val digits = q.all(Char::isDigit)
        // A bare number: the surah of that number, and the page.
        if (digits) q.toInt().takeIf { it in 1..Quran.PAGES }?.let { places += Place.Page(it) }

        val surahs = (1..114).filter { surahMatches(it, q) }.let { list ->
            // The exact number or name first.
            list.sortedBy { s -> if (digits && s.toString() == q) 0 else if (plain(Quran.latinNames[s - 1]).startsWith(plain(q).removePrefix("al-"))) 1 else 2 }
        }.take(if (digits) 3 else 6)

        val ayahs = mutableListOf<Found>()
        var total = 0
        if (!digits && places.isEmpty() && q.length >= 2) {
            if (q.any { it in '؀'..'ۿ' }) {
                val needle = plain(q).split(' ').filter { it.isNotEmpty() }
                if (needle.isNotEmpty()) plainWords.forEachIndexed { i, words ->
                    val at = findWords(words, needle)
                    if (at >= 0) {
                        total++
                        if (ayahs.size < limit) {
                            val from = (at - 4).coerceAtLeast(0)
                            val to = (at + needle.size + 6).coerceAtMost(words.size)
                            ayahs += Found(i, true, arabic[i].subList(from, to), (at - from) until (at - from + needle.size), cut = from > 0 || to < words.size)
                        }
                    }
                }
            } else if (q.length >= 3) {
                for (i in arabic.indices) {
                    val text = english(i)
                    val at = text.indexOf(q, ignoreCase = true)
                    if (at < 0) continue
                    total++
                    if (ayahs.size >= limit) continue
                    // A window of the meaning around the words found.
                    val from = if (at > 60) text.lastIndexOf(' ', at - 40).coerceAtLeast(0) + 1 else 0
                    val to = text.indexOf(' ', (at + q.length + 90).coerceAtMost(text.length)).let { if (it < 0) text.length else it }
                    val shown = text.substring(from, to)
                    ayahs += Found(i, false, text = shown, range = (at - from) until (at - from + q.length), cut = from > 0 || to < text.length)
                }
            }
        }
        return Results(surahs, places.distinct(), ayahs, total)
    }

    /** Where [needle]'s words begin in [words]: whole words, but the first may end and the last begin partway. */
    private fun findWords(words: List<String>, needle: List<String>): Int {
        if (needle.size == 1) return words.indexOfFirst { needle[0] in it }
        for (i in 0..words.size - needle.size) {
            val ok = needle.indices.all { k ->
                val w = words[i + k]
                when (k) {
                    0 -> w.endsWith(needle[k])
                    needle.size - 1 -> w.startsWith(needle[k])
                    else -> w == needle[k]
                }
            }
            if (ok) return i
        }
        return -1
    }

    companion object {
        /** A surah's names and number against what was typed: case, marks and the ʿ/ʾ of transliteration don't matter. */
        fun surahMatches(surah: Int, query: String): Boolean {
            val q = plain(query)
            if (q.isEmpty()) return true
            if (q.all(Char::isDigit)) return surah.toString().startsWith(q)
            val latin = plain(Quran.latinNames[surah - 1])
            return q in latin || q in latin.replace("-", " ") || q in latin.replace("-", "") ||
                q.removePrefix("al ").removePrefix("al-").let { it.length >= 3 && it in latin } || q in plain(Quran.arabicNames[surah - 1])
        }

        /**
         * Text made plain for matching: lower case, without marks (harakat, the Uthmani small
         * letters, tatweel) or transliteration's ʿ/ʾ, with one form of alif, ya and ta marbuta.
         */
        fun plain(s: String): String =
            Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD)
                .filter {
                    val type = Character.getType(it)
                    type != Character.NON_SPACING_MARK.toInt() && type != Character.ENCLOSING_MARK.toInt() &&
                        !(type == Character.MODIFIER_LETTER.toInt() && it in '؀'..'ۿ') &&
                        it !in "ʿʾ'’`ـ۞۩"
                }
                .replace('ٱ', 'ا').replace('أ', 'ا').replace('إ', 'ا').replace('آ', 'ا').replace('ى', 'ي').replace('ة', 'ه')
                .replace(Regex("\\s+"), " ")
                .trim()

        private val footnote = Regex("""\s*\[\d+]""")

        /** An ayah's English meaning as read in a result: without its footnote marks. */
        fun meaning(context: android.content.Context, ayah: Int): String = Meanings.get(context).of(ayah).text.replace(footnote, "")

        @Volatile private var cached: QuranSearch? = null

        fun get(context: android.content.Context): QuranSearch = cached ?: synchronized(this) {
            cached ?: run {
                val meanings = Meanings.get(context)
                QuranSearch(Mushaf.get(context).ayahs) { meanings.of(it).text.replace(footnote, "") }
            }.also { cached = it }
        }
    }
}
