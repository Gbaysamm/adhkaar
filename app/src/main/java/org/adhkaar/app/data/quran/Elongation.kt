package org.adhkaar.app.data.quran

import android.content.Context
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Checking the lengths in a recitation: a word stretched where the Qur'an has no elongation, or
 * cut short where it has one. Pure, so it can be unit tested; nothing leaves the phone.
 *
 * The reciter's ayah (al-Husary, with the timing of each word) and the person's recitation are
 * turned into the shape of their sound over time ([Sound.features], each measured against itself
 * so a child's voice and a man's compare), lined up ([Sound.align]), and each word's share of the
 * ayah's sounded time is set against how much correct reciters give it ([AyahRail]). A share far
 * beyond what reciters do is flagged. Shares, not seconds, so a slow or quick pace is not a fault.
 *
 * It hears lengths, not vowels or letters: a fatha said as a kasra is not caught here.
 */
object Elongation {
    /**
     * Off until it is reliable: on real recordings (TASKLOG, 2026-12-10) aligning to al-Husary
     * sometimes puts a stretch on the word before, and a whole surah after a basmala lines up badly.
     * Naming the wrong word would mislead, so the app doesn't show it yet.
     */
    const val ENABLED = false

    /** How many spreads beyond the reciters a word must be to be flagged. */
    const val LIMIT = 2.5f

    enum class Verdict { FINE, LONG, SHORT }

    sealed interface Result {
        /** Per word, in order; [z] how far outside the reciters it sits. */
        data class Checked(val verdicts: List<Verdict>, val z: List<Float>) : Result {
            val flagged: List<Int> get() = verdicts.indices.filter { verdicts[it] != Verdict.FINE }
        }
        /** Too much noise to judge fairly. */
        data object Noisy : Result
        /** Too little was recited to judge. */
        data object TooShort : Result
        /** No reference lengths for this ayah. */
        data object Unavailable : Result
    }

    /**
     * One ayah: [reference] is the reciter's whole ayah file (16 kHz), [user] the person's
     * recitation of that ayah alone (16 kHz).
     */
    fun check(rail: AyahRail, reference: FloatArray, user: FloatArray): Result {
        val mean = rail.mean ?: return Result.Unavailable
        val sd = rail.sd ?: return Result.Unavailable
        if (rail.words.size < 2) return Result.Unavailable
        val t0 = rail.words.first().first
        val t1 = rail.words.last().last
        val ref = reference.copyOfRange((t0 * Sound.RATE / 1000).coerceIn(0, reference.size), (t1 * Sound.RATE / 1000).coerceIn(0, reference.size))
        val bounds = rail.words.map { ((it.first - t0) / 10) to ((it.last - t0) / 10) }
        return checkCut(ref, bounds, mean, sd, user)
    }

    /** As [check], with the reference already cut to the ayah and its word bounds in frames. */
    fun checkCut(ref: FloatArray, bounds: List<Pair<Int, Int>>, mean: FloatArray, sd: FloatArray, user: FloatArray): Result {
        if (Sound.spread(user) < 15f) return Result.Noisy
        val said = Sound.trim(user)
        if (said.size < Sound.RATE / 4) return Result.TooShort
        val a = Sound.features(ref)
        val b = Sound.features(said)
        if (a.isEmpty() || b.isEmpty()) return Result.TooShort
        val map = Sound.align(a, b)
        val voiced = Sound.voiced(said)
        val counts = FloatArray(bounds.size) { w ->
            val (s, e) = bounds[w]
            val from = map[s.coerceIn(0, map.lastIndex)]
            val to = map[(max(s + 1, e) - 1).coerceIn(0, map.lastIndex)] + 1
            (from until min(to, voiced.size)).count { voiced[it] }.toFloat()
        }
        val total = counts.sum().coerceAtLeast(1f)
        val z = List(bounds.size) { (counts[it] / total - mean[it]) / sd[it] }
        return Result.Checked(verdicts(z), z)
    }

