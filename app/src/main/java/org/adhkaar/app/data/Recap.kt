package org.adhkaar.app.data

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import org.adhkaar.app.R
import org.adhkaar.app.data.quran.QuranStore
import org.adhkaar.app.schedule.Congregation
import org.adhkaar.app.schedule.SessionAlarmReceiver
import org.adhkaar.app.session.Notifications
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.temporal.TemporalAdjusters

/** What a recap looks back on: the week (Friday to Thursday), a Hijri month, or a Hijri year. */
enum class RecapKind { WEEK, MONTH, YEAR }

/**
 * A part of a longer recap, for its trend: a week of a month, or a month of a year. [label] is the
 * week's number, or the Hijri month's.
 */
data class Bucket(val label: Int, val kept: Int, val length: Int, val pages: Int, val ramadan: Boolean = false) {
    val rate: Float get() = if (length == 0) 0f else kept.toFloat() / length
}

/**
 * A stretch of days told back. A week is ready on Friday after Jumu'ah, a month on the first of the
 * next Hijri month, a year on the first of Muharram; each is there to see again until the next of
 * its kind replaces it. Everything in it is already on the phone; nothing is sent anywhere.
 */
data class PeriodRecap(
    val start: LocalDate,
    /** Each day: kept, graced, missed; null before the app was there. */
    val days: List<Habit.Day?>,
    val kept: Int,
    /** Days kept in the stretch before, when the app saw all of it. */
    val lastKept: Int?,
    val morning: Int,
    val evening: Int,
    /** Adhkaar read in the sets (the extras after a set included). */
    val adhkaar: Int,
    /** Minutes spent reading them, from the sessions timed; 0 when none were. */
    val minutes: Int,
    val pages: Int,
    val lastPages: Int,
    /** The usual minute of the day each was finished. */
    val usualMorning: Int?,
    val usualEvening: Int?,
    /** The dhikr paused on or skipped most (at least twice), and how often. */
    val held: String?,
    val heldTimes: Int,
    val streak: Int,
    /** Pages read each day. */
    val pagesByDay: List<Int> = List(days.size) { 0 },
    /** Days with both the morning and the evening set. */
    val fullDays: Int = 0,
    /** Collections read (after salah, on waking, before sleep...). */
    val collections: Int = 0,
    /** Adhkaar read after a set was done (the rest, offered). */
    val extras: Int = 0,
    /** The Qur'an goal over the stretch, when one was set. */
    val goal: GoalWeek? = null,
    val kind: RecapKind = RecapKind.WEEK,
    /** The Hijri month (1-12) and year a month or year recap is of. */
    val hijriMonth: Int = 0,
    val hijriYear: Int = 0,
    /** The longest run of days kept inside the stretch. */
    val longest: Int = 0,
    /** Its weeks (a month) or months (a year), for how it went over time. */
    val buckets: List<Bucket> = emptyList(),
    /** Each Friday in the stretch (since the app's first day): was al-Kahf read on it, all of it. */
    val kahf: List<Boolean> = emptyList(),
    /** How long the stretch before was, for "of N" comparisons. */
    val lastLength: Int? = null,
) {
    val length: Int get() = days.size
    val end: LocalDate get() = start.plusDays(length - 1L)
    /** Which recap this is, for seen and told. */
    val id: String get() = "${kind.name}-$start"
    val sessions get() = morning + evening
    /** Nothing to tell: no day kept, no set, no page. */
    val empty get() = kept == 0 && sessions == 0 && pages == 0
    val next: Int? get() = Recap.next(streak)
    val ramadan: Boolean get() = kind == RecapKind.MONTH && hijriMonth == 9
    val kahfRead: Int get() = kahf.count { it }
}

/**
 * A Qur'an goal over a stretch. A daily goal: its pages and on how many days they were read. Any
 * other goal: how far along it was before and after, in percent, and whether it was finished.
 */
data class GoalWeek(
    val daily: Int?,
    val metDays: Int = 0,
    val fromPercent: Int = 0,
    val toPercent: Int = 0,
    val complete: Boolean = false,
)

object Recap {
    val MILESTONES = Milestones.STREAK

    fun next(streak: Int): Int? = Milestones.next(streak)

    /** From Jumu'ah's congregation, the khutbah and the prayer: about an hour. */
    const val AFTER_JUMUAH_MINUTES = 60L

