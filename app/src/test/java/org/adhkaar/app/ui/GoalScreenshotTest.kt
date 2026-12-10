package org.adhkaar.app.ui

import android.content.Context
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToKey
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.adhkaar.app.data.SessionType
import org.adhkaar.app.data.SettingsStore
import org.adhkaar.app.data.quran.GoalKind
import org.adhkaar.app.data.quran.GoalSpan
import org.adhkaar.app.data.quran.QuranStore
import org.adhkaar.app.data.quran.ReadingGoal
import org.adhkaar.app.ui.components.AuraBackground
import org.adhkaar.app.ui.quran.GoalEditor
import org.adhkaar.app.ui.quran.QuranScreen
import org.adhkaar.app.ui.quran.QuranSettingsSheet
import org.adhkaar.app.ui.quran.PortionPicker
import org.adhkaar.app.ui.quran.Portions
import org.adhkaar.app.ui.theme.AdhkaarTheme
import org.adhkaar.app.ui.theme.Auras
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/**
 * The reading-goal screens, for review without a phone. Output: docs/screenshots/quran-*.png, shown in docs/screens.html.
 * Run: ./gradlew :app:testDebugUnitTest --tests "org.adhkaar.app.ui.GoalScreenshotTest"
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w393dp-h852dp-xhdpi")
class GoalScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private val today = LocalDate.now()
    private lateinit var store: QuranStore

    @Before
    fun setUp() {
        SettingsStore.get(context).update { it.copy(onboarded = true) }
        // A fresh store for each test: the singleton would otherwise carry one test's reading into the next.
        QuranStore::class.java.getDeclaredField("instance").apply { isAccessible = true }.set(null, null)
        store = QuranStore.get(context)
        store.setLastPage(41)
        // What the tab last showed is kept while the app runs; each test starts as a fresh open.
        org.adhkaar.app.ui.quran.Shown.reset()
    }

    private fun read(daysAgo: Long, vararg pages: Int) = pages.forEach { store.markRead(it, today.minusDays(daysAgo)) }

    private fun shoot(name: String, settle: Long = 3_000, act: () -> Unit = {}, content: @Composable () -> Unit) {
        compose.setContent { AdhkaarTheme(Auras.of(SessionType.EVENING)) { AuraBackground(Modifier.fillMaxSize()) { content() } } }
        compose.mainClock.advanceTimeBy(settle)
        // The mushaf page is laid out off the main thread, in real time.
        repeat(8) {
            Thread.sleep(250)
            compose.waitForIdle()
        }
        compose.mainClock.advanceTimeBy(1_500)
        act()
        compose.mainClock.advanceTimeBy(1_500)
        compose.waitForIdle()
        captureScreenRoboImage("../docs/screenshots/quran-$name.png")
    }

    @Composable
    private fun tab(query: String? = null) = QuranScreen(onRead = { _, _, _ -> }, onOpenSettings = {}, onOpenGoal = {}, initialQuery = query)

    @Test
    fun tabDaily() {
        store.setGoal(ReadingGoal.daily(2, today), today)
        read(0, 40)
        // A lookup and a half-read page, on the Recent row.
        store.addRecent(255)
        store.addRecent(42)
        store.setSecondsOn(42, 50, today)
        shoot("1-tab-daily") { tab() }
    }

    @Test
    fun tabJuz() {
        store.setGoal(ReadingGoal(GoalKind.JUZ, 5, today.minusDays(4), today.minusDays(4).plusMonths(1).minusDays(1), GoalSpan.MONTH), today.minusDays(4))
        read(3, 1, 2, 3, 4)
        read(2, 5, 6, 7)
        read(1, 8, 9, 10, 11)
        read(0, 12, 13)
        shoot("2-tab-juz-month") { tab() }
    }

    @Test
    fun tabWaitingForRamadan() {
        val start = today.plusDays(12)
        store.setGoal(ReadingGoal(GoalKind.KHATM, 2, start, start.plusDays(29), GoalSpan.RAMADAN), today)
        shoot("3-tab-khatm-ramadan-waiting") { tab() }
    }

    @Test
    fun tabComplete() {
        store.setGoal(ReadingGoal(GoalKind.JUZ, 1, today.minusDays(2), today.plusDays(4), GoalSpan.WEEK), today.minusDays(2))
        read(1, *(1..12).toList().toIntArray())
        read(0, *(13..20).toList().toIntArray())
        shoot("4-tab-complete") { tab() }
    }

    @Test
    fun editorDaily() = shoot("5-editor-daily") { GoalEditor(onDismiss = {}) }

    @Test
    fun editorJuz() = shoot("6-editor-juz", act = { compose.onNodeWithText("Juz").performClick() }) { GoalEditor(onDismiss = {}) }

    @Test
    fun editorWhen() {
        store.setGoal(ReadingGoal(GoalKind.JUZ, 5, today, today.plusMonths(1).minusDays(1), GoalSpan.MONTH), today)
        shoot("7-editor-when", act = { compose.onNodeWithText("this month").performClick() }) { GoalEditor(onDismiss = {}) }
    }

    @Test
    fun editorQuran() = shoot("8-editor-quran", act = { compose.onNodeWithText("Qur'an").performClick() }) { GoalEditor(onDismiss = {}) }

    @Test
    fun editorPortionsReplacing() {
        store.setGoal(
            ReadingGoal(GoalKind.PORTIONS, 3, today, today.plusDays(6), GoalSpan.WEEK, listOf(18, 67), listOf(293..304, 562..564), listOf(30)),
            today,
        )
        shoot("9-editor-portions") { GoalEditor(onDismiss = {}) }
    }

    @Test
    fun pickerSurahs() = shoot("10-picker-surahs") { PortionPicker(Portions(listOf(18, 36, 67)), onDismiss = {}) {} }

    @Test
    fun pickerJuz() = shoot("11-picker-juz") { PortionPicker(Portions(juz = listOf(1, 30)), onDismiss = {}) {} }

    @Test
    fun pickerHizb() = shoot("12-picker-hizb") { PortionPicker(Portions(hizb = listOf(59, 60)), onDismiss = {}) {} }

    @Test
    fun settingsSheet() {
        store.setGoal(ReadingGoal(GoalKind.JUZ, 5, today, today.plusMonths(1).minusDays(1), GoalSpan.MONTH), today)
        shoot("13-settings") { QuranSettingsSheet {} }
    }

    @Test
    fun goalPage() {
        store.setGoal(ReadingGoal(GoalKind.JUZ, 1, today.minusDays(9), today.minusDays(3), GoalSpan.WEEK), today.minusDays(9))
        read(8, *(1..20).toList().toIntArray())
        store.setGoal(ReadingGoal(GoalKind.JUZ, 5, today.minusDays(4), today.minusDays(4).plusMonths(1).minusDays(1), GoalSpan.MONTH), today.minusDays(4))
        read(2, 21, 22, 23, 24, 25)
        read(0, 26, 27)
        shoot("14-goal-page") { org.adhkaar.app.ui.quran.GoalPage {} }
    }

    @Test
    fun goalHistory() {
        // Six goals before this one: four finished, two ended part-way.
        val records = listOf(
            org.adhkaar.app.data.quran.GoalRecord(ReadingGoal(GoalKind.JUZ, 2, today.minusDays(20), today.minusDays(14), GoalSpan.WEEK), true, 40, today.minusDays(14)),
            org.adhkaar.app.data.quran.GoalRecord(ReadingGoal(GoalKind.PORTIONS, 0, today.minusDays(40), today.minusDays(25), GoalSpan.DATE, surahs = listOf(18), pages = listOf(293..304)), true, 12, today.minusDays(27)),
            org.adhkaar.app.data.quran.GoalRecord(ReadingGoal(GoalKind.PAGES, 60, today.minusDays(70), today.minusDays(41), GoalSpan.MONTH), false, 38, today.minusDays(45)),
            org.adhkaar.app.data.quran.GoalRecord(ReadingGoal(GoalKind.KHATM, 1, today.minusDays(330), today.minusDays(300), GoalSpan.RAMADAN), true, 604, today.minusDays(301)),
            org.adhkaar.app.data.quran.GoalRecord(ReadingGoal(GoalKind.JUZ, 1, today.minusDays(340), today.minusDays(334), GoalSpan.WEEK), false, 9, today.minusDays(334)),
            org.adhkaar.app.data.quran.GoalRecord(ReadingGoal(GoalKind.PAGES, 30, today.minusDays(380), today.minusDays(351), GoalSpan.MONTH), true, 30, today.minusDays(352)),
        )
        context.getSharedPreferences("quran", Context.MODE_PRIVATE).edit().putString("goal_history", records.joinToString("\n") { it.encode() }).commit()
        QuranStore::class.java.getDeclaredField("instance").apply { isAccessible = true }.set(null, null)
        store = QuranStore.get(context)
        store.setGoal(ReadingGoal(GoalKind.JUZ, 5, today.minusDays(4), today.minusDays(4).plusMonths(1).minusDays(1), GoalSpan.MONTH), today.minusDays(4))
        read(2, 21, 22, 23, 24, 25)
        shoot("30-goal-history", act = {
            compose.onNodeWithText("Show all 6").performScrollTo().performClick()
            compose.mainClock.advanceTimeBy(1_000)
            compose.onNodeWithText("Show fewer").performScrollTo()
        }) { org.adhkaar.app.ui.quran.GoalPage {} }
    }

    @Test
    fun skyInRamadan() {
        // The 24th of Ramadan, a streak of thirty: the last twenty-three days in Ramadan's gold.
        val state = org.adhkaar.app.data.SessionState.get(context)
        context.getSharedPreferences("session", Context.MODE_PRIVATE).edit().putString("first_seen", today.minusDays(35).toString()).commit()
        for (ago in 1L..30L) {
            state.complete(org.adhkaar.app.data.SessionType.MORNING, today.minusDays(ago), 6 * 60)
            state.complete(org.adhkaar.app.data.SessionType.EVENING, today.minusDays(ago), 17 * 60)
            if (ago < 20) read(ago, (ago * 2).toInt())
        }
        org.adhkaar.app.data.Ramadan.preview = org.adhkaar.app.data.Ramadan.Today(
            24, org.adhkaar.app.data.Ramadan.Phase.NIGHT, java.time.LocalTime.of(5, 20), java.time.LocalTime.of(18, 40), true, 25,
        )
        try {
            shoot("31-sky-ramadan") { org.adhkaar.app.ui.home.StreakSheet(emptySet(), today) {} }
        } finally {
            org.adhkaar.app.data.Ramadan.preview = null
        }
    }

    @Test
    fun goalPageReminders() {
        store.update { it.copy(reminderOn = true, reminderRandom = false, mulkReminder = true) }
        shoot("15-goal-page-reminders", act = { compose.onNodeWithText("Al-Mulk at night").performScrollTo() }) { org.adhkaar.app.ui.quran.GoalPage {} }
    }

    @Test
    fun searchEmpty() {
        store.addRecent(255)
        store.addRecent(42)
        store.setSecondsOn(42, 50, today)
        shoot("16-search-empty") { tab("") }
    }

    @Test
    fun searchEnglish() = shoot("17-search-english") { tab("mercy") }

    @Test
    fun searchArabic() = shoot("18-search-arabic") { tab("الرحمن الرحيم") }

    @Test
    fun searchRef() = shoot("19-search-ref") { tab("2:255") }

    @Test
    fun searchSurah() = shoot("20-search-surah") { tab("kahf") }

    @Test
    fun readerLooking() = shoot("21-reader-looking") { org.adhkaar.app.ui.quran.QuranReader(50, onClose = {}, counting = false) }

    @Test
    fun readerLookingNote() = shoot("22-reader-note", act = { compose.onNodeWithText(":", substring = true).performClick() }) {
        org.adhkaar.app.ui.quran.QuranReader(50, onClose = {}, counting = false)
    }

    @Test
    fun readerFound() = shoot("23-reader-found-ayah", settle = 0) {
        org.adhkaar.app.ui.quran.QuranReader(42, onClose = {}, counting = false, focusAyah = org.adhkaar.app.data.quran.Quran.index(2, 255))
    }

    @Test
    fun readerShot() {
        org.adhkaar.app.ui.share.ScreenshotPreview.shot = true
        try { shoot("25-reader-screenshot") { org.adhkaar.app.ui.quran.QuranReader(50, onClose = {}, counting = false) } }
        finally { org.adhkaar.app.ui.share.ScreenshotPreview.shot = false }
    }

    @Test
    fun readerPick() {
        org.adhkaar.app.ui.share.ScreenshotPreview.picking = true
        try { shoot("26-reader-pick-ayah") { org.adhkaar.app.ui.quran.QuranReader(50, onClose = {}, counting = false) } }
        finally { org.adhkaar.app.ui.share.ScreenshotPreview.picking = false }
    }

    @Test
    fun readerTip() {
        org.adhkaar.app.ui.components.Tips.preview = true
        try { shoot("27-reader-ayah-tip") { org.adhkaar.app.ui.quran.QuranReader(50, onClose = {}, counting = false) } }
        finally { org.adhkaar.app.ui.components.Tips.preview = false }
    }

    @Test
    fun readerHeading() = shoot("24-reader-heading") { org.adhkaar.app.ui.quran.QuranReader(151, onClose = {}, counting = false) }

    @Test
    fun tabHeading() {
        store.setLastPage(150)
        read(1, 150)
        shoot("25-tab-heading") { tab() }
    }

    @Test
    fun tabNight() {
        store.setLastPage(150)
        read(1, 150)
        store.update { it.copy(theme = org.adhkaar.app.data.quran.PageTheme.NIGHT) }
        shoot("30-tab-night") { tab() }
    }

    @Test
    fun tabSaved() {
        val q = org.adhkaar.app.data.quran.Quran
        listOf(q.index(2, 255), q.index(2, 286), q.index(18, 10), q.index(94, 5), q.index(94, 6)).forEach { store.toggleSaved(it) }
        shoot("26-tab-saved", act = {
            compose.onNodeWithText("Saved").performClick()
            compose.mainClock.advanceTimeBy(1_000)
            compose.onNode(androidx.compose.ui.test.hasScrollToKeyAction()).performScrollToKey("browse")
        }) { tab() }
    }

    @Test
    fun readerCountingHint() {
        org.adhkaar.app.ui.quran.ReadingHintTime.shownMillis = 600_000L
        shoot("27-reader-counting-hint") { org.adhkaar.app.ui.quran.QuranReader(50, onClose = {}, counting = true) }
    }

    @Test
    fun readerLookingHint() {
        org.adhkaar.app.ui.quran.ReadingHintTime.shownMillis = 600_000L
        shoot("28-reader-looking-hint") { org.adhkaar.app.ui.quran.QuranReader(50, onClose = {}, counting = false) }
    }

    @Test
    fun sky() {
        // Forty days in: one missed day a grace covered, a Qur'an goal kept most days.
        val state = org.adhkaar.app.data.SessionState.get(context)
        context.getSharedPreferences("session", Context.MODE_PRIVATE).edit().putString("first_seen", today.minusDays(45).toString()).commit()
        store.setGoal(ReadingGoal.daily(2, today.minusDays(45)), today.minusDays(45))
        for (ago in 1L..40L) {
            if (ago == 9L) continue
            state.complete(org.adhkaar.app.data.SessionType.MORNING, today.minusDays(ago), 6 * 60)
            state.complete(org.adhkaar.app.data.SessionType.EVENING, today.minusDays(ago), 17 * 60)
            read(ago, (ago * 2).toInt(), (ago * 2 + 1).toInt())
        }
        state.complete(org.adhkaar.app.data.SessionType.MORNING, today, 6 * 60)
        shoot("29-sky") { org.adhkaar.app.ui.home.StreakSheet(emptySet(), today) {} }
    }
}
