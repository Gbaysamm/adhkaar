package org.adhkaar.app.data

import android.content.Context
import java.time.LocalDate
import kotlin.math.ceil

/**
 * Your pace: how many of the morning's (or evening's) adhkaar a session holds, growing as they
 * are kept and growing lighter when they slip, so a session is never so long it is put off.
 *
 * The complete adhkaar are the default. Each session (morning, evening) keeps its own size, and
 * the adhkaar it holds are the most important first ([PRIORITY]: the protection adhkaar, then the
 * rest, the hundred-count ones last), shown in their usual order.
 *
 * The rules (see [step]), from what was actually done, never guessed from touches:
 * - a set read in full grows the next one: by 1, by 2 after three in a row, by 3 after seven;
 *   adhkaar read past the set ("the rest") count too;
 * - two sessions in a row missed or read in part make it lighter: to half the set, or to what
 *   was managed plus one if more, never below the essentials ([floor]); slipping on, lighter again;
 * - "always the complete adhkaar" turns all of this off.
 */
object Pace {
    /** Most important first. Ids not listed (new content) come after, in their usual order. */
    val PRIORITY = listOf(
        // The protection adhkaar: the floor.
        "ayat_al_kursi", "al_ikhlas", "al_falaq", "an_nas", "bismillah_la_yadurr", "sayyid_al_istighfar", "kalimat_at_tammat",
        // Then the rest, shorter and weightier first.
        "hasbiyallah", "raditu_billahi", "asbahna_al_mulk", "bika_asbahna", "afini_fi_badani", "al_afwa_wal_afiyah",
        "ya_hayyu_ya_qayyum", "alim_al_ghayb", "fitrat_al_islam", "ushhiduka", "ma_asbaha_bi", "asbahna_fathahu",
        "adada_khalqihi", "ilman_nafia", "la_ilaha_illallah_10", "salawat_10",
        // The hundred-count ones last.
        "subhanallahi_wa_bihamdihi", "tahlil_100", "istighfar_100",
    )

    /** The recommended essentials: never left out, whatever the pace. The person may choose their own. */
    val ESSENTIALS = PRIORITY.take(7).toSet()

    /** A size at or above the session's count: the complete adhkaar, including any added later. */
    const val ALL = 999

    sealed interface Outcome {
        /** The set read in full, and [extra] adhkaar past it. */
        data class Full(val extra: Int = 0) : Outcome
        /** Part of it: [done] adhkaar said in full (0: missed). */
        data class Part(val done: Int) : Outcome
    }

    data class State(val size: Int = ALL, val fullRun: Int = 0, val slipRun: Int = 0)

    /** The essentials present in a session of [ids]: the least a set ever holds. */
    fun floor(ids: List<String>, essentials: Set<String> = ESSENTIALS): Int =
        ids.count { it in essentials }.coerceAtLeast(3).coerceAtMost(ids.size)

    /** One session's outcome applied. [total] the session's adhkaar, [floor] its essentials. Pure. */
    fun step(state: State, outcome: Outcome, total: Int, floor: Int): State {
        val size = state.size.coerceAtMost(total)
        return when (outcome) {
            is Outcome.Full -> {
                val run = state.fullRun + 1
                val grow = 1 + (if (run >= 3) 1 else 0) + (if (run >= 7) 1 else 0)
                val next = maxOf(size + grow, size + outcome.extra)
                State(if (next >= total) ALL else next, run, 0)
            }
            is Outcome.Part -> {
                val slips = state.slipRun + 1
                if (slips < 2) return State(state.size, 0, slips)
                val half = ceil(size / 2.0).toInt()
                val lighter = maxOf(floor, minOf(size - 1, maxOf(half, outcome.done + 1)))
                State(lighter.coerceAtMost(total), 0, 0)
            }
        }
    }

    /** The [size] most important of [items], in their usual order. Pure. */
    fun <T> select(items: List<T>, id: (T) -> String, size: Int, later: Set<String> = emptySet(), essentials: Set<String> = ESSENTIALS): List<T> {
        // The essentials are always in, however small the set.
        val take = maxOf(size, items.count { id(it) in essentials })
        if (take >= items.size) return items
        // Essentials first; hard ones (see Behaviour.hard) wait until the set has grown.
        val far = 2 * (PRIORITY.size + items.size)
        val rank = { it: T ->
            val base = PRIORITY.indexOf(id(it)).let { i -> if (i < 0) PRIORITY.size + items.indexOf(it) else i }
            when {
                id(it) in essentials -> base - far
                id(it) in later -> base + far
                else -> base
            }
        }
        val chosen = items.sortedBy(rank).take(take).toSet()
        return items.filter { it in chosen }
    }

    /** The rest of a session after its set, the quickest first. Pure. */
    fun <T> rest(items: List<T>, set: List<T>, millis: (T) -> Long): List<T> = (items - set.toSet()).sortedBy(millis)
}