    /** A month or year is ready on the morning its successor begins. */
    val MONTH_READY: LocalTime = LocalTime.of(9, 0)

    /** The Friday whose recap is showing at [now]: today's once Jumu'ah is over, else the last one. */
    fun friday(now: ZonedDateTime, readyAt: (LocalDate) -> ZonedDateTime): LocalDate {
        val today = now.toLocalDate()
        val last = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.FRIDAY))
        return if (last == today && now.isBefore(readyAt(today))) last.minusWeeks(1) else last
    }

    /** The first day of the Hijri month [date] is in. */
    fun monthStart(date: LocalDate, hijri: (LocalDate) -> HijriDay): LocalDate = date.minusDays(hijri(date).day - 1L)

    /**
     * The Hijri month told at [now]: the one before the current month, once its first morning has
     * come (before that, the one before that).
     */
    fun lastMonth(now: ZonedDateTime, hijri: (LocalDate) -> HijriDay): ClosedRange<LocalDate> {
        var begun = monthStart(now.toLocalDate(), hijri)
        if (now.toLocalDate() == begun && now.toLocalTime().isBefore(MONTH_READY)) begun = monthStart(begun.minusDays(1), hijri)
        val end = begun.minusDays(1)
        return monthStart(end, hijri)..end
    }

    /** The Hijri year told at [now]: through Muharram, once its first morning has come; else none. */
    fun lastYear(now: ZonedDateTime, hijri: (LocalDate) -> HijriDay): ClosedRange<LocalDate>? {
        val today = now.toLocalDate()
        val h = hijri(today)
        if (h.month != 1 || (h.day == 1 && now.toLocalTime().isBefore(MONTH_READY))) return null
        val newYear = monthStart(today, hijri)
        return yearBefore(newYear, hijri)
    }

    /** The twelve Hijri months before [start] (a 1 Muharram). */
    private fun yearBefore(start: LocalDate, hijri: (LocalDate) -> HijriDay): ClosedRange<LocalDate> {
        var s = start
        repeat(12) { s = monthStart(s.minusDays(1), hijri) }
        return s..start.minusDays(1)
    }

    private fun dates(range: ClosedRange<LocalDate>): List<LocalDate> =
        generateSequence(range.start) { it.plusDays(1) }.takeWhile { !it.isAfter(range.endInclusive) }.toList()

    /** The week before [friday] (the Friday recap, and its tests). */
    fun build(
        friday: LocalDate,
        days: Map<LocalDate, Habit.Day>,
        firstDay: LocalDate,
        history: Set<String>,
        times: Set<String>,
        records: List<SessionRecord>,
        extras: (LocalDate, SessionType) -> Int,
        setSize: (SessionType) -> Int,
        quranLog: Set<String>,
        streak: Int,
        collectionLog: Set<String> = emptySet(),
        goal: org.adhkaar.app.data.quran.ReadingGoal? = null,
    ): PeriodRecap {
        val start = friday.minusDays(7)
        val week = (0L..6L).map { start.plusDays(it) }
        return build(
            RecapKind.WEEK, week, week.map { it.minusWeeks(1) }, emptyList(),
            days, firstDay, history, times, records, extras, setSize, quranLog, streak, collectionLog, goal,
        )
    }

    /**
     * A stretch of [period] (and [previous], to compare), from what was stored. [days] are the
     * streak's days; [history] is "date|type" for each set finished; [times] "date|type|minute";
     * [quranLog] "date|page". [buckets] split it for its trend: (label, its days, is it Ramadan).
     */
    fun build(
        kind: RecapKind,
        period: List<LocalDate>,
        previous: List<LocalDate>,
        buckets: List<Triple<Int, List<LocalDate>, Boolean>>,
        days: Map<LocalDate, Habit.Day>,
        firstDay: LocalDate,
        history: Set<String>,
        times: Set<String>,
        records: List<SessionRecord>,
        extras: (LocalDate, SessionType) -> Int,
        setSize: (SessionType) -> Int,
        quranLog: Set<String>,
        streak: Int,
        collectionLog: Set<String> = emptySet(),
        goal: org.adhkaar.app.data.quran.ReadingGoal? = null,
        hijri: HijriDay? = null,
    ): PeriodRecap {
        val start = period.first()
        val inPeriod = period.toSet()
        // The log by day, once: a year has thousands of entries.
        val pagesOn = quranLog.groupingBy { it.substringBefore('|') }.eachCount()
        fun pagesIn(dates: List<LocalDate>) = dates.sumOf { pagesOn[it.toString()] ?: 0 }
        fun keptIn(dates: List<LocalDate>) = dates.count { days[it] == Habit.Day.KEPT }
        val inRange = records.filter { it.date in inPeriod }
        val done = period.flatMap { d -> SessionType.entries.filter { Streaks.isDone(history, d, it) }.map { d to it } }
        // Each finished set: what its record says, or (before records were kept) the set's size now.
        val adhkaar = done.sumOf { (d, type) ->
            val record = inRange.firstOrNull { it.date == d && it.type == type }
            (record?.done?.takeIf { it > 0 } ?: setSize(type)) + extras(d, type)
        }
        val minutes = inRange.sumOf { r ->
            val s = r.startMinute
            val e = r.endMinute
            if (s != null && e != null && e >= s) (e - s).coerceIn(1, 120) else 0
        }
        val held = inRange.flatMap { r -> listOfNotNull(r.stoppedAt.takeIf { r.done < r.total }) + r.skipped }
            .groupingBy { it }.eachCount().maxByOrNull { it.value }?.takeIf { it.value >= 2 }
        fun usual(type: SessionType): Int? {
            val minutes = times.mapNotNull { entry ->
                val parts = entry.split('|')
                val date = parts.getOrNull(0)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                if (parts.size == 3 && date in inPeriod && parts[1] == type.key) parts[2].toIntOrNull() else null
            }.sorted()
            return if (minutes.size < 2) null else minutes[minutes.size / 2]
        }
        val pagesByDay = period.map { pagesOn[it.toString()] ?: 0 }
        val goalWeek = goal?.takeIf { it.start <= period.last() && (it.end == null || it.end >= start) }?.let { g ->
            if (g.kind == org.adhkaar.app.data.quran.GoalKind.DAILY) {
                GoalWeek(daily = g.amount, metDays = pagesByDay.count { it >= g.amount })
            } else {
                // How far along on a day, from the pages logged up to it.
                fun percent(on: LocalDate): Int {
                    val upTo = quranLog.filter { e -> runCatching { LocalDate.parse(e.substringBefore('|')) }.getOrNull()?.let { it <= on } == true }.toSet()
                    val st = org.adhkaar.app.data.quran.GoalMath.status(g, upTo, on)
                    return if (st.total == 0) 0 else (st.done * 100 / st.total)
                }
                val to = percent(period.last())
                GoalWeek(daily = null, fromPercent = percent(start.minusDays(1)), toPercent = to, complete = to >= 100)
            }
        }
        // The longest run inside the stretch: a grace day carries it, a missed day ends it.
        var run = 0
        var longest = 0
        period.forEach { d ->
            when (days[d]) {
                Habit.Day.KEPT -> { run++; longest = maxOf(longest, run) }
                Habit.Day.GRACED -> Unit
                else -> run = 0
            }
        }
        val periodStrings = period.map { it.toString() }.toSet()
        return PeriodRecap(
            kind = kind,
            start = start,
            days = period.map { if (it.isBefore(firstDay)) null else days[it] },
            kept = keptIn(period),
            lastKept = if (previous.isEmpty() || previous.first().isBefore(firstDay)) null else keptIn(previous),
            lastLength = previous.size.takeIf { it > 0 },
            morning = done.count { it.second == SessionType.MORNING },
            evening = done.count { it.second == SessionType.EVENING },
            adhkaar = adhkaar,
            minutes = minutes,
            pages = pagesIn(period),
            lastPages = pagesIn(previous),
            usualMorning = usual(SessionType.MORNING),
            usualEvening = usual(SessionType.EVENING),
            held = held?.key,
            heldTimes = held?.value ?: 0,
            streak = streak,
            pagesByDay = pagesByDay,
            fullDays = period.count { d -> SessionType.entries.all { Streaks.isDone(history, d, it) } },
            collections = collectionLog.count { it.substringBefore('|') in periodStrings },
            extras = done.sumOf { (d, type) -> extras(d, type) },
            goal = goalWeek,
            hijriMonth = hijri?.month ?: 0,
            hijriYear = hijri?.year ?: 0,
            longest = longest,
            kahf = period.filter { it.dayOfWeek == DayOfWeek.FRIDAY && !it.isBefore(firstDay) }
                .map { org.adhkaar.app.schedule.QuranReminderTimes.allRead(quranLog, it, org.adhkaar.app.schedule.QuranReminderTimes.KAHF_PAGES) },
            buckets = buckets.map { (label, ds, ramadan) ->
                Bucket(label, keptIn(ds), ds.count { !it.isBefore(firstDay) }, pagesIn(ds), ramadan)
            },
        )
    }

    fun readyAt(context: Context, friday: LocalDate): ZonedDateTime {
        val settings = SettingsStore.get(context).current
        return friday.atTime(Congregation.time(settings, Prayer.DHUHR)).atZone(java.time.ZoneId.systemDefault())
            .plusMinutes(AFTER_JUMUAH_MINUTES)
    }

    /** Recaps to show instead of the stored ones: for the screenshot tests only. */
    @androidx.annotation.VisibleForTesting
    var preview: List<PeriodRecap>? = null

    /**
     * The recaps there to see at [now], the longest first (a year, a month, the week): each from
     * the phone's stores, and only when there is something in it.
     */
    fun available(context: Context, now: ZonedDateTime = ZonedDateTime.now()): List<PeriodRecap> {
        preview?.let { return it }
        val state = SessionState.get(context)
        val first = state.firstSeen()
        val today = now.toLocalDate()
        val settings = SettingsStore.get(context).current
        val hijri = { d: LocalDate -> MoonSighting.hijriFor(context, d, settings) }
        val habit by lazy { Habit.of(context, today) }
        val pace = PaceStore.get(context)
        val quran = QuranStore.get(context)
        val records by lazy { BehaviourStore.get(context).recent(today, 120) }
        fun make(kind: RecapKind, period: List<LocalDate>, previous: List<LocalDate>, buckets: List<Triple<Int, List<LocalDate>, Boolean>>, h: HijriDay?) =
            build(
                kind, period, previous, buckets,
                days = habit.days, firstDay = first,
                history = state.historyFlow.value, times = state.completionTimes(), records = records,
                extras = { d, type -> pace.extraOn(type, d) }, setSize = { pace.progress(it).first },
                quranLog = quran.log.value, streak = habit.streak,
                collectionLog = state.collectionLogFlow.value,
                goal = quran.goal.value.takeIf { quran.goalChosen },
                hijri = h,
            ).takeIf { !it.empty }

        return buildList {
            // The year, through Muharram: its months as the trend, Ramadan marked.
            lastYear(now, hijri)?.takeIf { first.isBefore(it.endInclusive.minusDays(30)) }?.let { year ->
                val all = dates(year)
                val months = all.groupBy { hijri(it).month }.toList()
                make(
                    RecapKind.YEAR, all, dates(yearBefore(year.start, hijri)),
                    months.map { (m, ds) -> Triple(m, ds, m == 9) }, hijri(year.start),
                )?.let(::add)
            }
            // The month just ended: its weeks as the trend.
            lastMonth(now, hijri).takeIf { first.isBefore(it.endInclusive.minusDays(6)) }?.let { month ->
                val all = dates(month)
                val beforeEnd = month.start.minusDays(1)
                make(
                    RecapKind.MONTH, all, dates(monthStart(beforeEnd, hijri)..beforeEnd),
                    all.chunked(7).mapIndexed { i, ds -> Triple(i + 1, ds, false) }, hijri(month.start),
                )?.let(::add)
            }
            // The week, Friday to Thursday.
            val friday = friday(now) { readyAt(context, it) }
            if (first.isBefore(friday)) {
                val start = friday.minusDays(7)
                val week = (0L..6L).map { start.plusDays(it) }
                make(RecapKind.WEEK, week, week.map { it.minusWeeks(1) }, emptyList(), null)?.let(::add)
            }
        }
    }

    /** The week's recap, if there is one now. */
    fun current(context: Context, now: ZonedDateTime = ZonedDateTime.now()): PeriodRecap? =
        available(context, now).firstOrNull { it.kind == RecapKind.WEEK }

    private fun prefs(context: Context) = context.getSharedPreferences("recap", Context.MODE_PRIVATE)

    fun seen(context: Context, recap: PeriodRecap) = prefs(context).getString("seen_${recap.kind}", null) == recap.id

    fun markSeen(context: Context, recap: PeriodRecap) {
        prefs(context).edit().putString("seen_${recap.kind}", recap.id).apply()
        NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID + recap.kind.ordinal)
    }

    /** Whether the app has already shown that [recap] arrived (once, the first time it's opened after). */
    fun announced(context: Context, recap: PeriodRecap) = prefs(context).getString("announced_${recap.kind}", null) == recap.id

    fun markAnnounced(context: Context, recap: PeriodRecap) {
        prefs(context).edit().putString("announced_${recap.kind}", recap.id).apply()
    }

    /** The next moment a recap may be ready: Friday after Jumu'ah, or the next 9:00 (a new Hijri month). */
    fun schedule(context: Context) {
        val now = ZonedDateTime.now()
        val friday = now.toLocalDate().with(TemporalAdjusters.nextOrSame(DayOfWeek.FRIDAY))
        val week = readyAt(context, friday).takeIf { it.isAfter(now) } ?: readyAt(context, friday.plusWeeks(1))
        val morning = now.toLocalDate().atTime(MONTH_READY).atZone(now.zone).let { if (it.isAfter(now)) it else it.plusDays(1) }
        val at = minOf(week, morning)
        context.getSystemService(AlarmManager::class.java)
            .setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at.toInstant().toEpochMilli(), alarm(context))
    }

    fun onReady(context: Context) {
        schedule(context)
        val prefs = prefs(context)
        val manager = NotificationManagerCompat.from(context)
        if (!manager.areNotificationsEnabled() || !SettingsStore.get(context).current.recapNotes) return
        available(context).forEach { recap ->
            if (prefs.getString("told_${recap.kind}", null) == recap.id || seen(context, recap)) return@forEach
            val (title, text) = noteWords(context, recap)
            try {
                manager.notify(
                    NOTIFICATION_ID + recap.kind.ordinal,
                    NotificationCompat.Builder(context, Notifications.CHANNEL_GENTLE)
                        .setSmallIcon(R.drawable.ic_notification)
                        .setContentTitle(title)
                        .setContentText(text)
                        .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                        .setAutoCancel(true)
                        .setContentIntent(
                            PendingIntent.getActivity(
                                context, 330 + recap.kind.ordinal, org.adhkaar.app.ui.RecapActivity.intent(context, recap.kind),
                                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                            ),
                        )
                        .build(),
                )
            } catch (_: SecurityException) {
                return
            }
            prefs.edit().putString("told_${recap.kind}", recap.id).apply()
        }
    }

    /** What the note says, by kind: the week, the month by name (Ramadan its own, told on Eid), the year. */
    fun noteWords(context: Context, recap: PeriodRecap): Pair<String, String> {
        val res = context.resources
        val pages = if (recap.pages > 0) " · " + res.getQuantityString(R.plurals.recap_note_pages, recap.pages, recap.pages) else ""
        return when (recap.kind) {
            RecapKind.WEEK -> context.getString(R.string.recap_note_title) to
                res.getQuantityString(R.plurals.recap_note_days, recap.kept, recap.kept) + pages + " " + context.getString(R.string.recap_note_tail)
            RecapKind.MONTH -> {
                val name = IslamicCalendar.monthName(context, recap.hijriMonth)
                val title = if (recap.ramadan) context.getString(R.string.recap_note_ramadan_title) else context.getString(R.string.recap_note_month_title, name)
                title to context.getString(R.string.recap_note_days_of, recap.kept, recap.length) + pages + " " +
                    context.getString(if (recap.ramadan) R.string.recap_note_eid_tail else R.string.recap_note_month_tail)
            }
            RecapKind.YEAR -> context.getString(R.string.recap_note_year_title, recap.hijriYear) to
                context.getString(R.string.recap_note_days_of, recap.kept, recap.length) + pages + " " + context.getString(R.string.recap_note_year_tail)
        }
    }

    private fun alarm(context: Context): PendingIntent =
        PendingIntent.getBroadcast(
            context, 170,
            Intent(context, SessionAlarmReceiver::class.java).setAction(SessionAlarmReceiver.ACTION_RECAP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

    private const val NOTIFICATION_ID = 7310
}
