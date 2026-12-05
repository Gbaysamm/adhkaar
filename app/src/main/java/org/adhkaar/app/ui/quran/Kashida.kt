package org.adhkaar.app.ui.quran

import kotlin.math.ceil

/**
 * Kashida: filling a line by drawing letters out, as the printed mushaf does, instead of opening
 * wide gaps between the words. A word is drawn out by the tatweel (ـ) between two joined letters.
 * It changes only how a word is drawn, never the text: copying and sharing use the text itself.
 *
 * Where it goes, as a calligrapher would put it: first where the text already has a tatweel, then
 * after the letters whose stroke print draws long (seen, sheen, sad, dad, ta, za, kaf), then before
 * a word's last letter. Never into an alif (so never inside lam-alif), never in a two-letter word, never in the name of Allah, never beside the small
 * waw or ya, and only a few words in a line (up to four), each a good length, rather than many a little.
 */
object Kashida {
    const val TATWEEL = 'ـ'

    /** Letters that join the letter after them. */
    private const val JOINS_NEXT = "بتثجحخسشصضطظعغفقكلمنهيئ"

    /** Letters print draws long. */
    private const val LONG_STROKE = "سشصضطظك"
    private const val ALEFS = "اأإآٱ"
    private const val HAMZA = 'ء'

    /** The small waw and ya after a letter: drawn out, they'd lose their place. */
    private const val SMALL_LETTERS = "ۥۦ"

    /** No more than this many words in a line are drawn out. */
    private const val MOST_WORDS = 4

    private fun isLetter(c: Char) = c in 'ؠ'..'ي' || c == 'ٱ' || c == TATWEEL

    /** Joined to the letter before it: every letter but the lone hamza. */
    private fun joinsPrevious(c: Char) = isLetter(c) && c != HAMZA

    /** A place a word can be drawn out: before the letter at [at], and how good a place it is (lower is better). */
    data class Slot(val at: Int, val rank: Int)

    /** The best place to draw [word] out, or null if it has none. */
    fun slot(word: String): Slot? {
        val letters = word.indices.filter { isLetter(word[it]) }
        // Two-letter words (مَا, لَهُۥ) stay as they are: drawn out, they read as broken.
        if (letters.size < 3) return null
        if ("لله" in letters.map { word[it] }.joinToString("")) return null
        val last = letters.last()
        var best: Slot? = null
        for (k in 0 until letters.size - 1) {
            val a = letters[k]
            val b = letters[k + 1]
            val before = word[a]
            val after = word[b]
            val between = word.substring(a + 1, b)
            val joins = (before in JOINS_NEXT || before == TATWEEL) && joinsPrevious(after)
            if (!joins || before == TATWEEL || between.any { it in SMALL_LETTERS }) continue
            // Never into an alif: lam-alif is one letter, and an alif's join is too short to draw out.
            if (after in ALEFS) continue
            // Nor into the alif maqsura (ى) at a word's end, which is read as an alif too.
            if (after == 'ى' && b == last) continue
            val rank = when {
                after == TATWEEL -> 0
                before in LONG_STROKE -> 1
                b == last -> 2
                else -> 3
            }
            if (best == null || rank < best.rank) best = Slot(b, rank)
        }
        return best
    }

    /**
     * [words] drawn out to take up about [short] more width in all, where one more tatweel adds
     * [unit] and no word grows by more than [longest]. Never longer than asked: what's left stays
     * in the spaces between words.
     */
    fun elongate(words: List<String>, short: Float, unit: Float, longest: Float = unit * 6): List<String> {
        if (unit <= 0f || short < unit) return words
        var count = (short / unit).toInt()
        val cap = (longest / unit).toInt().coerceAtLeast(1)
        val places = words.mapIndexedNotNull { i, w -> slot(w)?.let { i to it } }
            .sortedWith(compareBy({ it.second.rank }, { -words[it.first].count(::isLetter) }))
        if (places.isEmpty()) return words
        val chosen = places.take(ceil(count / cap.toFloat()).toInt().coerceIn(1, minOf(MOST_WORDS, places.size)))
        count = count.coerceAtMost(chosen.size * cap)
        val out = words.toMutableList()
        chosen.forEachIndexed { n, (i, slot) ->
            val extra = count / chosen.size + if (n < count % chosen.size) 1 else 0
            out[i] = words[i].substring(0, slot.at) + TATWEEL.toString().repeat(extra) + words[i].substring(slot.at)
        }
        return out
    }
}
