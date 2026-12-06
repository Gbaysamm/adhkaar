package org.adhkaar.app.ui.quran

import android.content.Context
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.createFontFamilyResolver
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.adhkaar.app.data.quran.Mushaf
import org.adhkaar.app.data.quran.Quran
import org.adhkaar.app.ui.theme.QcfHeadings
import org.adhkaar.app.ui.theme.UthmanicHafs

/**
 * How far a line may be stretched or narrowed to meet both edges. The printed mushaf fills its
 * lines by drawing letters longer or shorter; a line here is scaled across within these bounds,
 * which the eye doesn't notice, and any remainder goes into the spaces between words.
 */
private const val STRETCH_MAX = 1.05f
private const val SQUEEZE_MAX = 0.90f

/** The least space between two words, as a share of a normal space: words never run together. */
private const val MIN_GAP = 0.45f

/**
 * A line too long for the bounds above may go a little further, narrower and closer, before it is
 * made smaller: a touch of narrowing is less noticeable than a line smaller than its neighbours.
 */
private const val SQUEEZE_LONG = 0.87f
private const val MIN_GAP_LONG = 0.35f

/**
 * The type size, against the size at which a typical line just fills the width. In one font the
 * printed lines range from about 0.6 to 1.5 times a typical line's width (the print evens them out
 * with its calligraphy), so the type is set a little smaller. Then all but about 90 of the 8,820
 * lines fit within the bounds below; those are set smaller as a whole (most by under 3%), never
 * crushed. Lines short of the edges are filled with [Kashida].
 */
private const val TYPE_SCALE = 0.95f

/** The space between words that a line is filled towards, as a share of a normal space: print sets its words close. */
private const val IDEAL_GAP = 0.75f

/** Where the baseline sits in a line's slot. */
private const val BASELINE = 0.64f

/** What an ornament is drawn in: the frame's colour or the ink. */
enum class Ink { FRAME, TEXT }

/** A word (or an ayah's number) placed on the page. */
class Placed(val layout: TextLayoutResult, val x: Float, val top: Float, val scaleX: Float, val scaleY: Float, val ayah: Int, val box: Rect) {
    /** An ayah's number (drawn as its ornament) rather than a word. */
    val number: Boolean = layout.layoutInput.text.text.all { it in '٠'..'٩' }
}

/** A heading glyph placed on the page. */
class Ornament(val layout: TextLayoutResult, val x: Float, val top: Float, val ink: Ink)

/** A mark for the margin beside a line: a new quarter of a hizb (۞) or a place of prostration (۩). */
class MarginMark(val y: Float, val sajdah: Boolean)

class PageLayout(val words: List<Placed>, val ornaments: List<Ornament>, val marks: List<MarginMark> = emptyList())

/**
 * Lays pages out off the main thread and keeps the last few, so a page is ready before it turns
 * into view and turning never waits on measuring. Positions only: colours are applied when drawn.
 */
@androidx.compose.runtime.Stable
class PageLayouts(context: Context, private val density: Density) {
    private val headingFace = androidx.core.content.res.ResourcesCompat.getFont(context, org.adhkaar.app.R.font.qcf_bsml)
    private val inkPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { typeface = headingFace }
    private val inkBounds = android.graphics.Rect()

    /**
     * The middle of a heading glyph's ink, relative to its baseline (negative: above). The font's
     * line box isn't centred on its glyphs, so centring boxes left names sitting high in the frame.
     */
    private fun inkMiddle(code: Int, sizeSp: Float): Float = ink(code, sizeSp).let { (top, bottom) -> (top + bottom) / 2f }

    /** A heading glyph's ink, top and bottom, relative to its baseline. */
    private fun ink(code: Int, sizeSp: Float): Pair<Float, Float> = synchronized(inkPaint) {
        inkPaint.textSize = with(density) { sizeSp.sp.toPx() }
        inkPaint.getTextBounds(code.toChar().toString(), 0, 1, inkBounds)
        inkBounds.top.toFloat() to inkBounds.bottom.toFloat()
    }