    /** The longest stretch of reference a whole-surah check takes on (in seconds): beyond it, ayah by ayah only. */
    const val SURAH_LIMIT_SECONDS = 90

    /**
     * A whole recitation of several ayahs at once (a review): [refs] each ayah's reciter file,
     * [rails] their lengths. Each ayah's words are judged within that ayah. Whatever came before
     * the first ayah (a'udhu billah, the basmala) is passed over. Null when it is too long to
     * line up on a phone, or a reference is missing.
     */
    fun checkSurah(rails: List<AyahRail>, refs: List<FloatArray>, user: FloatArray): List<Result>? {
        if (rails.size != refs.size || rails.any { it.mean == null || it.sd == null || it.words.size < 2 }) return null
        val cuts = rails.zip(refs).map { (rail, ref) ->
            val t0 = rail.words.first().first; val t1 = rail.words.last().last
            ref.copyOfRange((t0 * Sound.RATE / 1000).coerceIn(0, ref.size), (t1 * Sound.RATE / 1000).coerceIn(0, ref.size))
        }
        if (cuts.sumOf { it.size } > SURAH_LIMIT_SECONDS * Sound.RATE) return null
        if (Sound.spread(user) < 15f) return rails.map { Result.Noisy }
        val said = Sound.trim(user)
        if (said.size < Sound.RATE / 2) return rails.map { Result.TooShort }
        // the ayahs end to end, each word's frames placed along the whole
        val whole = FloatArray(cuts.sumOf { it.size })
        var at = 0
        val bounds = ArrayList<List<Pair<Int, Int>>>()
        rails.forEachIndexed { k, rail ->
            cuts[k].copyInto(whole, at)
            val off = at / Sound.HOP
            val t0 = rail.words.first().first
            bounds.add(rail.words.map { off + (it.first - t0) / 10 to off + (it.last - t0) / 10 })
            at += cuts[k].size
        }
        val a = Sound.features(whole); val b = Sound.features(said)
        if (a.isEmpty() || b.isEmpty()) return rails.map { Result.TooShort }
        val map = Sound.align(a, b, freeStart = true)
        val voiced = Sound.voiced(said)
        return rails.mapIndexed { k, rail ->
            val counts = FloatArray(bounds[k].size) { w ->
                val (s0, e0) = bounds[k][w]
                val from = map[s0.coerceIn(0, map.lastIndex)]
                val to = map[(max(s0 + 1, e0) - 1).coerceIn(0, map.lastIndex)] + 1
                (from until min(to, voiced.size)).count { voiced[it] }.toFloat()
            }
            val total = counts.sum()
            if (total < 5f) Result.TooShort
            else {
                val z = List(counts.size) { (counts[it] / total - rail.mean!![it]) / rail.sd!![it] }
                Result.Checked(verdicts(z), z)
            }
        }
    }

    /**
     * Too long past the limit is flagged. Too short only when no neighbour is too long: a word
     * stretched takes its share from the others, and they are not at fault for it.
     */
    fun verdicts(z: List<Float>): List<Verdict> {
        val long = z.map { it > LIMIT }
        return z.mapIndexed { i, v ->
            when {
                long[i] -> Verdict.LONG
                v < -LIMIT && long.getOrElse(i - 1) { false }.not() && long.getOrElse(i + 1) { false }.not() -> Verdict.SHORT
                else -> Verdict.FINE
            }
        }
    }
}

/** One ayah's reference: each word's span in the reciter's file (ms) and its share of the ayah (mean, spread). */
data class AyahRail(val words: List<IntRange>, val mean: FloatArray?, val sd: FloatArray?)

/**
 * The reference lengths, built from correct reciters (see the experiment in TASKLOG), for the
 * surahs memorisation goals cover. A small text asset: `surah:ayah|start-end,...|mean:sd,...`.
 */
class ReciteRail private constructor(private val rails: Map<Int, AyahRail>) {
    fun of(surah: Int, ayah: Int): AyahRail? = rails[surah * 1000 + ayah]

    /** Whether every ayah of the surah has its lengths. */
    fun covers(surah: Int): Boolean = (1..Quran.ayahCounts[surah - 1]).all { rails[surah * 1000 + it]?.mean != null }

