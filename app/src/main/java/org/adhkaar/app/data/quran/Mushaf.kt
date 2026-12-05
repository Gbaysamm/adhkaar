package org.adhkaar.app.data.quran

import android.content.Context

/**
 * The Madinah mushaf (1421 AH print) page by page, line by line, as the King Fahd Glorious Qur'an
 * Printing Complex set it, recovered from its page fonts by tools/quran/build.py into assets/quran/:
 *  * quran.txt: the Uthmanic Hafs text, one ayah per line (6236), in order.
 *  * mushaf.txt: every page's lines. "P590" starts a page, "H85" is surah 85's heading, "B" the
 *    basmala, and "L 5908:0-8e 5909:0-2" a line of text: ayah 5908 (0-based, in order) words 0–8
 *    then its number, then ayah 5909 words 0–2. A run with no words ("5911:e") is a number alone.
 *    "C" in place of "L" is a line the print centres at its natural width instead of filling it
 *    (the last line of some surahs). Pages have 15 lines, but for the opening two, which have 8; a
 *    heading may end one page with its basmala starting the next.
 */
@androidx.compose.runtime.Stable
class Mushaf private constructor(val ayahs: List<List<String>>, val pages: List<Page>) {
    /** One run of a line: words [from]..[to] of one ayah, and its number after them when [end]. */
    data class Run(val ayah: Int, val from: Int, val to: Int, val end: Boolean) {
        val hasWords get() = from >= 0
    }

    sealed interface Line {
        data class Header(val surah: Int) : Line
        data object Basmala : Line
        /** [centered]: set at its natural width in the middle of the line, as the print sets a short line. */
        data class Text(val runs: List<Run>, val centered: Boolean = false) : Line
    }

    /** [number] is 1-based, as printed. */
    data class Page(val number: Int, val lines: List<Line>) {
        /** Ayahs whose words (or number) are on this page, in order. */
        val ayahIndices: List<Int> by lazy { lines.filterIsInstance<Line.Text>().flatMap { l -> l.runs.map { it.ayah } }.distinct() }
    }

    /** The page an ayah (0-based index) begins on. */
    fun pageOfAyah(index: Int): Int = pageStarts[index]

    private val pageStarts: IntArray by lazy {
        val out = IntArray(ayahs.size)
        val seen = BooleanArray(ayahs.size)
        pages.forEach { page ->
            page.ayahIndices.forEach { if (!seen[it]) { seen[it] = true; out[it] = page.number } }
        }
        out
    }

    fun pageOfSurah(surah: Int): Int = pageOfAyah(Quran.firstAyah(surah))

    fun pageOfJuz(juz: Int): Int = pageOfAyah(Quran.index(Quran.juzStarts[juz - 1].first, Quran.juzStarts[juz - 1].second))

    /**
     * The pages ayahs [from] up to (not including) [until] are on, as 0-based indices; [until] past
     * the last ayah runs to the end. The page [until] begins on counts when the part ends partway down it.
     */
    fun pagesOfAyahs(from: Int, until: Int): IntRange {
        val first = pageOfAyah(from)
        if (until >= ayahs.size) return first..Quran.PAGES
        val next = pageOfAyah(until)
        val last = if (pages[next - 1].ayahIndices.first() == until) next - 1 else next
        return first..last.coerceAtLeast(first)
    }

    fun pagesOfSurah(surah: Int): IntRange =
        pagesOfAyahs(Quran.firstAyah(surah), if (surah == 114) ayahs.size else Quran.firstAyah(surah + 1))

    fun pagesOfJuz(juz: Int): IntRange = pagesOfAyahs(Quran.index(Quran.juzStarts[juz - 1].first, Quran.juzStarts[juz - 1].second), if (juz == 30) ayahs.size else Quran.index(Quran.juzStarts[juz].first, Quran.juzStarts[juz].second))

