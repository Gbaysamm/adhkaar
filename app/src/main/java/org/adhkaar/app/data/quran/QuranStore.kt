package org.adhkaar.app.data.quran

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.LocalDate

/** How the pages look. AUTO is sepia by day and night after Maghrib. */
enum class PageTheme { AUTO, SEPIA, NIGHT, WHITE }

/** What the daily reading opens on. */
enum class ReadingOrder {
    /** Where you stopped, on through the whole Qur'an. */
    CONTINUE,
    /** Through your chosen surahs or juz, in the order you put them. */
    CHOSEN,
    /** A page at random from your choice, or from the whole Qur'an. */
    RANDOM,
}

data class QuranSettings(
    /** Pages to read each day; at least one. */
    val dailyPages: Int = 1,
    /** How long a page must be open to count as read. */
    val secondsPerPage: Int = 90,
    val theme: PageTheme = PageTheme.AUTO,
    val order: ReadingOrder = ReadingOrder.CONTINUE,
    /** Chosen surahs (1–114) for [ReadingOrder.CHOSEN] and RANDOM, in the order to read them; empty = all. */
    val chosenSurahs: List<Int> = emptyList(),
    /**
     * The daily Qur'an reminder ("Time for today's Qur'an: N pages"), off by default. It opens the
     * reader at the next page to read, counting, and stays quiet once today's target is met.
     */
    val reminderOn: Boolean = false,
    /** Its fixed time, in minutes after midnight (default 6:15), when [reminderRandom] is off. */
    val reminderMinute: Int = 6 * 60 + 15,
    /**
     * A different time each day, somewhere between [reminderWindowStart] and [reminderWindowEnd]
     * (minutes after midnight; default 9:00 to 21:00), in place of [reminderMinute]. A window that
     * ends before it starts runs past midnight.
     */
    val reminderRandom: Boolean = false,
    val reminderWindowStart: Int = 9 * 60,
    val reminderWindowEnd: Int = 21 * 60,
    /** A larger target through Ramadan (pages a day), 0 = off. */
    val ramadanPages: Int = 20,
    /** al-Kahf on Fridays and al-Mulk at night, offered on the Qur'an tab. */
    val sunnahSurahs: Boolean = true,
    /**
     * A notification at night to read Surah al-Mulk, on by default, separate from [sunnahSurahs]
     * (which is only the tab's cards). Quiet when al-Mulk's pages were already read that day; it
     * opens the reader at al-Mulk, counting.
     */
    val mulkReminder: Boolean = true,
    /** al-Mulk's time in minutes after midnight, or [MULK_AFTER_ISHA] (the default): the user's Isha time + 30 minutes. */
    val mulkMinute: Int = MULK_AFTER_ISHA,
) {
    companion object {
        /** [mulkMinute]: follow the user's Isha time (+30 minutes) rather than a fixed time. */
        const val MULK_AFTER_ISHA = -1
    }

    /** Whether anything differs that the reminders' alarms depend on. */
    internal fun remindersDiffer(other: QuranSettings) =
        reminderOn != other.reminderOn || reminderMinute != other.reminderMinute || reminderRandom != other.reminderRandom ||
            reminderWindowStart != other.reminderWindowStart || reminderWindowEnd != other.reminderWindowEnd ||
            mulkReminder != other.mulkReminder || mulkMinute != other.mulkMinute
}

/** The Qur'an's two reminders, by the key that records the day each was last shown. */
enum class QuranReminder(internal val key: String) { DAILY("reminder_shown"), MULK("mulk_shown") }

/**
 * Everything the Qur'an keeps on the phone: its settings, where you stopped, the pages read each
 * day, your pass through the whole Qur'an, and saved ayahs. Nothing leaves the phone.
 */
class QuranStore private constructor(context: Context) {
    private val appContext: Context = context.applicationContext
    private val prefs: SharedPreferences = appContext.getSharedPreferences("quran", Context.MODE_PRIVATE)

    private val settingsState = MutableStateFlow(readSettings())
    val settings: StateFlow<QuranSettings> = settingsState.asStateFlow()

    private val lastPageState = MutableStateFlow(prefs.getInt(KEY_LAST_PAGE, 1))
    /** The page you were last on; the reading continues from it. */
    val lastPage: StateFlow<Int> = lastPageState.asStateFlow()

    private val logState = MutableStateFlow(prefs.getStringSet(KEY_LOG, emptySet())!!.toSet())
    /** Pages read, as "2026-09-27|590". */
    val log: StateFlow<Set<String>> = logState.asStateFlow()