    companion object {
        @Volatile private var instance: ReciteRail? = null

        fun get(context: Context): ReciteRail = instance ?: synchronized(this) {
            instance ?: ReciteRail(
                runCatching { context.assets.open("quran/recite.txt").bufferedReader().useLines { parse(it) } }.getOrDefault(emptyMap()),
            ).also { instance = it }
        }

        internal fun parse(lines: Sequence<String>): Map<Int, AyahRail> = lines.mapNotNull { line ->
            val f = line.split("|")
            if (f.size < 2) return@mapNotNull null
            val (s, a) = f[0].split(":").map { it.toInt() }
            val words = f[1].split(",").filter { it.isNotBlank() }.map { w -> w.split("-").let { it[0].toInt()..it[1].toInt() } }
            val shares = f.getOrNull(2)?.takeIf { it.isNotBlank() }?.split(",")?.map { it.split(":") }
            val mean = shares?.map { it[0].toFloat() / 1000f }?.toFloatArray()
            val sd = shares?.map { it[1].toFloat() / 1000f }?.toFloatArray()
            (s * 1000 + a) to AyahRail(words, mean?.takeIf { it.size == words.size }, sd?.takeIf { it.size == words.size })
        }.toMap()
    }
}

/** The shape of a sound over time, and lining two up. 16 kHz mono, 10 ms frames. */
object Sound {
    const val RATE = 16_000
    const val HOP = 160
    private const val WIN = 400
    private const val FFT = 512
    private const val MELS = 40
    private const val COEFFS = 19

    /** Spread between the quiet and the loud of a recording, in dB: little spread is noise over the voice. */
    fun spread(pcm: FloatArray): Float {
        val db = levels(pcm)
        if (db.isEmpty()) return 0f
        val sorted = db.sorted()
        return sorted[(sorted.size * 0.95).toInt().coerceAtMost(sorted.lastIndex)] - sorted[(sorted.size * 0.10).toInt()]
    }

    /** Loudness per frame, in dB. */
    fun levels(pcm: FloatArray): FloatArray {
        val frames = pcm.size / HOP + 1
        return FloatArray(frames) { f ->
            val c = f * HOP
            var sum = 0.0; var n = 0
            for (i in c - WIN / 2 until c + WIN / 2) if (i in pcm.indices) { sum += pcm[i] * pcm[i]; n++ }
            (10 * log10(sum / max(n, 1) + 1e-12)).toFloat()
        }
    }

    /** Frames with voice: within 35 dB of the loudest. */
    fun voiced(pcm: FloatArray): BooleanArray {
        val db = levels(pcm)
        val top = db.maxOrNull() ?: return BooleanArray(0)
        return BooleanArray(db.size) { db[it] > top - 35f }
    }

    /** The recording without the silence before and after. */
    fun trim(pcm: FloatArray): FloatArray {
        val db = levels(pcm)
        val top = db.maxOrNull() ?: return pcm
        val first = db.indexOfFirst { it > top - 32f }
        val last = db.indexOfLast { it > top - 32f }
        if (first < 0) return FloatArray(0)
        return pcm.copyOfRange((first * HOP).coerceIn(0, pcm.size), ((last + 1) * HOP).coerceIn(0, pcm.size))
    }