    fun pagesOfHizb(hizb: Int): IntRange = pagesOfAyahs(Quran.index(Quran.hizbStarts[hizb - 1].first, Quran.hizbStarts[hizb - 1].second), if (hizb == 60) ayahs.size else Quran.index(Quran.hizbStarts[hizb].first, Quran.hizbStarts[hizb].second))

    /** The juz the page's first ayah is in, as the page's heading shows it. */
    fun juzOfPage(page: Int): Int = Quran.juzOf(pages[page - 1].ayahIndices.first())

    /** The surahs on a page, in order. */
    fun surahsOfPage(page: Int): List<Int> = pages[page - 1].ayahIndices.map { Quran.ref(it).first }.distinct()

    companion object {
        @Volatile private var cached: Mushaf? = null

        fun get(context: Context): Mushaf = cached ?: synchronized(this) {
            cached ?: load(context).also { cached = it }
        }

        private fun load(context: Context): Mushaf {
            val assets = context.applicationContext.assets
            val ayahs = assets.open("quran/quran.txt").bufferedReader().useLines { lines ->
                lines.filter { it.isNotBlank() }.map { it.split(' ').filter(String::isNotEmpty) }.toList()
            }
            val pages = mutableListOf<Page>()
            var number = 0
            var lines = mutableListOf<Line>()
            assets.open("quran/mushaf.txt").bufferedReader().useLines { all ->
                all.forEach { raw ->
                    when {
                        raw.startsWith("P") -> {
                            if (number > 0) pages += Page(number, lines)
                            number = raw.substring(1).toInt()
                            lines = mutableListOf()
                        }
                        raw.startsWith("H") -> lines += Line.Header(raw.substring(1).toInt())
                        raw == "B" -> lines += Line.Basmala
                        raw.startsWith("L ") || raw.startsWith("C ") ->
                            lines += Line.Text(raw.substring(2).split(' ').map(::parseRun), centered = raw[0] == 'C')
                    }
                }
            }
            if (number > 0) pages += Page(number, lines)
            return Mushaf(ayahs, pages)
        }

        private fun parseRun(token: String): Run {
            val ayah = token.substringBefore(':').toInt()
            var rest = token.substringAfter(':')
            val end = rest.endsWith("e")
            if (end) rest = rest.dropLast(1)
            if (rest.isEmpty()) return Run(ayah, -1, -1, end)
            return Run(ayah, rest.substringBefore('-').toInt(), rest.substringAfter('-').toInt(), end)
        }
    }
}

/** Surahs, ayah numbering and juz. Pure, so it can be unit tested. */
object Quran {
    const val PAGES = 604
    const val AYAHS = 6236

    val ayahCounts = intArrayOf(
        7, 286, 200, 176, 120, 165, 206, 75, 129, 109, 123, 111, 43, 52, 99, 128, 111, 110, 98, 135, 112, 78, 118, 64, 77,
        227, 93, 88, 69, 60, 34, 30, 73, 54, 45, 83, 182, 88, 75, 85, 54, 53, 89, 59, 37, 35, 38, 29, 18, 45, 60, 49, 62, 55,
        78, 96, 29, 22, 24, 13, 14, 11, 11, 18, 12, 12, 30, 52, 52, 44, 28, 28, 20, 56, 40, 31, 50, 40, 46, 42, 29, 19, 36, 25,
        22, 17, 19, 26, 30, 20, 15, 21, 11, 8, 8, 19, 5, 8, 8, 11, 11, 8, 3, 9, 5, 4, 7, 3, 6, 3, 5, 4, 5, 6,
    )

    private val firstIndex = IntArray(114).also { out -> var sum = 0; for (i in 0 until 114) { out[i] = sum; sum += ayahCounts[i] } }

    /** 0-based index of the first ayah of [surah] (1-based). */
    fun firstAyah(surah: Int) = firstIndex[surah - 1]

    fun index(surah: Int, ayah: Int) = firstIndex[surah - 1] + ayah - 1