    private val recentState = MutableStateFlow(prefs.getString(KEY_RECENT, "")!!.split(',').mapNotNull { it.toIntOrNull() }.filter { it in 1..Quran.PAGES })
    /** Pages the reader was last left on, newest first: a page looked up, or a reading left half done. */
    val recent: StateFlow<List<Int>> = recentState.asStateFlow()

    private val passState = MutableStateFlow(readPass())
    /** Pages read in the current pass through the whole Qur'an. */
    val pass: StateFlow<Set<Int>> = passState.asStateFlow()

    private val savedState = MutableStateFlow(prefs.getStringSet(KEY_SAVED, emptySet())!!.mapNotNull { it.toIntOrNull() }.toSet())
    /** Saved ayahs, by 0-based index. */
    val saved: StateFlow<Set<Int>> = savedState.asStateFlow()

    private val goalState = MutableStateFlow(readGoal())
    /** The reading goal: one at a time; a daily habit (from "pages a day") until another is set. */
    val goal: StateFlow<ReadingGoal> = goalState.asStateFlow()

    /** Whether the user has set a goal (otherwise [goal] is the default, a page a day from today). */
    val goalChosen: Boolean get() = prefs.contains(KEY_GOAL)

    private val historyState = MutableStateFlow(readHistory())
    /** Goals that were finished or ended, newest first. */
    val history: StateFlow<List<GoalRecord>> = historyState.asStateFlow()

    /**
     * Starts [next], ending the goal before it. A goal with an end (juz, surahs, whole readings) goes
     * into the history with what was read of it, finished or not; a daily habit just gives way.
     */
    fun setGoal(next: ReadingGoal, today: LocalDate = LocalDate.now()) {
        val current = goalState.value
        if (current.kind != GoalKind.DAILY && current != next) {
            val st = GoalMath.status(current, logState.value, today)
            val record = GoalRecord(current, st.complete, st.done, today)
            val list = (listOf(record) + historyState.value).take(50)
            prefs.edit().putString(KEY_HISTORY, list.joinToString("\n") { it.encode() }).apply()
            historyState.value = list
        }
        prefs.edit().putString(KEY_GOAL, next.encode()).apply()
        if (next.kind == GoalKind.DAILY) prefs.edit().putInt("daily_pages", next.amount).apply()
        goalState.value = next
    }

    /** Ends the current goal before its end: back to the daily habit. */
    fun endGoal(today: LocalDate = LocalDate.now()) = setGoal(ReadingGoal.daily(settingsState.value.dailyPages, today), today)

    private fun readGoal(): ReadingGoal =
        prefs.getString(KEY_GOAL, null)?.let(ReadingGoal::decode) ?: ReadingGoal.daily(prefs.getInt("daily_pages", 1), LocalDate.now())

    private fun readHistory(): List<GoalRecord> =
        prefs.getString(KEY_HISTORY, "")!!.split("\n").mapNotNull(GoalRecord::decode)

    /**
     * Saves a settings change. When it touches the reminders (on/off, times, window, al-Mulk), their
     * alarms are re-armed here, so callers need do nothing more.
     */
    fun update(change: (QuranSettings) -> QuranSettings) {
        val before = settingsState.value
        val next = change(before)
        prefs.edit()
            .putInt("daily_pages", next.dailyPages.coerceIn(1, 604))
            .putInt("seconds_per_page", next.secondsPerPage)
            .putString("theme", next.theme.name)
            .putString("order", next.order.name)
            .putString("chosen_surahs", next.chosenSurahs.joinToString(","))
            .putBoolean("reminder_on", next.reminderOn)
            .putInt("reminder_minute", next.reminderMinute)
            .putInt("ramadan_pages", next.ramadanPages)
            .putBoolean("sunnah_surahs", next.sunnahSurahs)
            .putBoolean("reminder_random", next.reminderRandom)
            .putInt("reminder_window_start", next.reminderWindowStart)
            .putInt("reminder_window_end", next.reminderWindowEnd)
            .putBoolean("mulk_reminder", next.mulkReminder)
            .putInt("mulk_minute", next.mulkMinute)
            .apply()
        settingsState.value = next
        if (next.remindersDiffer(before)) org.adhkaar.app.schedule.AlarmScheduler.scheduleQuran(appContext)
    }

    /** The last day the daily reminder ([QuranReminder.DAILY]) or al-Mulk's was shown, so a day never gets two. */
    fun reminderShownOn(reminder: QuranReminder): LocalDate? =
        prefs.getString(reminder.key, null)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

    fun setReminderShown(reminder: QuranReminder, day: LocalDate) {
        prefs.edit().putString(reminder.key, day.toString()).apply()
    }

