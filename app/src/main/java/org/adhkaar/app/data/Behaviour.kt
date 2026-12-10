package org.adhkaar.app.data

import android.content.Context
import java.time.LocalDate

/**
 * What each morning and evening session was like, kept on the phone only (nothing leaves it), so
 * the app can fit itself to the person. Only what can't be misread is kept: when the reminder rang
 * and when reading began, whether it was opened from the reminder, how many adhkaar were said in
 * full and where reading stopped, breaks taken, adhkaar skipped, and the person's own answer to
 * "how was it?". Never taps or touch patterns.
 */
data class SessionRecord(
    val date: LocalDate,
    val type: SessionType,
    /** Opened by the reminder (it was ringing or waiting), or by the person before it. */
    val fromReminder: Boolean? = null,
    /** Minute of the day the reminder rang. */
    val reminderMinute: Int? = null,
    /** Minute of the day reading began. */
    val startMinute: Int? = null,
    /** Minute of the day the set was finished. */
    val endMinute: Int? = null,
    val breaks: Int = 0,
    val done: Int = 0,
    val total: Int = 0,
    /** The dhikr reading was on when it last stopped, if the set wasn't finished. */
    val stoppedAt: String? = null,
    val skipped: Set<String> = emptySet(),
    val feel: Feel? = null,
) {
    val finished get() = endMinute != null

    fun encode(): String = listOf(
        date, type.key, fromReminder?.let { if (it) "1" else "0" } ?: "", reminderMinute ?: "", startMinute ?: "", endMinute ?: "",
        breaks, done, total, stoppedAt ?: "", skipped.joinToString(","), feel?.name ?: "",
    ).joinToString("|")

    companion object {
        fun decode(line: String): SessionRecord? = runCatching {
            val p = line.split("|")
            SessionRecord(
                date = LocalDate.parse(p[0]),
                type = SessionType.fromKey(p[1])!!,
                fromReminder = p[2].takeIf { it.isNotEmpty() }?.let { it == "1" },
                reminderMinute = p[3].toIntOrNull(),
                startMinute = p[4].toIntOrNull(),
                endMinute = p[5].toIntOrNull(),
                breaks = p[6].toInt(),
                done = p[7].toInt(),
                total = p[8].toInt(),
                stoppedAt = p[9].takeIf { it.isNotEmpty() },
                skipped = p[10].split(",").filter { it.isNotEmpty() }.toSet(),
                feel = p[11].takeIf { it.isNotEmpty() }?.let { Feel.valueOf(it) },
            )
        }.getOrNull()
    }
}

/** The person's own word on a session: the most reliable signal there is. */
enum class Feel { EASY, RIGHT, HEAVY }

/** What the records say. Pure, for tests. */
object Behaviour {
    /** A pattern counts only when it has happened this many times. */
    const val REPEATS = 3
    const val LOOK_BACK_DAYS = 14L
    const val CHECK_IN_EVERY_DAYS = 7L

    /**
     * The adhkaar that are hard for this person: reading stopped at, or skipped, on at least
     * [REPEATS] different days in the last [LOOK_BACK_DAYS]. They come later as a set grows.
     */
    fun hard(records: List<SessionRecord>, today: LocalDate): Set<String> {
        val recent = records.filter { !it.date.isBefore(today.minusDays(LOOK_BACK_DAYS)) }
        val counts = HashMap<String, Int>()
        recent.forEach { r -> (r.skipped + listOfNotNull(r.stoppedAt.takeIf { !r.finished })).forEach { counts[it] = (counts[it] ?: 0) + 1 } }
        return counts.filterValues { it >= REPEATS }.keys
    }

    /**
     * How far to move [type]'s reminder so it meets the time the person really reads: the median
     * gap between the ring and the start, over at least 5 of the last 10 sessions read, when
     * it's 30 minutes or more and most gaps lean the same way. Rounded to 5 minutes; null to leave it.
     */
    fun reminderShift(records: List<SessionRecord>, type: SessionType): Int? {
        val gaps = records.filter { it.type == type && it.reminderMinute != null && it.startMinute != null && it.done > 0 }
            .sortedByDescending { it.date }.take(10)
            .map { it.startMinute!! - it.reminderMinute!! }
        if (gaps.size < 5) return null
        val median = gaps.sorted()[gaps.size / 2]
        if (kotlin.math.abs(median) < 30) return null
        val sameWay = gaps.count { (it > 0) == (median > 0) && kotlin.math.abs(it) >= 15 }
        if (sameWay * 10 < gaps.size * 7) return null
        return (median / 5) * 5
    }