    /** (surah, ayah), both 1-based, of a 0-based ayah index. */
    fun ref(index: Int): Pair<Int, Int> {
        val s = firstIndex.indexOfLast { it <= index }
        return (s + 1) to (index - firstIndex[s] + 1)
    }

    /** Where each juz begins, as (surah, ayah). */
    val juzStarts = listOf(
        1 to 1, 2 to 142, 2 to 253, 3 to 93, 4 to 24, 4 to 148, 5 to 82, 6 to 111, 7 to 88, 8 to 41,
        9 to 93, 11 to 6, 12 to 53, 15 to 1, 17 to 1, 18 to 75, 21 to 1, 23 to 1, 25 to 21, 27 to 56,
        29 to 46, 33 to 31, 36 to 28, 39 to 32, 41 to 47, 46 to 1, 51 to 31, 58 to 1, 67 to 1, 78 to 1,
    )

    /** Where each of the 60 hizb begins, as (surah, ayah): two to a juz (from Quran.com's data). */
    val hizbStarts = listOf(
        1 to 1, 2 to 75, 2 to 142, 2 to 203, 2 to 253, 3 to 15, 3 to 93, 3 to 171, 4 to 24, 4 to 88,
        4 to 148, 5 to 27, 5 to 82, 6 to 36, 6 to 111, 7 to 1, 7 to 88, 7 to 171, 8 to 41, 9 to 34,
        9 to 93, 10 to 26, 11 to 6, 11 to 84, 12 to 53, 13 to 19, 15 to 1, 16 to 51, 17 to 1, 17 to 99,
        18 to 75, 20 to 1, 21 to 1, 22 to 1, 23 to 1, 24 to 21, 25 to 21, 26 to 111, 27 to 56, 28 to 51,
        29 to 46, 31 to 22, 33 to 31, 34 to 24, 36 to 28, 37 to 145, 39 to 32, 40 to 41, 41 to 47, 43 to 24,
        46 to 1, 48 to 18, 51 to 31, 55 to 1, 58 to 1, 62 to 1, 67 to 1, 72 to 1, 78 to 1, 87 to 1,
    )

    fun juzOf(index: Int): Int = juzStarts.indexOfLast { index(it.first, it.second) <= index } + 1

    /**
     * Where each surah's name is in the Complex's heading font (QCF2BSML): 0x5D for al-Fatihah on,
     * skipping the three codes the font leaves empty.
     */
    val headingCodes: IntArray = ((0x5D..0x7F) + (0xA0..0xF1)).filter { it !in setOf(0xA0, 0xAD, 0xB7) }.toIntArray()
        .also { check(it.size == 114) }

    /** "سورة" in the heading font, the heading's frame, and the basmala. */
    const val HEADING_SURAH = 0x5C
    const val HEADING_FRAME = 0xF2
    const val HEADING_BASMALA = 0xF3

    /** Surah names in Arabic, for lists. */
    val arabicNames = listOf(
        "الفاتحة", "البقرة", "آل عمران", "النساء", "المائدة", "الأنعام", "الأعراف", "الأنفال", "التوبة", "يونس",
        "هود", "يوسف", "الرعد", "إبراهيم", "الحجر", "النحل", "الإسراء", "الكهف", "مريم", "طه",
        "الأنبياء", "الحج", "المؤمنون", "النور", "الفرقان", "الشعراء", "النمل", "القصص", "العنكبوت", "الروم",
        "لقمان", "السجدة", "الأحزاب", "سبأ", "فاطر", "يس", "الصافات", "ص", "الزمر", "غافر",
        "فصلت", "الشورى", "الزخرف", "الدخان", "الجاثية", "الأحقاف", "محمد", "الفتح", "الحجرات", "ق",
        "الذاريات", "الطور", "النجم", "القمر", "الرحمن", "الواقعة", "الحديد", "المجادلة", "الحشر", "الممتحنة",
        "الصف", "الجمعة", "المنافقون", "التغابن", "الطلاق", "التحريم", "الملك", "القلم", "الحاقة", "المعارج",
        "نوح", "الجن", "المزمل", "المدثر", "القيامة", "الإنسان", "المرسلات", "النبأ", "النازعات", "عبس",
        "التكوير", "الانفطار", "المطففين", "الانشقاق", "البروج", "الطارق", "الأعلى", "الغاشية", "الفجر", "البلد",
        "الشمس", "الليل", "الضحى", "الشرح", "التين", "العلق", "القدر", "البينة", "الزلزلة", "العاديات",
        "القارعة", "التكاثر", "العصر", "الهمزة", "الفيل", "قريش", "الماعون", "الكوثر", "الكافرون", "النصر",
        "المسد", "الإخلاص", "الفلق", "الناس",
    )