/** Each session's pace, kept on the phone. */
class PaceStore private constructor(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("pace", Context.MODE_PRIVATE)
    private val app = context.applicationContext

    /** "Always the complete adhkaar": the pace never changes the sessions. */
    var always: Boolean
        get() = prefs.getBoolean("always", false)
        set(value) {
            prefs.edit().putBoolean("always", value).apply { if (value) putString("start", Start.COMPLETE.name) }.apply()
            if (value) SessionType.entries.forEach { write(it, Pace.State()) }
        }

    /**
     * The person's essentials: the adhkaar every set keeps, whatever the pace. The recommended
     * seven until they choose. Choosing more raises a set that's smaller than them.
     */
    var essentials: Set<String>
        get() = prefs.getStringSet("essentials", null)?.toSet() ?: Pace.ESSENTIALS
        set(value) {
            prefs.edit().putStringSet("essentials", value).apply()
            SessionType.entries.forEach { type ->
                val ids = AdhkaarRepository.forSession(app, type).map { it.id }
                val s = state(type)
                val floor = Pace.floor(ids, value)
                if (s.size < floor) write(type, s.copy(size = floor))
            }
        }

    /** Whether the person chose their own essentials. */
    val essentialsChosen: Boolean get() = prefs.contains("essentials")

    fun resetEssentials() {
        prefs.edit().remove("essentials").apply()
    }

    fun state(type: SessionType): Pace.State = Pace.State(
        prefs.getInt("${type.key}_size", Pace.ALL),
        prefs.getInt("${type.key}_full", 0),
        prefs.getInt("${type.key}_slip", 0),
    )

    private fun write(type: SessionType, s: Pace.State) {
        prefs.edit().putInt("${type.key}_size", s.size).putInt("${type.key}_full", s.fullRun).putInt("${type.key}_slip", s.slipRun).apply()
    }

    enum class Start { COMPLETE, ESSENTIALS, BETWEEN }

    /** How the user chose to begin (onboarding, or Settings). */
    val start: Start get() = prefs.getString("start", null)?.let { s -> Start.entries.firstOrNull { it.name == s } } ?: Start.COMPLETE

    fun begin(start: Start, today: LocalDate = LocalDate.now()) {
        prefs.edit().putString("start", start.name).apply()
        SessionType.entries.forEach { type ->
            val ids = AdhkaarRepository.forSession(app, type).map { it.id }
            startAt(type, when (start) {
                Start.COMPLETE -> Pace.ALL
                Start.ESSENTIALS -> Pace.floor(ids, essentials)
                Start.BETWEEN -> maxOf(Pace.floor(ids, essentials), (ids.size + 1) / 2)
            }, today)
        }
    }

    /** About how many minutes [type]'s set takes at [start]. */
    fun minutesAt(start: Start, type: SessionType): Int {
        val all = AdhkaarRepository.forSession(app, type)
        val ids = all.map { it.id }
        val size = when (start) {
            Start.COMPLETE -> Pace.ALL
            Start.ESSENTIALS -> Pace.floor(ids, essentials)
            Start.BETWEEN -> maxOf(Pace.floor(ids, essentials), (ids.size + 1) / 2)
        }
        val millis = Pace.select(all, { it.id }, size, essentials = essentials).sumOf { Pacing.minMillisPerCount(it.arabic, it.translation) * it.count }
        return kotlin.math.ceil(millis * 1.3 / 60_000.0).toInt().coerceAtLeast(1)
    }

    /** Starts a session's pace at [size] (onboarding's choice, or a fresh start). */
    fun startAt(type: SessionType, size: Int, today: LocalDate = LocalDate.now()) {
        write(type, Pace.State(size))
        prefs.edit().putString("${type.key}_evaluated", today.minusDays(1).toString()).apply()
    }

    /** How the last change went, if it was made [today]: +n grew, -n lighter, 0 nothing. */
    fun change(type: SessionType, today: LocalDate = LocalDate.now()): Int =
        if (prefs.getString("${type.key}_changed_on", null) == today.toString()) prefs.getInt("${type.key}_change", 0) else 0

    /** Adhkaar said in full so far in [date]'s session (its set, then the rest past it). */
    fun recordDone(type: SessionType, date: LocalDate, done: Int) {
        val key = "done_${type.key}_$date"
        if (done > prefs.getInt(key, 0)) prefs.edit().putInt(key, done).apply()
    }

    /** Adhkaar read after the set on [date] (the rest, offered once it was done). */
    fun extraOn(type: SessionType, date: LocalDate): Int = prefs.getInt("extra_${type.key}_$date", 0)

    fun recordExtra(type: SessionType, date: LocalDate, extra: Int) {
        val key = "extra_${type.key}_$date"
        if (extra > prefs.getInt(key, 0)) prefs.edit().putInt(key, extra).apply()
    }

    /**
     * Brings each session's pace up to today from what was done on the days since it was last
     * worked out. Safe to call often: each day is counted once.
     */
    fun evaluate(today: LocalDate = LocalDate.now()) {
        if (always) return
        val settings = SettingsStore.get(app).current
        val history = SessionState.get(app).historyFlow.value
        SessionType.entries.forEach { type ->
            val ids = AdhkaarRepository.forSession(app, type).map { it.id }
            if (ids.isEmpty()) return@forEach
            val evaluated = prefs.getString("${type.key}_evaluated", null)?.let(LocalDate::parse)
            if (evaluated == null) {
                // First run: begin from today, as things are.
                prefs.edit().putString("${type.key}_evaluated", today.minusDays(1).toString()).apply()
                return@forEach
            }
            var day = maxOf(evaluated.plusDays(1), today.minusDays(30))
            if (!day.isBefore(today)) return@forEach
            val before = state(type)
            var s = before
            while (day.isBefore(today)) {
                if (settings.schedule(type).enabled) {
                    val outcome = if (Streaks.isDone(history, day, type)) {
                        Pace.Outcome.Full(prefs.getInt("extra_${type.key}_$day", 0))
                    } else {
                        Pace.Outcome.Part(prefs.getInt("done_${type.key}_$day", 0))
                    }
                    s = Pace.step(s, outcome, ids.size, Pace.floor(ids, essentials))
                }
                day = day.plusDays(1)
            }
            write(type, s)
            val was = before.size.coerceAtMost(ids.size)
            val now = s.size.coerceAtMost(ids.size)
            prefs.edit()
                .putString("${type.key}_evaluated", today.minusDays(1).toString())
                .apply { if (now != was) putInt("${type.key}_change", now - was).putString("${type.key}_changed_on", today.toString()) }
                .apply()
        }
    }

    /** Today's set for [type]: the adhkaar of the Sunnah at this pace, then the user's own duas. */
    fun sessionItems(type: SessionType, today: LocalDate = LocalDate.now()): List<SessionDhikr> {
        evaluate(today)
        val all = AdhkaarRepository.forSession(app, type)
        val size = if (always) Pace.ALL else state(type).size
        val hard = Behaviour.hard(BehaviourStore.get(app).recent(today), today)
        return Pace.select(all, { it.id }, size, hard, essentials) + UserDuaStore.get(app).forSession(type)
    }

    /**
     * The person's own word on a session: too much makes the next a quarter lighter (never below
     * the essentials), easy grows it by two. Said at the next reminder.
     */
    fun feel(type: SessionType, feel: Feel, today: LocalDate = LocalDate.now()) {
        if (always || feel == Feel.RIGHT) return
        val ids = AdhkaarRepository.forSession(app, type).map { it.id }
        val s = state(type)
        val size = s.size.coerceAtMost(ids.size)
        val next = when (feel) {
            Feel.HEAVY -> maxOf(Pace.floor(ids, essentials), kotlin.math.ceil(size * 0.75).toInt())
            else -> (size + 2).let { if (it >= ids.size) Pace.ALL else it }
        }
        if (next.coerceAtMost(ids.size) == size) return
        write(type, s.copy(size = next, slipRun = 0))
        prefs.edit()
            .putInt("${type.key}_change", next.coerceAtMost(ids.size) - size)
            .putString("${type.key}_changed_on", today.plusDays(1).toString())
            .apply()
    }

    /** Lighter now, by the person's choice (a suggestion taken). */
    fun lighten(type: SessionType) = feel(type, Feel.HEAVY)

    /** More now, by the person's choice (a suggestion taken). */
    fun more(type: SessionType) = feel(type, Feel.EASY)

    /** The sizes a suggestion would move [type] between: now, lighter, more (capped at the complete count). */
    fun sizes(type: SessionType): Triple<Int, Int, Int> {
        val ids = AdhkaarRepository.forSession(app, type).map { it.id }
        val size = if (always) ids.size else state(type).size.coerceAtMost(ids.size)
        return Triple(size, maxOf(Pace.floor(ids, essentials), kotlin.math.ceil(size * 0.75).toInt()), (size + 2).coerceAtMost(ids.size))
    }

    /** About how many minutes a set of [size] of [type] takes. */
    fun minutesFor(type: SessionType, size: Int): Int {
        val set = Pace.select(AdhkaarRepository.forSession(app, type), { it.id }, size, essentials = essentials)
        return kotlin.math.ceil(set.sumOf { Pacing.minMillisPerCount(it.arabic, it.translation) * it.count } * 1.3 / 60_000.0).toInt().coerceAtLeast(1)
    }

    /** [type]'s set size and its complete count, for showing progress. */
    fun progress(type: SessionType): Pair<Int, Int> {
        val total = AdhkaarRepository.forSession(app, type).size
        return (if (always) total else state(type).size.coerceAtMost(total)) to total
    }

    companion object {
        @Volatile private var instance: PaceStore? = null
        fun get(context: Context): PaceStore = instance ?: synchronized(this) { instance ?: PaceStore(context).also { instance = it } }
    }
}