    fun setLastPage(page: Int) {
        prefs.edit().putInt(KEY_LAST_PAGE, page).apply()
        lastPageState.value = page
    }

    /** The reader was left on [page]: it goes to the front of the recent pages. */
    fun addRecent(page: Int) {
        val next = (listOf(page) + recentState.value.filter { it != page }).take(6)
        if (next == recentState.value) return
        prefs.edit().putString(KEY_RECENT, next.joinToString(",")).apply()
        recentState.value = next
    }

    /**
     * Takes back pages counted a moment ago (the reader's Undo): out of today's log and, if this
     * pass had them only from today, out of the pass.
     */
    fun unmarkRead(pages: Collection<Int>, today: LocalDate = LocalDate.now()) {
        val keys = pages.map { "$today|$it" }.toSet()
        val log = logState.value - keys
        prefs.edit().putStringSet(KEY_LOG, log).apply()
        logState.value = log
        val readBefore = pages.filter { p -> log.any { it.endsWith("|$p") } }.toSet()
        val pass = passState.value - (pages.toSet() - readBefore)
        prefs.edit().putString(KEY_PASS, pass.sorted().joinToString(",")).apply()
        passState.value = pass
    }

    /** A page was open long enough: it counts for today and for the current pass. */
    fun markRead(page: Int, today: LocalDate = LocalDate.now()) {
        val key = "$today|$page"
        if (key !in logState.value) {
            val next = (logState.value + key).sortedBy { it.substringBefore('|') }.takeLast(8000).toSet()
            prefs.edit().putStringSet(KEY_LOG, next).apply()
            logState.value = next
            org.adhkaar.app.session.ProgressNotes.onPageRead(appContext, today)
        }
        if (page !in passState.value) {
            val next = passState.value + page
            prefs.edit().putString(KEY_PASS, next.sorted().joinToString(",")).apply()
            passState.value = next
            if (prefs.getString(KEY_PASS_STARTED, null) == null) prefs.edit().putString(KEY_PASS_STARTED, today.toString()).apply()
        }
    }

    /**
     * Time already spent today on pages not yet read, so a page turned away from and back to carries
     * on where it was, even after the reader or the app is closed. Kept for today only.
     */
    fun secondsOn(page: Int, today: LocalDate = LocalDate.now()): Int = pageTime(today)[page] ?: 0

    fun setSecondsOn(page: Int, seconds: Int, today: LocalDate = LocalDate.now()) {
        val times = pageTime(today).toMutableMap().apply { put(page, seconds) }
        pageTimes = today to times
        prefs.edit().putString(KEY_PAGE_TIME, "$today|" + times.entries.joinToString(",") { "${it.key}:${it.value}" }).apply()
    }

    private var pageTimes: Pair<LocalDate, Map<Int, Int>>? = null

    private fun pageTime(today: LocalDate): Map<Int, Int> {
        pageTimes?.let { (day, times) -> if (day == today) return times }
        val saved = prefs.getString(KEY_PAGE_TIME, "")!!
        val times = if (saved.substringBefore('|') == today.toString()) {
            saved.substringAfter('|').split(',').mapNotNull { e ->
                val page = e.substringBefore(':').toIntOrNull()
                val secs = e.substringAfter(':').toIntOrNull()
                if (page != null && secs != null) page to secs else null
            }.toMap()
        } else emptyMap()
        pageTimes = today to times
        return times
    }

    fun passStarted(): LocalDate? = prefs.getString(KEY_PASS_STARTED, null)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

    /** How many times the whole Qur'an has been read here. */
    fun completedPasses(): Int = prefs.getInt(KEY_PASSES, 0)

    /** The whole Qur'an has been read: count it and begin a new pass. */
    fun finishPass() {
        prefs.edit().putInt(KEY_PASSES, completedPasses() + 1).remove(KEY_PASS).remove(KEY_PASS_STARTED).apply()
        passState.value = emptySet()
    }

    fun toggleSaved(ayah: Int) {
        val next = savedState.value.let { if (ayah in it) it - ayah else it + ayah }
        prefs.edit().putStringSet(KEY_SAVED, next.map(Int::toString).toSet()).apply()
        savedState.value = next
    }

