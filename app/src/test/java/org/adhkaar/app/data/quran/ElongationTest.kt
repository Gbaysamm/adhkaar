package org.adhkaar.app.data.quran

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

class ElongationTest {
    private val rate = Sound.RATE

    /**
     * A voice-like sound: harmonics of the voice's pitch ([shift] raises it, as a woman's or a
     * child's), shaped by two formant peaks per word (what makes one vowel another; a child's sit a
     * little higher too). A short breath between words.
     */
    private fun recite(lengths: List<Double>, pitches: List<Double>, shift: Double = 1.0, seed: Int = 1): FloatArray {
        val rnd = Random(seed)
        val out = ArrayList<Float>()
        val f0 = 120.0 * shift
        val formantShift = 1.0 + (shift - 1.0) * 0.4
        repeat((0.2 * rate).toInt()) { out.add((rnd.nextFloat() - 0.5f) * 0.0004f) }
        lengths.forEachIndexed { w, len ->
            // the word's "vowel": formants from its number
            val f1 = (pitches[w] + 200) * formantShift
            val f2 = (pitches[w] * 3 + 600) * formantShift
            val n = (len * rate).toInt()
            val harmonics = (1..(4000 / f0).toInt()).map { k ->
                val hz = k * f0
                k to (kotlin.math.exp(-((hz - f1) / 120).let { it * it }) + 0.7 * kotlin.math.exp(-((hz - f2) / 200).let { it * it }) + 0.02)
            }
            for (i in 0 until n) {
                val t = i.toDouble() / rate
                val env = minOf(1.0, i / 400.0, (n - i) / 400.0)
                var s = 0.0
                for ((k, amp) in harmonics) s += amp * sin(2 * PI * k * f0 * t)
                out.add((0.15 * env * s).toFloat() + (rnd.nextFloat() - 0.5f) * 0.0004f)
            }
            repeat((0.04 * rate).toInt()) { out.add((rnd.nextFloat() - 0.5f) * 0.0004f) }
        }
        repeat((0.2 * rate).toInt()) { out.add((rnd.nextFloat() - 0.5f) * 0.0004f) }
        return out.toFloatArray()
    }

    private val lengths = listOf(0.30, 0.50, 0.40, 0.60)
    private val pitches = listOf(180.0, 420.0, 260.0, 600.0)

    private fun reference(): Triple<FloatArray, List<Pair<Int, Int>>, FloatArray> {
        val ref = Sound.trim(recite(lengths, pitches))
        // word bounds in 10 ms frames, as the timings give them
        var t = 0.0
        val bounds = lengths.map { len -> val a = (t * 100).toInt(); t += len + 0.04; a to (a + (len * 100).toInt()) }
        val total = lengths.sum()
        val mean = lengths.map { (it / total).toFloat() }.toFloatArray()
        return Triple(ref, bounds, mean)
    }

    private fun sd() = FloatArray(4) { 0.03f }

    @Test
    fun aCorrectRecitationQuickerAndInAnotherVoicePasses() {
        val (ref, bounds, mean) = reference()
        val user = recite(lengths.map { it * 0.75 }, pitches, shift = 1.3, seed = 7)
        val r = Elongation.checkCut(ref, bounds, mean, sd(), user)
        assertTrue(r.toString(), r is Elongation.Result.Checked)
        assertEquals((r as Elongation.Result.Checked).z.toString(), emptyList<Int>(), r.flagged)
    }

    @Test
    fun aWordStretchedWhereItShouldNotBeIsFlaggedAndOnlyIt() {
        val (ref, bounds, mean) = reference()
        val stretched = lengths.toMutableList().also { it[2] = it[2] * 2.6 }
        val r = Elongation.checkCut(ref, bounds, mean, sd(), recite(stretched, pitches, shift = 0.9, seed = 3)) as Elongation.Result.Checked
        assertEquals(r.z.toString(), listOf(2), r.flagged)
        assertEquals(Elongation.Verdict.LONG, r.verdicts[2])
    }

    @Test
    fun noiseIsNotJudged() {
        val (ref, bounds, mean) = reference()
        val rnd = Random(5)
        val noise = FloatArray(rate * 2) { (rnd.nextFloat() - 0.5f) * 0.5f }
        assertEquals(Elongation.Result.Noisy, Elongation.checkCut(ref, bounds, mean, sd(), noise))
    }

    @Test
    fun aWordCutShortBesideAStretchedOneIsNotBlamed() {
        val v = Elongation.verdicts(listOf(0f, 3.4f, -2.8f, -3.0f))
        assertEquals(listOf(Elongation.Verdict.FINE, Elongation.Verdict.LONG, Elongation.Verdict.FINE, Elongation.Verdict.SHORT), v)
    }

    @Test
    fun theRailReadsItsLines() {
        val rails = ReciteRail.parse(sequenceOf("112:3|60-390,400-1000|120:30,880:40", "112:4|30-650|"))
        val r = rails[112003]!!
        assertEquals(listOf(60..390, 400..1000), r.words)
        assertEquals(0.12f, r.mean!![0], 1e-6f)
        assertEquals(0.04f, r.sd!![1], 1e-6f)
        assertEquals(null, rails[112004]!!.mean)
    }

    @Test
    fun alignmentFollowsAWarpedCopy() {
        // the same sound at two speeds lines up in order, end to end
        val a = Sound.features(recite(lengths, pitches))
        val b = Sound.features(recite(lengths.map { it * 1.6 }, pitches, seed = 9))
        val map = Sound.align(a, b)
        assertEquals(0, map.first())
        assertEquals(b.size - 1, map.last())
        assertTrue((1 until map.size).all { map[it] >= map[it - 1] })
    }

    @Test
    fun aWholeRecitationIsJudgedAyahByAyahPastAnOpeningBasmala() {
        // two "ayahs", recited together after an opening the reference doesn't have
        val l1 = listOf(0.30, 0.50, 0.40); val p1 = listOf(180.0, 420.0, 260.0)
        val l2 = listOf(0.45, 0.35, 0.55); val p2 = listOf(600.0, 330.0, 500.0)
        fun rail(l: List<Double>): AyahRail {
            var t = 200.0 // the file's lead-in silence, as in recite()
            val words = l.map { len -> val a = t.toInt(); t += (len + 0.04) * 1000; a..(a + (len * 1000).toInt()) }
            val total = l.sum()
            return AyahRail(words, l.map { (it / total).toFloat() }.toFloatArray(), FloatArray(l.size) { 0.03f })
        }
        val refs = listOf(recite(l1, p1), recite(l2, p2, seed = 2))
        val opening = listOf(0.6, 0.5); val op = listOf(350.0, 220.0)
        val stretched = l2.toMutableList().also { it[1] = it[1] * 2.8 }
        val user = recite(opening + l1.map { it * 1.2 } + stretched.map { it * 1.2 }, op + p1 + p2, shift = 1.15, seed = 11)
        val r = Elongation.checkSurah(listOf(rail(l1), rail(l2)), refs, user)!!
        val first = r[0] as Elongation.Result.Checked
        val second = r[1] as Elongation.Result.Checked
        assertEquals(first.z.toString(), emptyList<Int>(), first.flagged)
        assertEquals(second.z.toString(), listOf(1), second.flagged)
    }
}
