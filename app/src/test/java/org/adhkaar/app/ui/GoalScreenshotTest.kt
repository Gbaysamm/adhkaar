package org.adhkaar.app.ui

import android.content.Context
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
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
    fun readerHeading() = shoot("24-reader-heading") { org.adhkaar.app.ui.quran.QuranReader(151, onClose = {}, counting = false) }
}
