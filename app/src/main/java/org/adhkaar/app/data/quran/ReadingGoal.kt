package org.adhkaar.app.data.quran

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.ceil

/** What a goal asks for. */
enum class GoalKind {
    /** A number of pages every day, with no end: the habit. */
    DAILY,

    /** A number of pages by an end date. */
    PAGES,

    /** A number of juz (taken as 20 pages each). */
    JUZ,

    /** Chosen portions (surahs, juz, hizb), every page of them. */
    PORTIONS,

    /** The whole Qur'an, a number of times. */
    KHATM,
}

/** How the end of a goal was chosen, so it can be named ("this week", "in Ramadan"). */
enum class GoalSpan { WEEK, MONTH, BEFORE_RAMADAN, RAMADAN, DATE }

/**
 * One reading goal: what to read, from when, by when. One goal is active at a time; it can be
 * ended before it's done, and is then kept in the history with what was read.
 *
 * [amount]: pages a day for [GoalKind.DAILY], pages for PAGES, juz for JUZ, times through for KHATM,
 * unused for PORTIONS.
 * [surahs], [juz], [hizb]: the portions chosen. [pages]: the pages they take (worked out when the
 * goal is set, so no one has to load the mushaf to follow it).
 */
data class ReadingGoal(
    val kind: GoalKind,
    val amount: Int,
    val start: LocalDate,
    val end: LocalDate? = null,
    val span: GoalSpan? = null,
    val surahs: List<Int> = emptyList(),
    val pages: List<IntRange> = emptyList(),
    val juz: List<Int> = emptyList(),
    val hizb: List<Int> = emptyList(),
) {
    /** Pages the whole goal asks for; for a daily goal, the pages of one day. */
    val total: Int
        get() = when (kind) {
            GoalKind.DAILY, GoalKind.PAGES -> amount
            GoalKind.JUZ -> amount * PAGES_PER_JUZ
            GoalKind.KHATM -> amount * Quran.PAGES
            GoalKind.PORTIONS -> pageSet.size
        }

    val pageSet: Set<Int> by lazy { pages.flatMap { it.toList() }.toSet() }

    fun encode(): String = listOf(
        kind.name, amount, start, end ?: "", span?.name ?: "", surahs.joinToString(","),
        pages.joinToString(",") { "${it.first}-${it.last}" }, juz.joinToString(","), hizb.joinToString(","),
    ).joinToString("|")

    companion object {
        const val PAGES_PER_JUZ = 20

        fun decode(s: String): ReadingGoal? = runCatching {
            val f = s.split("|")
            ReadingGoal(
                kind = GoalKind.valueOf(f[0]),
                amount = f[1].toInt(),
                start = LocalDate.parse(f[2]),
                end = f[3].takeIf { it.isNotEmpty() }?.let(LocalDate::parse),
                span = f[4].takeIf { it.isNotEmpty() }?.let(GoalSpan::valueOf),
                surahs = f[5].split(",").mapNotNull { it.toIntOrNull() },
                pages = f[6].split(",").mapNotNull { r -> r.split("-").takeIf { it.size == 2 }?.let { it[0].toInt()..it[1].toInt() } },
                juz = f.getOrNull(7).orEmpty().split(",").mapNotNull { it.toIntOrNull() },
                hizb = f.getOrNull(8).orEmpty().split(",").mapNotNull { it.toIntOrNull() },
            )
        }.getOrNull()

        fun daily(pages: Int, today: LocalDate) = ReadingGoal(GoalKind.DAILY, pages.coerceAtLeast(1), today)
    }
}

/** Where a goal stands on a day. */
data class GoalStatus(
    /** Pages read toward the goal so far, today's included. */
    val done: Int,
    val total: Int,
    /** Today's share: what's left spread over the days left, today's included. */
    val share: Int,
    /** Pages read today toward the goal. */
    val today: Int,
    /** Days left, today's included; null for a daily goal. */
    val daysLeft: Int?,
    /** The goal hasn't begun yet (a Ramadan goal set before Ramadan): days until it does. */
    val startsIn: Int?,
    val complete: Boolean,
    /** The end has passed without the goal being met. */
    val overdue: Boolean,
) {
    val todayLeft: Int get() = (share - today).coerceAtLeast(0)
}

