package org.adhkaar.app.data.quran

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * One surah being memorised, or memorised. [learned]: its ayahs (1-based) learned so far, in
 * order from the first. Once all are learned it is memorised ([memorised] is the day), and it
 * comes back for review on [due], further apart each time it is held ([stage]).
 */
data class HifzSurah(
    val surah: Int,
    val learned: Int,
    val added: LocalDate,
    val memorised: LocalDate? = null,
    val stage: Int = 0,
    val due: LocalDate? = null,
    val reviewed: LocalDate? = null,
    val reviews: Int = 0,
    val lapses: Int = 0,
    /** Last day it was recited in a prayer, and how many times it has been. */
    val prayed: LocalDate? = null,
    val prayers: Int = 0,
    /** Reviews answered "Held it". */
    val held: Int = 0,
) {
    val ayahs: Int get() = Quran.ayahCounts[surah - 1]
    val done: Boolean get() = memorised != null

    fun encode() = listOf(surah, learned, added, memorised ?: "", stage, due ?: "", reviewed ?: "", reviews, lapses, prayed ?: "", prayers, held).joinToString("|")

    companion object {
        fun decode(s: String): HifzSurah? = runCatching {
            val f = s.split("|")
            fun date(i: Int) = f.getOrNull(i)?.takeIf { it.isNotEmpty() }?.let(LocalDate::parse)
            fun int(i: Int) = f.getOrNull(i)?.toIntOrNull() ?: 0
            HifzSurah(f[0].toInt(), f[1].toInt(), LocalDate.parse(f[2]), date(3), f[4].toInt(), date(5), date(6), f[7].toInt(), f[8].toInt(), date(9), int(10), int(11))
        }.getOrNull()
    }
}

/** A memorisation goal: a set of surahs, from a day, with or without a day to finish by. */
data class HifzGoal(val target: Hifz.Target, val started: LocalDate, val by: LocalDate? = null) {
    fun encode() = listOf(target.name, started, by ?: "").joinToString("|")

    companion object {
        fun decode(s: String): HifzGoal? = runCatching {
            val f = s.split("|")
            HifzGoal(Hifz.Target.valueOf(f[0]), LocalDate.parse(f[1]), f.getOrNull(2)?.takeIf { it.isNotEmpty() }?.let(LocalDate::parse))
        }.getOrNull()
    }
}

/** A goal reached, told back: when, how long, and how it was kept along the way. */
data class HifzReport(
    val target: Hifz.Target,
    val started: LocalDate,
    val finished: LocalDate,
    val days: Int,
    val surahs: Int,
    val ayahs: Int,
    val reviews: Int,
    val held: Int,
    val prayers: Int,
) {
    fun encode() = listOf(target.name, started, finished, days, surahs, ayahs, reviews, held, prayers).joinToString("|")

    companion object {
        fun decode(s: String): HifzReport? = runCatching {
            val f = s.split("|")
            HifzReport(Hifz.Target.valueOf(f[0]), LocalDate.parse(f[1]), LocalDate.parse(f[2]), f[3].toInt(), f[4].toInt(), f[5].toInt(), f[6].toInt(), f[7].toInt(), f[8].toInt())
        }.getOrNull()
    }
}

/**
 * Memorising, and keeping what was memorised. Pure, so it can be unit tested.
 *
 * A surah is learned an ayah at a time, in order. Once whole, it comes back for review: the next
 * day, then further apart each time it is held ([INTERVALS]). Held with slips, it comes back
 * sooner; forgotten, it starts the climb again. What is memorised is never taken away: it only
 * comes back more often.
 */
object Hifz {
    /** Days until the next review, by stage. */
    val INTERVALS = listOf(1, 3, 7, 14, 30, 60, 120)

    enum class Recall { STRONG, SLIPS, FORGOT }

    /** A surah to start: learning from its first ayah, or already known (straight to review). */
    fun start(surah: Int, known: Boolean, today: LocalDate): HifzSurah {
        val fresh = HifzSurah(surah, 0, today)
        // Known already: checked again in three days, then outward like any other.
        return if (known) fresh.copy(learned = fresh.ayahs, memorised = today, stage = 1, due = today.plusDays(INTERVALS[1].toLong())) else fresh
    }

    /** The next ayah was learned; the last one makes the surah memorised, due again tomorrow. */
    fun learned(s: HifzSurah, today: LocalDate): HifzSurah {
        if (s.done) return s
        val learned = (s.learned + 1).coerceAtMost(s.ayahs)
        return if (learned == s.ayahs) s.copy(learned = learned, memorised = today, stage = 0, due = today.plusDays(INTERVALS[0].toLong()))
        else s.copy(learned = learned)
    }