    /** Per frame: 19 mel cepstral coefficients and their changes, each measured against the whole recording. */
    fun features(pcm: FloatArray): Array<FloatArray> {
        val frames = pcm.size / HOP + 1
        if (frames < 3) return emptyArray()
        val window = FloatArray(WIN) { (0.5 - 0.5 * cos(2 * PI * it / WIN)).toFloat() }
        val re = FloatArray(FFT); val im = FloatArray(FFT)
        val logMel = Array(frames) { FloatArray(MELS) }
        var top = -1e9f
        for (f in 0 until frames) {
            re.fill(0f); im.fill(0f)
            val start = f * HOP - WIN / 2
            val off = (FFT - WIN) / 2
            for (i in 0 until WIN) { val s = start + i; if (s in pcm.indices) re[off + i] = pcm[s] * window[i] }
            fft(re, im)
            for (m in 0 until MELS) {
                var e = 0.0
                for ((bin, w) in filters[m]) e += w * (re[bin] * re[bin] + im[bin] * im[bin])
                val v = (10 * log10(max(e, 1e-10))).toFloat()
                logMel[f][m] = v
                if (v > top) top = v
            }
        }
        val cep = Array(frames) { f ->
            val lm = logMel[f]
            for (m in 0 until MELS) lm[m] = max(lm[m], top - 80f)
            FloatArray(COEFFS) { k -> var s = 0.0; for (m in 0 until MELS) s += lm[m] * dct[k + 1][m]; s.toFloat() }
        }
        val out = Array(frames) { FloatArray(COEFFS * 2) }
        for (f in 0 until frames) for (k in 0 until COEFFS) {
            out[f][k] = cep[f][k]
            var d = 0f
            for (n in 1..2) d += n * (cep[(f + n).coerceAtMost(frames - 1)][k] - cep[(f - n).coerceAtLeast(0)][k])
            out[f][COEFFS + k] = d / 10f
        }
        for (k in 0 until COEFFS * 2) {
            var mean = 0.0; for (f in 0 until frames) mean += out[f][k]; mean /= frames
            var v = 0.0; for (f in 0 until frames) { val d = out[f][k] - mean; v += d * d }
            val sd = sqrt(v / frames) + 1e-6
            for (f in 0 until frames) out[f][k] = ((out[f][k] - mean) / sd).toFloat()
        }
        return out
    }

    /**
     * Lines [b] up against [a] (dynamic time warping within a band around the diagonal, so a long
     * ayah fits in a phone's memory): for each frame of [a], the frame of [b] it falls on.
     */
    fun align(a: Array<FloatArray>, b: Array<FloatArray>, freeStart: Boolean = false): IntArray {
        // Long ones at half the frames (20 ms): the band would not fit in memory otherwise.
        if (a.size > 3000) {
            val half = alignFrames(pool(a), pool(b), freeStart)
            return IntArray(a.size) { (half[(it / 2).coerceAtMost(half.lastIndex)] * 2).coerceAtMost(b.size - 1) }
        }
        return alignFrames(a, b, freeStart)
    }

    private fun pool(x: Array<FloatArray>): Array<FloatArray> = Array((x.size + 1) / 2) { i ->
        val p = x[2 * i]; val q = x[(2 * i + 1).coerceAtMost(x.size - 1)]
        FloatArray(p.size) { (p[it] + q[it]) / 2 }
    }

    private fun alignFrames(a: Array<FloatArray>, b: Array<FloatArray>, freeStart: Boolean): IntArray {
        val n = a.size; val m = b.size
        // With a free start, wide enough to pass over a basmala before the first ayah.
        val r = max(max(40, ((if (n > 1500) 0.2 else 0.3) * max(n, m)).toInt()), if (freeStart) m / 2 else 0)
        val width = 2 * r + 1
        val back = ByteArray(n * width) // 0 diagonal, 1 from the left (same a frame), 2 from above
        var prev = FloatArray(m) { Float.POSITIVE_INFINITY }
        var cur = FloatArray(m)
        fun centre(i: Int) = if (n == 1) 0 else (i.toLong() * (m - 1) / (n - 1)).toInt()
        for (i in 0 until n) {
            cur.fill(Float.POSITIVE_INFINITY)
            val c = centre(i)
            val lo = max(0, c - r); val hi = min(m - 1, c + r)
            for (j in lo..hi) {
                var d = 0f
                val x = a[i]; val y = b[j]
                for (k in x.indices) { val t = x[k] - y[k]; d += t * t }
                val cost = sqrt(d)
                var best: Float; var step: Byte
                if (i == 0 && (j == 0 || freeStart)) { best = 0f; step = 3 } else {
                    val diag = if (i > 0 && j > 0) prev[j - 1] else Float.POSITIVE_INFINITY
                    val left = if (j > 0) cur[j - 1] + 1f else Float.POSITIVE_INFINITY
                    val up = if (i > 0) prev[j] + 1f else Float.POSITIVE_INFINITY
                    best = diag; step = 0
                    if (left < best) { best = left; step = 1 }
                    if (up < best) { best = up; step = 2 }
                }
                cur[j] = best + cost
                back[i * width + (j - c + r)] = step
            }
            val t = prev; prev = cur; cur = t
        }
        // Walk back from the two ends, gathering for each frame of a the frames of b it met.
        val lists = Array(n) { ArrayList<Int>(2) }
        var i = n - 1; var j = m - 1
        while (true) {
            lists[i].add(j)
            val off = j - centre(i) + r
            val step = if (off in 0 until width) back[i * width + off].toInt() else 0
            if (i == 0 && (j == 0 || step == 3)) break
            when {
                i == 0 -> j--
                j == 0 -> i--
                step == 0 -> { i--; j-- }
                step == 1 -> j--
                else -> i--
            }
        }
        return IntArray(n) { val l = lists[it].sorted(); if (l.isEmpty()) 0 else l[l.size / 2] }
    }

