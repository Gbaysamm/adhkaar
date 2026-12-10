package org.adhkaar.app.data

import android.content.Context
import androidx.annotation.VisibleForTesting
import org.adhkaar.app.data.quran.Quran

/**
 * Milestones: the streak lengths marked on the road (the streak sheet, the recap), and the ones
 * worth a moment of their own when they're reached — a streak, and pages of the Qur'an read for
 * the first time up to the whole of it. One list for the whole app.
 */
object Milestones {
    /**
     * Streak lengths worth marking. 40 is there on purpose: forty days is a span that carries weight
     * in the tradition. Past the list, every full year is the next one.
     */
    val STREAK = listOf(3, 7, 14, 21, 30, 40, 50, 60, 75, 100, 150, 200, 250, 300, 365)

    /** The streak lengths that get a moment of their own (and every full year after the first). */
    private val CELEBRATED = setOf(7, 30, 40, 100, 200, 365)

    /** Distinct pages of the mushaf read, worth a moment; the last is the whole Qur'an. */
    val PAGES = listOf(50, 100, 200, 300, 400, 500, Quran.PAGES)

    fun next(streak: Int): Int = STREAK.firstOrNull { it > streak } ?: ((streak / 365 + 1) * 365)

    fun previous(streak: Int): Int = STREAK.lastOrNull { it <= streak }?.let { maxOf(it, streak / 365 * 365) } ?: 0

    private fun celebrated(n: Int) = n in CELEBRATED || (n > 365 && n % 365 == 0)

    enum class Kind { STREAK, PAGES }

    data class Moment(val kind: Kind, val value: Int) {
        val id get() = "$kind-$value"
        val khatm get() = kind == Kind.PAGES && value == Quran.PAGES
    }

    /** A streak milestone counts as just reached for this many days, so opening the app late still shows it. */
    private const val FRESH_DAYS = 2

    /**
     * The moment to show now, or null: the newest milestone reached and not yet seen. A streak one
     * only while it's fresh (a streak of 45 doesn't bring back the 40), pages whenever they're new.
     * Pure, so it can be unit tested.
     */
    fun due(streak: Int, pagesRead: Int, seen: Set<String>): Moment? {
        val streakMoment = (streak downTo (streak - FRESH_DAYS).coerceAtLeast(1))
            .firstOrNull { celebrated(it) }
            ?.let { Moment(Kind.STREAK, it) }
            ?.takeUnless { it.id in seen }
        if (streakMoment != null) return streakMoment
        return PAGES.lastOrNull { it <= pagesRead }?.let { Moment(Kind.PAGES, it) }?.takeUnless { it.id in seen }
    }

    /** Every milestone already passed, so a person who had them before this came doesn't get them all at once. */
    fun passed(streak: Int, pagesRead: Int): Set<String> = buildSet {
        (1..streak).filter { celebrated(it) }.forEach { add(Moment(Kind.STREAK, it).id) }
        PAGES.filter { it <= pagesRead }.forEach { add(Moment(Kind.PAGES, it).id) }
    }

    /** Distinct pages in the reading log ("date|page"). */
    fun pagesRead(log: Set<String>): Int = log.mapNotNullTo(HashSet()) { it.substringAfter('|').toIntOrNull() }.size

    // ---- Stored: which moments were seen ----

    @VisibleForTesting var preview: Moment? = null

    private fun prefs(context: Context) = context.getSharedPreferences("milestones", Context.MODE_PRIVATE)

    /** The moment to show now, if any. The first time, all that's already passed is quietly marked. */
    fun pending(context: Context, streak: Int, log: Set<String>): Moment? {
        preview?.let { return it }
        val p = prefs(context)
        val pages = pagesRead(log)
        if (!p.getBoolean("baseline", false)) {
            p.edit().putBoolean("baseline", true).putStringSet("seen", passed(streak, pages)).apply()
            return null
        }
        return due(streak, pages, p.getStringSet("seen", emptySet()).orEmpty())
    }

    /**
     * Marks [moment] as told by a notification; false if it already was, so a moment is told once.
     */
    fun markTold(context: Context, moment: Moment): Boolean {
        val p = prefs(context)
        val told = p.getStringSet("told", emptySet()).orEmpty()
        if (moment.id in told) return false
        p.edit().putStringSet("told", told + moment.id).apply()
        return true
    }

    fun markSeen(context: Context, moment: Moment) {
        val p = prefs(context)
        // Seeing one marks the smaller ones passed with it, so they never come after it.
        val seen = p.getStringSet("seen", emptySet()).orEmpty() + moment.id +
            when (moment.kind) {
                Kind.STREAK -> passed(moment.value, 0)
                Kind.PAGES -> PAGES.filter { it <= moment.value }.map { Moment(Kind.PAGES, it).id }
            }
        p.edit().putStringSet("seen", seen).apply()
    }
}