    /** A review: held, it climbs a stage; with slips, a stage down and back in a day; forgotten, from the start. */
    fun reviewed(s: HifzSurah, recall: Recall, today: LocalDate): HifzSurah {
        val stage = when (recall) {
            Recall.STRONG -> (s.stage + 1).coerceAtMost(INTERVALS.lastIndex)
            Recall.SLIPS -> (s.stage - 1).coerceAtLeast(0)
            Recall.FORGOT -> 0
        }
        val days = if (recall == Recall.STRONG) INTERVALS[stage] else 1
        return s.copy(
            stage = stage, due = today.plusDays(days.toLong()), reviewed = today, reviews = s.reviews + 1,
            lapses = s.lapses + if (recall == Recall.FORGOT) 1 else 0,
            held = s.held + if (recall == Recall.STRONG) 1 else 0,
        )
    }

    /**
     * Recited in a prayer. Reciting from memory in salah, with no page to lean on, is a real
     * test: when a review has come, it counts as one held. Otherwise it is only kept count of.
     */
    fun prayed(s: HifzSurah, today: LocalDate): HifzSurah {
        if (!s.done || s.prayed == today) return s
        val counted = s.copy(prayed = today, prayers = s.prayers + 1)
        return if (s.due != null && !s.due.isAfter(today)) reviewed(counted, Recall.STRONG, today) else counted
    }

    /**
     * Surahs to recite in today's prayers, to keep them fresh between reviews: those longest since
     * a prayer, then the least firmly held. Not those due (they are reviewed, or recited in salah,
     * from the review list), nor al-Fatihah, which every prayer has already.
     */
    fun forPrayer(all: List<HifzSurah>, today: LocalDate, n: Int = 2): List<Int> =
        all.filter { it.done && it.surah != 1 && (it.due == null || it.due.isAfter(today)) }
            .sortedWith(
                compareBy<HifzSurah> { it.prayed ?: LocalDate.MIN }
                    .thenBy { strength(it, today) }
                    .thenByDescending { it.surah },
            )
            .take(n).map { it.surah }

    /** A set of surahs to memorise, learned traditionally from the last surah back. */
    enum class Target(val surahs: IntRange) {
        LAST_TEN(105..114), JUZ_AMMA(78..114), JUZ_TABARAK(67..77);

        val ayahs: Int get() = surahs.sumOf { Quran.ayahCounts[it - 1] }
    }

    /** How far a goal has come: ayahs held (learned, or the whole of a memorised surah) and surahs memorised. */
    fun progress(goal: HifzGoal, all: List<HifzSurah>): Pair<Int, Int> {
        val mine = all.filter { it.surah in goal.target.surahs }
        return mine.sumOf { if (it.done) it.ayahs else it.learned } to mine.count { it.done }
    }

    /** The surah to work on next: one being learned, else the last not yet begun (An-Nas first, going back). */
    fun nextFor(goal: HifzGoal, all: List<HifzSurah>): Int? {
        val bySurah = all.associateBy { it.surah }
        val surahs = goal.target.surahs.reversed()
        return surahs.firstOrNull { bySurah[it]?.let { s -> !s.done } == true } ?: surahs.firstOrNull { it !in bySurah }
    }

    /** Ayahs a day to finish by the goal's date, or null with no date (or when it has passed). */
    fun pace(goal: HifzGoal, all: List<HifzSurah>, today: LocalDate): Int? {
        val by = goal.by ?: return null
        val days = ChronoUnit.DAYS.between(today, by).toInt() + 1
        if (days <= 0) return null
        val left = goal.target.ayahs - progress(goal, all).first
        return ((left + days - 1) / days).coerceAtLeast(1)
    }

    /** The goal reached: its report, or null while a surah in it is not yet memorised. */
    fun report(goal: HifzGoal, all: List<HifzSurah>): HifzReport? {
        val mine = all.filter { it.surah in goal.target.surahs && it.done }
        if (mine.size < goal.target.surahs.count()) return null
        val finished = mine.maxOf { it.memorised!! }
        return HifzReport(
            goal.target, goal.started, finished, ChronoUnit.DAYS.between(goal.started, finished).toInt() + 1,
            mine.size, goal.target.ayahs, mine.sumOf { it.reviews }, mine.sumOf { it.held }, mine.sumOf { it.prayers },
        )
    }


    /** Memorised surahs whose review has come, the longest waiting first. */
    fun due(all: List<HifzSurah>, today: LocalDate): List<HifzSurah> =
        all.filter { it.done && it.due != null && !it.due.isAfter(today) }.sortedBy { it.due }

