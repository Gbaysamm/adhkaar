package org.adhkaar.app.data.quran

/**
 * Checks a recitation, heard as plain Arabic text by the phone's speech recognition, against an
 * ayah's words as the mushaf writes them. Pure, so it can be unit tested.
 *
 * The mushaf's Uthmani spelling and the recogniser's ordinary spelling differ (ٱلصَّلَوٰةَ / الصلاة,
 * ٱلرَّحۡمَٰنِ / الرحمن), so both are brought down to a bare skeleton (no marks, no alif or hamza
 * forms, one ya, one ha) and compared loosely. Words are matched in order: a word heard can match
 * the next one expected or one a little further on (a word the recogniser dropped), never an
 * earlier one.
 */
object RecitationCheck {
    /** How far ahead a heard word may match, past words that weren't heard. */
    private const val LOOKAHEAD = 3

    /** Which of [expected] (an ayah's words) were recited, given what was [heard] so far. */
    fun matched(expected: List<String>, heard: String): Set<Int> {
        val want = expected.map(::skeleton)
        val got = heard.split(Regex("\\s+")).map(::skeleton).filter { it.isNotEmpty() }
        val found = mutableSetOf<Int>()
        var next = 0
        for (word in got) {
            if (next >= want.size) break
            val at = (next until (next + LOOKAHEAD).coerceAtMost(want.size)).firstOrNull { close(want[it], word) } ?: continue
            found += at
            next = at + 1
        }
        return found
    }

    /** A word's skeleton: its letters without marks, alif and hamza forms, or tatweel; ى as ي, ة as ه. */
    fun skeleton(word: String): String = buildString {
        for (c in word) {
            when {
                c in 'ً'..'ٟ' || c == 'ٰ' || c in 'ۖ'..'ۭ' || c == 'ـ' -> {}
                c in "ٱأإآاءؤئ" -> {}
                c == 'ى' -> append('ي')
                c == 'ة' -> append('ه')
                c in 'ء'..'ي' || c in "ۥۦ" -> append(if (c == 'ۥ') 'و' else if (c == 'ۦ') 'ي' else c)
            }
        }
    }

    /** Near enough: the same, or differing by little for the length (a spelling, not another word). */
    fun close(a: String, b: String): Boolean {
        if (a == b) return true
        if (a.isEmpty() || b.isEmpty()) return false
        val allowed = when (maxOf(a.length, b.length)) {
            in 0..2 -> 0
            in 3..5 -> 1
            else -> 2
        }
        return distance(a, b) <= allowed
    }

    private fun distance(a: String, b: String): Int {
        var prev = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            val cur = IntArray(b.length + 1)
            cur[0] = i
            for (j in 1..b.length) {
                cur[j] = minOf(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1)
            }
            prev = cur
        }
        return prev[b.length]
    }
}