    private fun readSettings() = QuranSettings(
        dailyPages = prefs.getInt("daily_pages", 1),
        secondsPerPage = prefs.getInt("seconds_per_page", 90),
        theme = runCatching { PageTheme.valueOf(prefs.getString("theme", null)!!) }.getOrDefault(PageTheme.AUTO),
        order = runCatching { ReadingOrder.valueOf(prefs.getString("order", null)!!) }.getOrDefault(ReadingOrder.CONTINUE),
        chosenSurahs = prefs.getString("chosen_surahs", "")!!.split(',').mapNotNull { it.toIntOrNull() }.filter { it in 1..114 },
        reminderOn = prefs.getBoolean("reminder_on", false),
        reminderMinute = prefs.getInt("reminder_minute", 6 * 60 + 15),
        ramadanPages = prefs.getInt("ramadan_pages", 20),
        sunnahSurahs = prefs.getBoolean("sunnah_surahs", true),
        reminderRandom = prefs.getBoolean("reminder_random", false),
        reminderWindowStart = prefs.getInt("reminder_window_start", 9 * 60),
        reminderWindowEnd = prefs.getInt("reminder_window_end", 21 * 60),
        mulkReminder = prefs.getBoolean("mulk_reminder", true),
        mulkMinute = prefs.getInt("mulk_minute", QuranSettings.MULK_AFTER_ISHA),
    )

    private fun readPass(): Set<Int> = prefs.getString(KEY_PASS, "")!!.split(',').mapNotNull { it.toIntOrNull() }.toSet()

    companion object {
        private const val KEY_LAST_PAGE = "last_page"
        private const val KEY_LOG = "read_log"
        private const val KEY_PASS = "pass_pages"
        private const val KEY_PASS_STARTED = "pass_started"
        private const val KEY_PASSES = "passes"
        private const val KEY_SAVED = "saved_ayahs"
        private const val KEY_GOAL = "goal"
        private const val KEY_HISTORY = "goal_history"
        private const val KEY_PAGE_TIME = "page_time"
        private const val KEY_RECENT = "recent_pages"

        @Volatile private var instance: QuranStore? = null
        fun get(context: Context): QuranStore = instance ?: synchronized(this) {
            instance ?: QuranStore(context).also { instance = it }
        }
    }
}

/** The day's reading. Pure, so it can be unit tested. */
object QuranPlan {
    fun pagesReadOn(log: Set<String>, date: LocalDate): Int = log.count { it.startsWith("$date|") }

    /** Today's pages: the daily habit's, or the goal's share of what's left over the days left. */
    fun target(goal: ReadingGoal, log: Set<String>, today: LocalDate): Int = GoalMath.status(goal, log, today).share

    /**
     * The page today's reading opens on. CONTINUE: the page after the last one read (or the last
     * one, if it isn't read yet). CHOSEN: the first unread page of the chosen surahs, in order.
     * RANDOM: a page from the choice, the same one all day.
     */
    fun startPage(
        settings: QuranSettings,
        lastPage: Int,
        pass: Set<Int>,
        today: LocalDate,
        goal: ReadingGoal? = null,
        log: Set<String> = emptySet(),
        pagesOfSurah: (Int) -> IntRange,
    ): Int {
        // A goal of chosen surahs reads them through in order: the first of their pages not yet read in it.
        if (goal != null && goal.kind == GoalKind.PORTIONS && goal.pageSet.isNotEmpty()) {
            val read = log.mapNotNull { e ->
                val date = runCatching { LocalDate.parse(e.substringBefore('|')) }.getOrNull()
                if (date != null && date >= goal.start) e.substringAfter('|').toIntOrNull() else null
            }.toSet()
            val ordered = goal.pages.flatMap { it.toList() }.distinct()
            return ordered.firstOrNull { it !in read } ?: ordered.first()
        }
        val pool = settings.chosenSurahs.flatMap { pagesOfSurah(it).toList() }.distinct()
        return when (settings.order) {
            ReadingOrder.CONTINUE -> if (lastPage in pass) (lastPage % Quran.PAGES) + 1 else lastPage
            ReadingOrder.CHOSEN -> pool.firstOrNull { it !in pass } ?: pool.firstOrNull() ?: lastPage
            ReadingOrder.RANDOM -> {
                val from = pool.ifEmpty { (1..Quran.PAGES).toList() }
                from[Math.floorMod(today.toEpochDay() * 31 + 7, from.size.toLong()).toInt()]
            }
        }
    }

    /**
     * When the current pass through the Qur'an will end at today's pace: the pages left over the
     * average read per day since the pass began, or null before there is a pace.
     */
    fun finishDate(pass: Set<Int>, started: LocalDate?, today: LocalDate): LocalDate? {
        started ?: return null
        val days = java.time.temporal.ChronoUnit.DAYS.between(started, today) + 1
        if (pass.isEmpty() || days <= 0) return null
        val perDay = pass.size.toDouble() / days
        val left = Quran.PAGES - pass.size
        return today.plusDays(kotlin.math.ceil(left / perDay).toLong())
    }
}