    /**
     * How firmly a surah is held, 0..1: its stage, fading as a review goes overdue (a surah left
     * twice its interval past due is back near the start). For the archive's marks.
     */
    fun strength(s: HifzSurah, today: LocalDate): Float {
        if (!s.done) return 0f
        val base = (s.stage + 1f) / INTERVALS.size
        val due = s.due ?: return base
        val late = ChronoUnit.DAYS.between(due, today).coerceAtLeast(0)
        val interval = INTERVALS[s.stage].toFloat()
        return (base * (1f - (late / (interval * 2f)).coerceAtMost(0.8f))).coerceIn(0.05f, 1f)
    }

    /** Days until a surah's next review (0 today, negative when overdue), or null when not memorised. */
    fun daysUntil(s: HifzSurah, today: LocalDate): Int? = s.due?.let { ChronoUnit.DAYS.between(today, it).toInt() }

    /** Which words of an ayah to hide at a step of learning: none, every other one, or all. */
    fun hidden(words: Int, step: Step): Set<Int> = when (step) {
        Step.READ -> emptySet()
        Step.HALF -> (0 until words).filter { it % 2 == 1 }.toSet()
        Step.HINTS, Step.BLANK -> (0 until words).toSet()
    }

    /** Learning an ayah: read it, then half the words go, then only first letters, then nothing. */
    enum class Step { READ, HALF, HINTS, BLANK }
}

/** What has been memorised and what is being learned, kept on the phone. */
class HifzStore private constructor(context: Context) {
    private val prefs: SharedPreferences = context.applicationContext.getSharedPreferences("hifz", Context.MODE_PRIVATE)

    private val state = MutableStateFlow(read())
    /** Every surah started, in the order started. */
    val surahs: StateFlow<List<HifzSurah>> = state.asStateFlow()

    private val reminderState = MutableStateFlow(prefs.getBoolean(KEY_REMINDER, true))
    /** A quiet evening note when a review is due and not done. */
    val reminder: StateFlow<Boolean> = reminderState.asStateFlow()

    private val goalState = MutableStateFlow(prefs.getString(KEY_GOAL, null)?.let(HifzGoal::decode))
    /** The goal being worked towards, if one is set. */
    val goal: StateFlow<HifzGoal?> = goalState.asStateFlow()

    private val reachedState = MutableStateFlow(prefs.getString(KEY_REACHED, "")!!.split("\n").mapNotNull(HifzReport::decode))
    /** Goals reached, oldest first. */
    val reached: StateFlow<List<HifzReport>> = reachedState.asStateFlow()

    fun of(surah: Int): HifzSurah? = state.value.firstOrNull { it.surah == surah }

    fun setGoal(goal: HifzGoal?) {
        prefs.edit().putString(KEY_GOAL, goal?.encode()).apply()
        goalState.value = goal
    }

    /** The goal reached: its report kept, and the goal cleared for the next. */
    fun close(report: HifzReport) {
        val list = reachedState.value + report
        prefs.edit().putString(KEY_REACHED, list.joinToString("\n") { it.encode() }).remove(KEY_GOAL).apply()
        reachedState.value = list
        goalState.value = null
    }

    /** Today's surahs for the prayers: chosen once a day, so they hold still as they are recited. */
    fun forPrayer(today: LocalDate): List<Int> {
        val held = state.value.filter { it.done }.map { it.surah }.toSet()
        val saved = prefs.getString(KEY_PRAYER, null)?.split("|")
        if (saved != null && saved[0] == today.toString()) {
            val picks = saved.getOrNull(1).orEmpty().split(",").mapNotNull(String::toIntOrNull).filter { it in held }
            if (picks.isNotEmpty() || held.isEmpty()) return picks
        }
        val picks = Hifz.forPrayer(state.value, today)
        prefs.edit().putString(KEY_PRAYER, "$today|${picks.joinToString(",")}").apply()
        return picks
    }

    fun put(s: HifzSurah) = save(state.value.filter { it.surah != s.surah } + s)

    fun remove(surah: Int) = save(state.value.filter { it.surah != surah })

    fun setReminder(on: Boolean) {
        prefs.edit().putBoolean(KEY_REMINDER, on).apply()
        reminderState.value = on
    }

    private fun save(list: List<HifzSurah>) {
        prefs.edit().putString(KEY_SURAHS, list.joinToString("\n") { it.encode() }).apply()
        state.value = list
    }

    private fun read(): List<HifzSurah> = prefs.getString(KEY_SURAHS, "")!!.split("\n").mapNotNull(HifzSurah::decode)

    companion object {
        private const val KEY_SURAHS = "surahs"
        private const val KEY_REMINDER = "reminder"
        private const val KEY_GOAL = "goal"
        private const val KEY_REACHED = "reached"
        private const val KEY_PRAYER = "prayer"

        @Volatile private var instance: HifzStore? = null

        fun get(context: Context): HifzStore = instance ?: synchronized(this) {
            instance ?: HifzStore(context).also { instance = it }
        }
    }
}