    private val measurer = TextMeasurer(createFontFamilyResolver(context), density, LayoutDirection.Rtl, cacheSize = 0)
    private val cache = object : LinkedHashMap<String, PageLayout>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, PageLayout>) = size > 10
    }
    private var sizeFor: Pair<Float, Float>? = null

    fun cached(page: Int, width: Float, height: Float): PageLayout? = synchronized(cache) { cache[key(page, width, height)] }

    suspend fun get(mushaf: Mushaf, page: Int, width: Float, height: Float): PageLayout = withContext(Dispatchers.Default) {
        cached(page, width, height) ?: layOut(mushaf, page, width, height).also { synchronized(cache) { cache[key(page, width, height)] = it } }
    }

    private fun key(page: Int, width: Float, height: Float) = "$page:${width.toInt()}:${height.toInt()}"

    /** How much one more kashida lengthens a word, at [style]'s size: two minus one, so the joins cancel. */
    private fun kashidaWidth(style: TextStyle): Float {
        val one = measurer.measure("بـب", style, softWrap = false).size.width
        val two = measurer.measure("بـــب", style, softWrap = false).size.width
        return (two - one) / 2f
    }

    private fun textStyle(family: FontFamily, sizeSp: Float, direction: TextDirection = TextDirection.Rtl) =
        TextStyle(fontFamily = family, fontSize = sizeSp.sp, textDirection = direction)

    /** The type size, in sp: a typical line (the middle one of a dense page) just fills the width. */
    private fun lineSize(mushaf: Mushaf, width: Float): Float {
        sizeFor?.let { (w, s) -> if (w == width) return s }
        val probe = 100f
        val widths = mushaf.pages[2].lines.filterIsInstance<Mushaf.Line.Text>()
            .map { line -> measurer.measure(tokens(mushaf, line).joinToString(" ") { it.second }, textStyle(UthmanicHafs, probe), softWrap = false).size.width.toFloat() }
            .sorted()
        return (probe * width / widths[widths.size / 2]).also { sizeFor = width to it }
    }

    /** The opening pages' size: larger than the rest, but no larger than lets their widest line fit [room]. */
    private fun openingSize(mushaf: Mushaf, page: Mushaf.Page, wanted: Float, room: Float): Float {
        val style = textStyle(UthmanicHafs, wanted)
        val space = measurer.measure(" ", style).size.width.toFloat()
        val widest = page.lines.filterIsInstance<Mushaf.Line.Text>().maxOf { line ->
            val toks = tokens(mushaf, line)
            toks.sumOf { measurer.measure(it.second, style, softWrap = false).size.width } + space * IDEAL_GAP * (toks.size - 1)
        }
        return if (widest > room) wanted * room / widest else wanted
    }

    /**
     * The heading font keeps its glyphs on Latin codes, some of them brackets ("]" is al-Fatihah's
     * name). Set right to left they would be mirrored into other glyphs, so they are set left to right.
     */
    private fun heading(code: Int, sizeSp: Float) =
        measurer.measure(code.toChar().toString(), textStyle(QcfHeadings, sizeSp, TextDirection.Ltr), softWrap = false)

    private fun layOut(mushaf: Mushaf, number: Int, width: Float, height: Float): PageLayout {
        val opening = number <= 2
        val base = lineSize(mushaf, width) * TYPE_SCALE
        val page = mushaf.pages[number - 1]
        val size = if (opening) openingSize(mushaf, page, base * 1.22f, width * 0.94f) else base
        val style = textStyle(UthmanicHafs, size)
        val slot = height / 15
        // The opening pages sit in the middle, in a smaller block; the others fill all fifteen lines.
        val step = if (opening) slot * 1.3f else slot
        var y = if (opening) (height - step * page.lines.size) / 2 else 0f
        val space = measurer.measure(" ", style).size.width.toFloat()
        val kashida = kashidaWidth(style)
        val words = mutableListOf<Placed>()
        val ornaments = mutableListOf<Ornament>()
        val marks = mutableListOf<MarginMark>()

        // Where the last surah frame's ink ends: it can spill past its own line when the page is
        // short for its width (the Qur'an tab's card), and the Bismillah below must start after it.
        var frameInkBottom = Float.NEGATIVE_INFINITY
        page.lines.forEach { line ->
            val baseline = y + step * BASELINE
            when (line) {
                is Mushaf.Line.Text -> {
                    val toks = tokens(mushaf, line)
                    if (toks.any { '\u06DE' in it.second }) marks += MarginMark(y + step / 2, sajdah = false)
                    if (toks.any { '\u06E9' in it.second }) marks += MarginMark(y + step / 2, sajdah = true)
                    var measured = toks.map { measurer.measure(it.second, style, softWrap = false) }
                    if (!opening && !line.centered) {
                        // A line short of the edges is filled as print fills it, by drawing letters out,
                        // rather than by opening wide gaps between the words.
                        val short = width - (measured.sumOf { it.size.width } + space * IDEAL_GAP * (toks.size - 1))
                        if (short > 0) {
                            val drawn = Kashida.elongate(toks.map { it.second }, short, kashida, longest = space * 4f)
                            measured = measured.mapIndexed { i, m -> if (drawn[i] == toks[i].second) m else measurer.measure(drawn[i], style, softWrap = false) }
                        }
                    }
                    val sum = measured.sumOf { it.size.width }.toFloat()
                    val natural = sum + space * (toks.size - 1)
                    var scaleX: Float
                    var gap: Float
                    // The whole line's size, below 1 only for a line too long to fit otherwise.
                    var fit = 1f
                    var x: Float
                    if (opening || line.centered) {
                        // Set at its natural size in the middle, as the print sets the opening pages
                        // and a short line that ends a surah (narrowed only if it would overrun the edges).
                        // Its words as close as the rest of the mushaf's.
                        val close = sum + space * IDEAL_GAP * (toks.size - 1)
                        scaleX = if (line.centered) minOf(1f, width / close) else 1f
                        gap = space * IDEAL_GAP * scaleX
                        x = (width + close * scaleX) / 2
                    } else {
                        val joins = (toks.size - 1).toFloat()
                        val tight = sum * SQUEEZE_MAX + space * MIN_GAP * joins
                        val tightest = sum * SQUEEZE_LONG + space * MIN_GAP_LONG * joins
                        if (tightest > width) {
                            // Still too long: the whole line a little smaller, its proportions kept.
                            fit = width / tightest
                            scaleX = SQUEEZE_LONG * fit
                            gap = space * MIN_GAP_LONG * fit
                        } else if (tight > width) {
                            // A long line: narrower and closer, just as far as it needs, both together.
                            val t = (tight - width) / (tight - tightest)
                            scaleX = SQUEEZE_MAX - t * (SQUEEZE_MAX - SQUEEZE_LONG)
                            gap = space * (MIN_GAP - t * (MIN_GAP - MIN_GAP_LONG))
                        } else {
                            scaleX = (width / natural).coerceIn(SQUEEZE_MAX, STRETCH_MAX)
                            gap = if (toks.size > 1) (width - sum * scaleX) / (toks.size - 1) else 0f
                        }
                        x = if (toks.size > 1) width else (width + sum * scaleX) / 2
                    }
                    // Right to left: the first word ends at the right edge.
                    toks.zip(measured).forEach { (tok, m) ->
                        val w = m.size.width * scaleX
                        x -= w
                        words += Placed(m, x, baseline - m.firstBaseline * fit, scaleX, fit, tok.first, Rect(x - gap / 2, y, x + w + gap / 2, y + step))
                        x -= gap
                    }
                }
                is Mushaf.Line.Header -> {
                    // The Complex's framed band across the line, with "سورة" and the name centred in it.
                    val probe = heading(Quran.HEADING_FRAME, 100f)
                    val frameSize = 100f * width / probe.size.width
                    val frame = heading(Quran.HEADING_FRAME, frameSize)
                    // The frame's ink centred in the line, and the name's ink centred in the frame.
                    val frameBaseline = y + step / 2 - inkMiddle(Quran.HEADING_FRAME, frameSize)
                    val frameTop = frameBaseline - frame.firstBaseline
                    ornaments += Ornament(frame, 0f, frameTop, Ink.FRAME)
                    frameInkBottom = frameBaseline + ink(Quran.HEADING_FRAME, frameSize).second
                    val nameSize = size * 1.1f
                    val word = heading(Quran.HEADING_SURAH, nameSize)
                    val name = heading(Quran.headingCodes[line.surah - 1], nameSize)
                    val gap = space * 0.6f
                    val total = word.size.width + gap + name.size.width
                    val left = (width - total) / 2
                    val middle = y + step / 2
                    // The ink of both words together is what the eye centres.
                    val (nameTop, nameBottom) = ink(Quran.headingCodes[line.surah - 1], nameSize)
                    val (wordTop, wordBottom) = ink(Quran.HEADING_SURAH, nameSize)
                    val nameBaseline = middle - (minOf(nameTop, wordTop) + maxOf(nameBottom, wordBottom)) / 2f
                    // "سورة" shares the name's baseline, as the two words of one heading.
                    // Read right to left: "سورة" on the right, the name to its left.
                    ornaments += Ornament(name, left, nameBaseline - name.firstBaseline, Ink.TEXT)
                    ornaments += Ornament(word, left + name.size.width + gap, nameBaseline - word.firstBaseline, Ink.TEXT)
                }
                Mushaf.Line.Basmala -> {
                    // The room it has: its own line, less whatever the frame above spills into it,
                    // with a clear gap. Sized to fit that room (and no wider than 62% of the page),
                    // and centred in it by its ink, not the font's line box, which sits high.
                    val top = maxOf(y + step * 0.07f, frameInkBottom + step * 0.12f)
                    val bottom = y + step * 0.95f
                    val room = (bottom - top).coerceAtLeast(step * 0.4f)
                    val probe = heading(Quran.HEADING_BASMALA, 100f)
                    val (probeTop, probeBottom) = ink(Quran.HEADING_BASMALA, 100f)
                    val byWidth = 100f * width * 0.62f / probe.size.width
                    val byHeight = 100f * room / (probeBottom - probeTop)
                    val bSize = minOf(byWidth, byHeight)
                    val b = heading(Quran.HEADING_BASMALA, bSize)
                    val bBaseline = (top + bottom) / 2 - inkMiddle(Quran.HEADING_BASMALA, bSize)
                    ornaments += Ornament(b, (width - b.size.width) / 2, bBaseline - b.firstBaseline, Ink.TEXT)
                }
            }
            y += step
        }
        return PageLayout(words, ornaments, marks)
    }

    companion object {
        /** A line's words (and ayah numbers), each with its ayah. The digits alone draw the ornamented number. */
        fun tokens(mushaf: Mushaf, line: Mushaf.Line.Text): List<Pair<Int, String>> = line.runs.flatMap { run ->
            val words = if (run.hasWords) (run.from..run.to).map { run.ayah to mushaf.ayahs[run.ayah][it] } else emptyList()
            if (run.end) words + (run.ayah to Quran.arabicDigits(Quran.ref(run.ayah).second)) else words
        }
    }
}