    /** Surah names in Latin letters, for lists and for readers who don't read Arabic yet. */
    val latinNames = listOf(
        "Al-Fatihah", "Al-Baqarah", "Al ʿImran", "An-Nisaʾ", "Al-Maʾidah", "Al-Anʿam", "Al-Aʿraf", "Al-Anfal", "At-Tawbah", "Yunus",
        "Hud", "Yusuf", "Ar-Raʿd", "Ibrahim", "Al-Hijr", "An-Nahl", "Al-Israʾ", "Al-Kahf", "Maryam", "Ta-Ha",
        "Al-Anbiyaʾ", "Al-Hajj", "Al-Muʾminun", "An-Nur", "Al-Furqan", "Ash-Shuʿaraʾ", "An-Naml", "Al-Qasas", "Al-ʿAnkabut", "Ar-Rum",
        "Luqman", "As-Sajdah", "Al-Ahzab", "Sabaʾ", "Fatir", "Ya-Sin", "As-Saffat", "Sad", "Az-Zumar", "Ghafir",
        "Fussilat", "Ash-Shura", "Az-Zukhruf", "Ad-Dukhan", "Al-Jathiyah", "Al-Ahqaf", "Muhammad", "Al-Fath", "Al-Hujurat", "Qaf",
        "Adh-Dhariyat", "At-Tur", "An-Najm", "Al-Qamar", "Ar-Rahman", "Al-Waqiʿah", "Al-Hadid", "Al-Mujadilah", "Al-Hashr", "Al-Mumtahanah",
        "As-Saff", "Al-Jumuʿah", "Al-Munafiqun", "At-Taghabun", "At-Talaq", "At-Tahrim", "Al-Mulk", "Al-Qalam", "Al-Haqqah", "Al-Maʿarij",
        "Nuh", "Al-Jinn", "Al-Muzzammil", "Al-Muddaththir", "Al-Qiyamah", "Al-Insan", "Al-Mursalat", "An-Nabaʾ", "An-Naziʿat", "ʿAbasa",
        "At-Takwir", "Al-Infitar", "Al-Mutaffifin", "Al-Inshiqaq", "Al-Buruj", "At-Tariq", "Al-Aʿla", "Al-Ghashiyah", "Al-Fajr", "Al-Balad",
        "Ash-Shams", "Al-Layl", "Ad-Duha", "Ash-Sharh", "At-Tin", "Al-ʿAlaq", "Al-Qadr", "Al-Bayyinah", "Az-Zalzalah", "Al-ʿAdiyat",
        "Al-Qariʿah", "At-Takathur", "Al-ʿAsr", "Al-Humazah", "Al-Fil", "Quraysh", "Al-Maʿun", "Al-Kawthar", "Al-Kafirun", "An-Nasr",
        "Al-Masad", "Al-Ikhlas", "Al-Falaq", "An-Nas",
    )

    /** Arabic-Indic digits, as the mushaf numbers pages and juz. */
    fun arabicDigits(n: Int): String = n.toString().map { c -> '٠' + (c - '0') }.joinToString("")
}