    /** What a week of a session says about its length. */
    enum class Verdict { LIGHTER, MORE }

    /** How many signals a verdict needs, and the share that must agree. */
    const val VERDICT_SIGNALS = 5
    const val VERDICT_SHARE = 0.6

    /**
     * The past week of [type] read as one: each day's answer ("easy", "too much"), or, when it
     * wasn't answered, a session left halfway or missed (both "too much"). A finished session with
     * no answer says nothing. Days before the first record aren't counted. With [VERDICT_SIGNALS]
     * or more and most agreeing: lighter, or more. [done] says whether a day's set was finished.
     */
    fun verdict(records: List<SessionRecord>, type: SessionType, today: LocalDate, done: (LocalDate) -> Boolean): Verdict? {
        val mine = records.filter { it.type == type }
        val first = mine.minOfOrNull { it.date } ?: return null
        val signals = (0L..7L).map { today.minusDays(it) }.filter { !it.isBefore(first) }.mapNotNull { day ->
            val r = mine.firstOrNull { it.date == day }
            when {
                r?.feel != null -> r.feel
                done(day) -> null
                day == today -> null
                else -> Feel.HEAVY
            }
        }
        if (signals.size < VERDICT_SIGNALS) return null
        val heavy = signals.count { it == Feel.HEAVY }.toDouble() / signals.size
        val easy = signals.count { it == Feel.EASY }.toDouble() / signals.size
        return when {
            heavy >= VERDICT_SHARE -> Verdict.LIGHTER
            easy >= VERDICT_SHARE -> Verdict.MORE
            else -> null
        }
    }

    /** Breaks in at least [REPEATS] of the last 5 sessions of [type]: the set may be too long. */
    fun pausesOften(records: List<SessionRecord>, type: SessionType): Boolean =
        records.filter { it.type == type }.sortedByDescending { it.date }.take(5).count { it.breaks > 0 } >= REPEATS

    /** The usual minute of the day [type] is read at (the median start), from at least 3 sessions. */
    fun usualMinute(records: List<SessionRecord>, type: SessionType): Int? =
        records.filter { it.type == type && it.startMinute != null && it.done > 0 }.map { it.startMinute!! }
            .takeIf { it.size >= 3 }?.sorted()?.let { it[it.size / 2] }
}

/** The records, in their own preferences, about four months of them. */
class BehaviourStore private constructor(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("behaviour", Context.MODE_PRIVATE)

    private fun key(type: SessionType, date: LocalDate) = "r_${type.key}_$date"

    fun get(type: SessionType, date: LocalDate): SessionRecord =
        prefs.getString(key(type, date), null)?.let(SessionRecord::decode) ?: SessionRecord(date, type)

    fun update(type: SessionType, date: LocalDate, change: (SessionRecord) -> SessionRecord) {
        val next = change(get(type, date))
        prefs.edit().putString(key(type, date), next.encode()).apply()
    }

    fun recent(today: LocalDate = LocalDate.now(), days: Long = 120): List<SessionRecord> {
        val from = today.minusDays(days)
        val all = prefs.all.filterKeys { it.startsWith("r_") }.values.mapNotNull { (it as? String)?.let(SessionRecord::decode) }
        // Prune what has aged out.
        val old = all.filter { it.date.isBefore(from) }
        if (old.isNotEmpty()) prefs.edit().apply { old.forEach { remove(key(it.type, it.date)) } }.apply()
        return all.filter { !it.date.isBefore(from) }
    }

    /** Whether to ask "how was it?" today: at most once a week. */
    fun checkInDue(today: LocalDate = LocalDate.now()): Boolean =
        prefs.getString("checked_in", null)?.let { LocalDate.parse(it).plusDays(Behaviour.CHECK_IN_EVERY_DAYS).isAfter(today) } != true

    fun checkedIn(today: LocalDate = LocalDate.now()) = prefs.edit().putString("checked_in", today.toString()).apply()

    /** A suggestion answered (taken or turned down) isn't made again for a fortnight. */
    fun suggestionQuiet(id: String, today: LocalDate = LocalDate.now()): Boolean =
        prefs.getString("quiet_$id", null)?.let { LocalDate.parse(it).plusDays(14).isAfter(today) } == true

    fun quiet(id: String, today: LocalDate = LocalDate.now()) = prefs.edit().putString("quiet_$id", today.toString()).apply()

    companion object {
        @Volatile private var instance: BehaviourStore? = null
        fun get(context: Context): BehaviourStore = instance ?: synchronized(this) { instance ?: BehaviourStore(context).also { instance = it } }
    }
}