    private val filters: Array<List<Pair<Int, Float>>> by lazy {
        // Slaney-style mel scale, 60–7600 Hz, area-normalised triangles.
        fun hzToMel(hz: Double): Double = if (hz < 1000) hz / (200.0 / 3) else 15 + ln(hz / 1000) / (ln(6.4) / 27)
        fun melToHz(mel: Double): Double = if (mel < 15) mel * (200.0 / 3) else 1000 * Math.exp((mel - 15) * (ln(6.4) / 27))
        val lo = hzToMel(60.0); val hi = hzToMel(7600.0)
        val edges = DoubleArray(MELS + 2) { melToHz(lo + (hi - lo) * it / (MELS + 1)) }
        Array(MELS) { m ->
            val l = edges[m]; val c = edges[m + 1]; val h = edges[m + 2]
            val norm = 2.0 / (h - l)
            (0..FFT / 2).mapNotNull { bin ->
                val hz = bin * RATE.toDouble() / FFT
                val w = when {
                    hz in l..c -> (hz - l) / (c - l)
                    hz in c..h -> (h - hz) / (h - c)
                    else -> 0.0
                }
                if (w > 0) bin to (w * norm).toFloat() else null
            }
        }
    }

    private val dct: Array<DoubleArray> by lazy {
        Array(COEFFS + 1) { k -> DoubleArray(MELS) { mIdx -> (if (k == 0) sqrt(1.0 / MELS) else sqrt(2.0 / MELS)) * cos(PI * k * (2 * mIdx + 1) / (2.0 * MELS)) } }
    }

    /** In-place radix-2 FFT. */
    private fun fft(re: FloatArray, im: FloatArray) {
        val n = re.size
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while (j and bit != 0) { j = j xor bit; bit = bit shr 1 }
            j = j xor bit
            if (i < j) { val tr = re[i]; re[i] = re[j]; re[j] = tr; val ti = im[i]; im[i] = im[j]; im[j] = ti }
        }
        var len = 2
        while (len <= n) {
            val ang = -2 * PI / len
            val wr = cos(ang).toFloat(); val wi = sin(ang).toFloat()
            var i = 0
            while (i < n) {
                var cr = 1f; var ci = 0f
                for (k in 0 until len / 2) {
                    val ur = re[i + k]; val ui = im[i + k]
                    val xr = re[i + k + len / 2]; val xi = im[i + k + len / 2]
                    val vr = xr * cr - xi * ci; val vi = xr * ci + xi * cr
                    re[i + k] = ur + vr; im[i + k] = ui + vi
                    re[i + k + len / 2] = ur - vr; im[i + k + len / 2] = ui - vi
                    val ncr = cr * wr - ci * wi; ci = cr * wi + ci * wr; cr = ncr
                }
                i += len
            }
            len = len shl 1
        }
    }
}