object GoalMath {
    /**
     * The goal on [today], from the reading log ("date|page" entries, one per page read on a day).
     * A page read on two days counts twice toward pages, juz and whole readings, as a second reading
     * should; toward chosen portions each page counts once, since the goal is to read them through.
     */
    fun status(goal: ReadingGoal, log: Set<String>, today: LocalDate): GoalStatus {
        if (goal.kind == GoalKind.DAILY) {
            val read = log.count { it.startsWith("$today|") }
            return GoalStatus(read, goal.amount, goal.amount, read, null, null, read >= goal.amount, false)
        }
        val end = goal.end ?: today
        if (today < goal.start) {
            return GoalStatus(0, goal.total, 0, 0, days(goal.start, end), days(today, goal.start) - 1, false, false)
        }
        val entries = log.mapNotNull { e ->
            val date = runCatching { LocalDate.parse(e.substringBefore('|')) }.getOrNull() ?: return@mapNotNull null
            val page = e.substringAfter('|').toIntOrNull() ?: return@mapNotNull null
            if (date < goal.start || date > end) null else date to page
        }
        val counted = if (goal.kind == GoalKind.PORTIONS) {
            // Each page of the surahs once, on the first day it was read.
            entries.filter { it.second in goal.pageSet }.groupBy { it.second }.map { (_, days) -> days.minOf { it.first } }
        } else {
            entries.map { it.first }
        }
        val done = counted.size.coerceAtMost(goal.total)
        val readToday = counted.count { it == today }
        val before = (counted.size - readToday).coerceAtMost(goal.total)
        val daysLeft = if (today > end) 0 else days(today, end)
        val share = if (daysLeft == 0) 0 else ceil((goal.total - before).coerceAtLeast(0) / daysLeft.toDouble()).toInt()
        val complete = done >= goal.total
        return GoalStatus(done, goal.total, share, readToday, daysLeft, null, complete, !complete && today > end)
    }

    /**
     * How many pages a goal with an end date is behind an even pace, as today begins: what reading
     * evenly from its start would have read by yesterday, less what was read. 0 when on pace,
     * for daily goals, and before it starts.
     */
    fun behind(goal: ReadingGoal, log: Set<String>, today: LocalDate): Int {
        val end = goal.end ?: return 0
        if (goal.kind == GoalKind.DAILY || today <= goal.start || today > end) return 0
        val s = status(goal, log, today)
        val before = s.done - s.today
        val expected = goal.total.toLong() * days(goal.start, today.minusDays(1)) / days(goal.start, end)
        return (expected - before).toInt().coerceAtLeast(0)
    }

    /** Pages a day a goal would ask for, read evenly from [from] to [end]: for the editor's preview. */
    fun pace(total: Int, from: LocalDate, end: LocalDate): Int = ceil(total / days(from, end).toDouble()).toInt()

    /** Days from [from] to [to], both included. */
    fun days(from: LocalDate, to: LocalDate): Int = (ChronoUnit.DAYS.between(from, to) + 1).toInt().coerceAtLeast(0)

    /**
     * The Ramadan that is on or next after [today], first day to last, as [hijriMonth] tells the
     * month of each day (the user's own calendar: moon sighting or offset). Null if none is found
     * within about a year and a half, which a working calendar never does.
     */
    fun ramadan(today: LocalDate, hijriMonth: (LocalDate) -> Int): ClosedRange<LocalDate>? {
        var day = today
        // Already in Ramadan: back to its first day.
        if (hijriMonth(day) == 9) {
            while (hijriMonth(day.minusDays(1)) == 9) day = day.minusDays(1)
        } else {
            var n = 0
            while (hijriMonth(day) != 9) {
                day = day.plusDays(1)
                if (++n > 550) return null
            }
        }
        val first = day
        while (hijriMonth(day.plusDays(1)) == 9) day = day.plusDays(1)
        return first..day
    }
}

/** A goal that was finished or ended, with what was read of it. */
data class GoalRecord(val goal: ReadingGoal, val complete: Boolean, val done: Int, val closed: LocalDate) {
    fun encode() = "${goal.encode()}#$complete#$done#$closed"

    companion object {
        fun decode(s: String): GoalRecord? = runCatching {
            val f = s.split("#")
            GoalRecord(ReadingGoal.decode(f[0])!!, f[1].toBoolean(), f[2].toInt(), LocalDate.parse(f[3]))
        }.getOrNull()
    }
}
