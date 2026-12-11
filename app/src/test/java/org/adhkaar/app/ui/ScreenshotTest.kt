package org.adhkaar.app.ui

import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.platform.testTag
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.ui.test.performClick
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.adhkaar.app.R
import org.adhkaar.app.data.AdhkaarRepository
import org.adhkaar.app.data.SessionState
import org.adhkaar.app.data.SessionType
import org.adhkaar.app.data.SettingsStore
import org.adhkaar.app.data.Strictness
import org.adhkaar.app.ui.components.AuraBackground
import org.adhkaar.app.ui.library.LibraryScreen
import org.adhkaar.app.ui.share.forShare
import androidx.compose.foundation.layout.fillMaxWidth
import org.adhkaar.app.ui.session.CollectionSessionScreen
import org.adhkaar.app.ui.session.CompletionView
import org.adhkaar.app.ui.session.SessionScreen
import org.adhkaar.app.ui.session.Summary
import org.adhkaar.app.ui.settings.SettingsScreen
import org.adhkaar.app.ui.setup.SetupScreen
import org.adhkaar.app.ui.theme.AdhkaarTheme
import org.adhkaar.app.ui.theme.Auras
import org.adhkaar.app.ui.home.DaySky
import org.adhkaar.app.ui.home.SkyEnd
import androidx.compose.ui.test.onChildren
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.onFirst
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.mutableStateOf
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/**
 * Renders the main screens to docs/screenshots so the UI can be reviewed without a device.
 * Run: ./gradlew testDebugUnitTest --tests "*ScreenshotTest*"
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w393dp-h852dp-xhdpi")
class ScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val context: Context get() = ApplicationProvider.getApplicationContext()

    @Before
    fun setUp() {
        SettingsStore.get(context).update {
            it.copy(
                onboarded = true,
                strictness = Strictness.LOCKDOWN,
                latitude = 6.5244,
                longitude = 3.3792,
                showTransliteration = true,
                showTranslation = true,
            )
        }
        val state = SessionState.get(context)
        state.clearPending()
        // A believable week: most days done, a couple of gaps.
        val today = LocalDate.now()
        listOf(1L to true, 2L to true, 3L to false, 4L to true).forEach { (ago, both) ->
            state.complete(SessionType.MORNING, today.minusDays(ago))
            if (both) state.complete(SessionType.EVENING, today.minusDays(ago))
        }
        state.complete(SessionType.MORNING, today)
    }

    private fun shoot(name: String, content: @Composable () -> Unit) {
        compose.setContent { content() }
        // Let entry animations finish.
        compose.mainClock.advanceTimeBy(3_000)
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("../docs/screenshots/$name.png")
    }

    @Composable
    private fun Screen(type: SessionType = SessionType.EVENING, content: @Composable () -> Unit) {
        AdhkaarTheme(Auras.of(type)) { AuraBackground(Modifier.fillMaxSize()) { content() } }
    }

    @Test
    fun today() = shoot("today") { AppRoot() }

    @Test
    @Config(qualifiers = "w393dp-h3600dp-xhdpi")
    fun todayFull() {
        shoot("today-full") { AppRoot() }
        // The parts that are new, captured on their own for the preview board.
        compose.onNodeWithTag("events").captureRoboImage("../docs/screenshots/new-events.png")
        compose.onNodeWithTag("prayers").captureRoboImage("../docs/screenshots/new-prayers.png")
    }

    @Test
    @Config(qualifiers = "w393dp-h1300dp-xhdpi")
    fun library() = shoot("library") { Screen { LibraryScreen(onOpenCollection = {}) } }

    @Test
    @Config(qualifiers = "w393dp-h1700dp-xhdpi")
    fun collectionDetail() {
        compose.setContent { Screen { LibraryScreen(onOpenCollection = {}) } }
        compose.onNodeWithText("After salah").performClick()
        compose.mainClock.advanceTimeBy(3_000)
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("../docs/screenshots/new-collection-after-salah.png")
    }

    @Test
    fun collectionSession() = shoot("new-collection-session") {
        AdhkaarTheme(Auras.evening) { CollectionSessionScreen("before_sleep", onFinish = {}) }
    }

    @Test
    fun collectionComplete() = shoot("new-collection-complete") {
        AdhkaarTheme(Auras.evening) {
            CompletionView(
                headline = "Rest now,\nin His keeping",
                quote = "When you go to your bed, recite Ayat al-Kursi, and a guardian from Allah will remain with you, and no devil will come near you until morning.",
                reference = "al-Bukhari 5010",
                summary = Summary(12, 6, 1, "Time today"),
                onDone = {},
            )
        }
    }

    @Test
    @Config(qualifiers = "w393dp-h3000dp-xhdpi")
    fun guide() {
        shoot("guide") { Screen { org.adhkaar.app.ui.settings.GuideScreen(onBack = {}) } }
    }

    @Test
    @Config(qualifiers = "w393dp-h4600dp-xhdpi")
    fun settings() {
        shoot("settings") { Screen { SettingsScreen(onOpenSetup = {}, onOpenPrayerTimes = {}, onOpenGuide = {}) } }
        listOf("reminders", "hijri", "language", "reading").forEach {
            compose.onNodeWithTag(it).captureRoboImage("../docs/screenshots/new-settings-$it.png")
        }
    }

    /** The language picker, opened. It's a dialog, so capture the whole screen. */
    @Test
    fun languagePicker() {
        compose.setContent { Screen { SettingsScreen(onOpenSetup = {}, onOpenPrayerTimes = {}, onOpenGuide = {}) } }
        compose.mainClock.advanceTimeBy(3_000)
        compose.onNodeWithTag("language").performScrollTo().onChildren().onFirst().performClick()
        compose.mainClock.advanceTimeBy(1_000)
        compose.waitForIdle()
        captureScreenRoboImage("../docs/screenshots/new-language-picker.png")
    }

    /** The sky at the top of Today, at three points in the day. */
    @Test
    @Config(qualifiers = "w393dp-h852dp-xhdpi")
    fun daySky() {
        var progress by mutableStateOf(0.08f)
        compose.setContent {
            Screen {
                Column(Modifier.padding(horizontal = 20.dp)) {
                    DaySky(
                        progress,
                        SkyEnd("Morning", "Done", done = true),
                        SkyEnd("Evening", "4:30 PM", done = false),
                    )
                }
            }
        }
        listOf("morning" to 0.08f, "noon" to 0.5f, "afternoon" to 0.72f, "evening" to 1f).forEach { (name, p) ->
            progress = p
            compose.mainClock.advanceTimeBy(3_000)
            compose.waitForIdle()
            compose.onRoot().captureRoboImage("../docs/screenshots/new-sky-$name.png")
        }
    }

    @Test
    @Config(qualifiers = "w393dp-h1100dp-xhdpi")
    fun setup() {
        SettingsStore.get(context).update { it.copy(strictness = Strictness.LOCKDOWN) }
        shoot("setup") { Screen { SetupScreen(onBack = {}) } }
    }

    private fun startSessionWithProgress(type: SessionType) {
        val state = SessionState.get(context)
        state.start(type, LocalDate.now(), System.currentTimeMillis(), enforced = true)
        val items = AdhkaarRepository.forSession(context, type)
        state.saveProgress(mapOf(items[0].id to items[0].count, items[1].id to items[1].count, items[2].id to 1))
    }

    @Test
    fun sessionMorning() {
        startSessionWithProgress(SessionType.MORNING)
        shoot("session-morning") { AdhkaarTheme(Auras.dawn) { SessionScreen(SessionType.MORNING, onFinish = {}) } }
    }

    /** The last minutes of a reminder's window: in place of "Take a break", the last call. */
    @Test
    fun sessionLastCall() {
        val now = System.currentTimeMillis()
        val state = SessionState.get(context)
        state.start(SessionType.MORNING, LocalDate.now(), now - 30 * 60_000L, enforced = true)
        state.fix(now + 8 * 60_000L, org.adhkaar.app.data.Strictness.LOCKDOWN)
        val items = AdhkaarRepository.forSession(context, SessionType.MORNING)
        state.saveProgress(mapOf(items[0].id to items[0].count, items[1].id to items[1].count, items[2].id to 1))
        shoot("session-last-call") { AdhkaarTheme(Auras.dawn) { SessionScreen(SessionType.MORNING, onFinish = {}) } }
    }

    @Test
    fun sessionScreenshot() {
        startSessionWithProgress(SessionType.MORNING)
        org.adhkaar.app.ui.share.ScreenshotPreview.shot = true
        try { shoot("session-screenshot") { AdhkaarTheme(Auras.dawn) { SessionScreen(SessionType.MORNING, onFinish = {}) } } }
        finally { org.adhkaar.app.ui.share.ScreenshotPreview.shot = false }
    }

    /** One-time tips in a session: share any dhikr as a card, and hold the circle to move on. */
    @Test
    fun sessionTips() {
        startSessionWithProgress(SessionType.MORNING)
        org.adhkaar.app.ui.components.Tips.preview = true
        try { shoot("session-tips") { AdhkaarTheme(Auras.dawn) { SessionScreen(SessionType.MORNING, onFinish = {}) } } }
        finally { org.adhkaar.app.ui.components.Tips.preview = false }
    }

    @Test
    fun sessionEvening() {
        startSessionWithProgress(SessionType.EVENING)
        shoot("session-evening") { AdhkaarTheme(Auras.evening) { SessionScreen(SessionType.EVENING, onFinish = {}) } }
    }

    /** The reading menu, opened. It's a popup, so capture the whole screen rather than the root. */
    @Test
    fun sessionReadingMenu() {
        startSessionWithProgress(SessionType.EVENING)
        compose.setContent { AdhkaarTheme(Auras.evening) { SessionScreen(SessionType.EVENING, onFinish = {}) } }
        compose.mainClock.advanceTimeBy(3_000)
        compose.onNodeWithContentDescription("Reading options").performClick()
        compose.mainClock.advanceTimeBy(1_000)
        compose.waitForIdle()
        captureScreenRoboImage("../docs/screenshots/new-reading-menu.png")
    }

    @Test
    @Config(qualifiers = "w393dp-h1100dp-xhdpi")
    fun libraryFavourites() {
        val state = SessionState.get(context)
        listOf("sayyid_al_istighfar", "ayat_al_kursi", "hasbiyallah")
            .filter { it !in state.favoritesFlow.value }
            .forEach { state.toggleFavorite(it) }
        compose.setContent { Screen { LibraryScreen(onOpenCollection = {}) } }
        compose.onNodeWithText("Favourites").performClick()
        compose.mainClock.advanceTimeBy(3_000)
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("../docs/screenshots/new-favourites.png")
    }

    @Test
    @Config(qualifiers = "w393dp-h2900dp-xhdpi")
    fun insights() {
        // Six weeks of believable history: mornings most days, evenings less often, Fridays strongest.
        val state = SessionState.get(context)
        val today = LocalDate.now()
        val random = java.util.Random(7)
        for (ago in 1L..42L) {
            val d = today.minusDays(ago)
            val friday = d.dayOfWeek == java.time.DayOfWeek.FRIDAY
            if (friday || random.nextFloat() < 0.75f) state.complete(SessionType.MORNING, d, 5 * 60 + 40 + random.nextInt(30))
            if (friday || random.nextFloat() < 0.5f) state.complete(SessionType.EVENING, d, 16 * 60 + random.nextInt(50))
            if (random.nextFloat() < 0.6f) state.logCollection("after_salah", d)
            if (random.nextFloat() < 0.35f) state.logCollection("before_sleep", d)
        }
        // A month of Qur'an: most days a page or a few, a run up to today.
        val quran = org.adhkaar.app.data.quran.QuranStore.get(context)
        var page = 1
        for (ago in 29L downTo 0L) {
            if (ago in 12L..14L || (ago > 14 && random.nextFloat() < 0.3f)) continue
            val n = 1 + random.nextInt(4)
            (page until page + n).forEach { quran.markRead(it, today.minusDays(ago)) }
            page += n
        }
        shoot("new-insights") { Screen { org.adhkaar.app.ui.insights.InsightsScreen() } }
    }

    @Test
    @Config(qualifiers = "w393dp-h1300dp-xhdpi")
    fun myDuas() {
        val store = org.adhkaar.app.data.UserDuaStore.get(context)
        store.flow.value.forEach { store.delete(it.id) }
        store.save(org.adhkaar.app.data.UserDua(
            id = "user_parents", title = "For my parents",
            arabic = "رَبِّ ارْحَمْهُمَا كَمَا رَبَّيَانِي صَغِيرًا",
            translation = "My Lord, have mercy on them as they raised me when I was small.",
            count = 3, inMorning = true, inEvening = true,
        ))
        store.save(org.adhkaar.app.data.UserDua(
            id = "user_exam", title = "Before my exam",
            translation = "O Allah, make it easy for me, and let me remember what I have learnt.",
            inMorning = true,
        ))
        compose.setContent { Screen { LibraryScreen(onOpenCollection = {}) } }
        compose.onNodeWithText("My duas").performClick()
        compose.mainClock.advanceTimeBy(3_000)
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("../docs/screenshots/new-my-duas.png")
        // A saved recording, so the editor shows its "Your recording" state.
        org.adhkaar.app.session.Recordings.saved(context, "user_parents").writeText("test")
        compose.onNodeWithText("For my parents").performClick()
        compose.mainClock.advanceTimeBy(3_000)
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("../docs/screenshots/new-dua-editor.png")
    }

    @Test
    fun shareCards() {
        val morning = AdhkaarRepository.forSession(context, SessionType.MORNING)
        val medium = morning.first { it.id == "sayyid_al_istighfar" }
        val long = morning.first { it.id == "ayat_al_kursi" }
        val short = morning.first { it.id == "subhanallahi_wa_bihamdihi" }
        // An ayah, as the reader shares it: the mushaf's script, its surah and number as the name.
        val ayah = org.adhkaar.app.data.SessionDhikr(
            id = "ayah_94_5", title = "Ash-Sharh · 94:5", arabic = "فَإِنَّ مَعَ ٱلۡعُسۡرِ يُسۡرًا",
            transliteration = "", translation = "So, surely with hardship comes ease.", count = 1, reference = "Qur'an 94:5 · Rowwad Translation Center, QuranEnc.com", virtue = null,
        )
        val cases = listOf(
            "medium" to (medium to false),
            "short" to (short to false),
            "long" to (long to false),
            "ayah" to (ayah to true),
            "ayah-arabic" to (ayah.forShare(org.adhkaar.app.ui.share.ShareText.ARABIC) to true),
            "english" to (medium.forShare(org.adhkaar.app.ui.share.ShareText.ENGLISH) to false),
        )
        // One composition per test: switch the case through state.
        var shown by androidx.compose.runtime.mutableStateOf(cases.first().second)
        compose.setContent {
            Screen {
                androidx.compose.foundation.layout.Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    // The card, exactly as it is exported.
                    org.adhkaar.app.ui.share.ShareCard(shown.first, Modifier.fillMaxWidth(if (org.adhkaar.app.ui.share.isLong(shown.first)) 0.8f else 1f).testTag("shareCard"), quran = shown.second)
                }
            }
        }
        cases.forEach { (name, case) ->
            shown = case
            compose.mainClock.advanceTimeBy(1_000)
            compose.waitForIdle()
            compose.onNodeWithTag("shareCard").captureRoboImage("../docs/screenshots/new-share-card-$name.png")
        }
    }

    @Test
    fun sessionWithAudio() {
        org.adhkaar.app.session.AudioLibrary.testOverride = setOf("ayat_al_kursi")
        SessionState.get(context).start(SessionType.MORNING, LocalDate.now(), System.currentTimeMillis(), enforced = false)
        shoot("new-session-audio") { AdhkaarTheme(Auras.dawn) { SessionScreen(SessionType.MORNING, onFinish = {}) } }
        org.adhkaar.app.session.AudioLibrary.testOverride = null
    }

    @Test
    @Config(qualifiers = "w393dp-h1400dp-xhdpi")
    fun salahReminders() = shoot("salah-reminders") { Screen { org.adhkaar.app.ui.settings.PrayerTimesScreen(onBack = {}) } }

    @Test
    fun bugReport() = shoot("contact") { Screen { org.adhkaar.app.ui.settings.ContactScreen(onBack = {}) } }

    @Test
    fun bugReportSent() = shoot("contact-sent") { Screen { org.adhkaar.app.ui.settings.ContactSentView(onBack = {}) } }

    /** What covers other apps in Lockdown until the adhkaar are done. */
    @Test
    fun lockdownBlock() = shoot("lockdown") {
        AdhkaarTheme(Auras.of(SessionType.MORNING)) {
            org.adhkaar.app.enforce.BlockScreen(SessionType.MORNING, remaining = 14, started = true, onReturn = {}, onCall = {})
        }
    }

    /** The cover in the last minutes: no break left, so it says this is the last call. */
    @Test
    fun lockdownBlockLastCall() = shoot("lockdown-last-call") {
        AdhkaarTheme(Auras.of(SessionType.MORNING)) {
            org.adhkaar.app.enforce.BlockScreen(SessionType.MORNING, remaining = 14, started = true, onReturn = {}, onCall = {}, lastCall = "8:52 AM")
        }
    }

    /** The Qur'an reminder under Lockdown: Pause tapped with no pause left before it lets go. */
    @Test
    fun quranPauseNone() = shoot("quran-pause-none") {
        Screen(SessionType.MORNING) { org.adhkaar.app.ui.quran.PauseDialog(emptyList(), onDismiss = {}) {} }
    }

    @Test
    fun leaveDialog() = shoot("session-leave") {
        Screen(SessionType.MORNING) { org.adhkaar.app.ui.session.LeaveDialog("Morning adhkaar", remaining = 9, total = 24, onStay = {}, onLeave = {}) }
    }

    @Test
    fun breakChoice() {
        val end = System.currentTimeMillis() + 75 * 60_000L
        compose.setContent { Screen(SessionType.MORNING) { org.adhkaar.app.ui.session.BreakControl(end, remaining = { 9 }, streak = { 22 }) {} } }
        compose.mainClock.advanceTimeBy(3_000)
        compose.onNodeWithText("Take a break", substring = true, ignoreCase = true).performClick()
        compose.mainClock.advanceTimeBy(3_000)
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("../docs/screenshots/session-break.png")
        // The gentle second ask, after choosing a time.
        compose.onNodeWithText("20").performClick()
        compose.onNodeWithText("Pause for 20 minutes").performClick()
        compose.mainClock.advanceTimeBy(3_000)
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("../docs/screenshots/session-break-confirm.png")
    }

    /** Under ten minutes before the window closes: no break fits, so the last call shows instead. */
    @Test
    fun breakLastCall() {
        val end = System.currentTimeMillis() + 8 * 60_000L
        compose.setContent { Screen(SessionType.MORNING) { org.adhkaar.app.ui.session.BreakControl(end, remaining = { 9 }, streak = { 22 }) {} } }
        compose.mainClock.advanceTimeBy(3_000)
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("../docs/screenshots/session-break-last.png")
    }

    /** The morning shelf once today's morning adhkaar are done (see setUp). */
    @Test
    @Config(qualifiers = "w393dp-h1400dp-xhdpi")
    fun morningShelfDone() = shoot("library-morning-done") {
        Screen(SessionType.MORNING) { LibraryScreen(onOpenCollection = {}, openShelf = SessionType.MORNING.key) }
    }

    @Test
    fun onboardingSteps() {
        SettingsStore.get(context).update { it.copy(onboarded = false) }
        compose.setContent { AppRoot() }
        compose.onNodeWithText("Get started").performClick()
        // Step 1: how to begin (your pace).
        compose.mainClock.advanceTimeBy(3_000)
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("../docs/screenshots/onboarding-step-1.png")
        repeat(2) { step ->
            compose.mainClock.advanceTimeBy(3_000)
            compose.onNodeWithText("Continue").performClick()
            compose.mainClock.advanceTimeBy(3_000)
            compose.waitForIdle()
            compose.onRoot().captureRoboImage("../docs/screenshots/onboarding-step-${step + 2}.png")
        }
    }

    @Test
    fun salahPopup() = shoot("salah-popup") {
        Screen(SessionType.MORNING) {
            org.adhkaar.app.session.PopupCard(org.adhkaar.app.session.ReminderPopup.Kind.Salah(org.adhkaar.app.data.Prayer.MAGHRIB), {}, {})
        }
    }

    @Test
    @Config(qualifiers = "w393dp-h2400dp-xhdpi")
    fun testKit() = shoot("test-kit") { Screen { org.adhkaar.app.ui.settings.TestKitScreen(onBack = {}, onOpenSetup = {}) } }

    @Test
    fun missed() {
        compose.setContent { Screen(SessionType.MORNING) { org.adhkaar.app.ui.home.MissedSheet(org.adhkaar.app.session.MissedAdhkaar.Missed(SessionType.MORNING, LocalDate.now()), {}, {}) } }
        compose.mainClock.advanceTimeBy(3_000)
        compose.waitForIdle()
        captureScreenRoboImage("../docs/screenshots/missed.png")
    }

    @Test
    fun completion() = shoot("complete") {
        AdhkaarTheme(Auras.dawn) { CompletionView(SessionType.MORNING, Summary(19, 8, 5), onDone = {}) }
    }

    /** The pop-up over a finished set: how it was, and a few more. */
    @Test
    fun afterSet() = shoot("after-set") { AfterSetAt(0) }

    @Test
    fun afterSetChosen() = shoot("after-set-chosen") { AfterSetAt(0, org.adhkaar.app.data.Feel.RIGHT) }

    @Test
    fun afterSetNext() = shoot("after-set-next") { AfterSetAt(1) }

    @androidx.compose.runtime.Composable
    private fun AfterSetAt(step: Int, feel: org.adhkaar.app.data.Feel? = null) {
        Screen(SessionType.MORNING) {
            val rest = org.adhkaar.app.data.AdhkaarRepository.forSession(context, SessionType.MORNING).takeLast(13)
            org.adhkaar.app.ui.session.AfterSetDialog(
                SessionType.MORNING, org.adhkaar.app.ui.session.Summary(8, 4, 5), question = true, onFeel = {},
                next = rest.take(3), all = rest, onNext = {}, onAll = {}, onDone = {}, startStep = step, startFeel = feel,
            )
        }
    }

    /** The Friday recap: a sample week, each page as it stands. */
    private fun sampleRecap(): org.adhkaar.app.data.PeriodRecap {
        val start = LocalDate.of(2026, 12, 4)
        val d = org.adhkaar.app.data.Habit.Day.KEPT
        return org.adhkaar.app.data.PeriodRecap(
            start = start,
            days = listOf(d, d, d, org.adhkaar.app.data.Habit.Day.GRACED, d, org.adhkaar.app.data.Habit.Day.MISSED, d),
            kept = 5, lastKept = 3, morning = 6, evening = 4, adhkaar = 142, minutes = 48,
            pages = 12, lastPages = 7, usualMorning = 6 * 60 + 40, usualEvening = 17 * 60 + 10,
            held = "x", heldTimes = 3, streak = 17,
            pagesByDay = listOf(2, 3, 1, 0, 2, 0, 4), fullDays = 3, collections = 9, extras = 14,
            goal = org.adhkaar.app.data.GoalWeek(daily = 2, metDays = 4), kahf = listOf(true),
        )
    }

    /** Ramadan as a month recap: steadier week by week. */
    private fun sampleMonth(): org.adhkaar.app.data.PeriodRecap {
        val K = org.adhkaar.app.data.Habit.Day.KEPT
        val M = org.adhkaar.app.data.Habit.Day.MISSED
        val G = org.adhkaar.app.data.Habit.Day.GRACED
        val days = listOf(K, M, K, M, M, K, M, K, K, M, K, K, G, K, K, K, M, K, K, K, K, K, K, K, K, K, K, K, K, K)
        val weeks = days.chunked(7).mapIndexed { i, w ->
            org.adhkaar.app.data.Bucket(i + 1, w.count { it == K }, w.size, 0)
        }
        return sampleRecap().copy(
            kind = org.adhkaar.app.data.RecapKind.MONTH, start = LocalDate.of(2027, 2, 8), days = days,
            kept = days.count { it == K }, lastKept = 14, lastLength = 29, hijriMonth = 9, hijriYear = 1448,
            adhkaar = 812, minutes = 410, morning = 27, evening = 22, pages = 96, lastPages = 31,
            pagesByDay = List(30) { (it * 7 % 5) + if (it > 14) 3 else 1 }, longest = 13, streak = 13,
            goal = org.adhkaar.app.data.GoalWeek(daily = 4, metDays = 18), buckets = weeks,
            fullDays = 19, collections = 64, extras = 120, kahf = listOf(true, false, true, true),
        )
    }

    /** A Hijri year: twelve months, rising, Ramadan its own colour. */
    private fun sampleYear(): org.adhkaar.app.data.PeriodRecap {
        val rates = listOf(0.3f, 0.35f, 0.4f, 0.38f, 0.5f, 0.55f, 0.6f, 0.62f, 0.93f, 0.7f, 0.74f, 0.8f)
        val buckets = rates.mapIndexed { i, r ->
            val len = if (i % 2 == 0) 30 else 29
            org.adhkaar.app.data.Bucket(i + 1, (r * len).toInt(), len, (r * 60).toInt(), ramadan = i == 8)
        }
        val days = buckets.flatMap { b -> List(b.length) { d -> if (d < b.kept) org.adhkaar.app.data.Habit.Day.KEPT else org.adhkaar.app.data.Habit.Day.MISSED } }
        return sampleRecap().copy(
            kind = org.adhkaar.app.data.RecapKind.YEAR, start = LocalDate.of(2026, 6, 16), days = days,
            kept = buckets.sumOf { it.kept }, lastKept = null, lastLength = null, hijriMonth = 1, hijriYear = 1447,
            adhkaar = 7480, minutes = 3900, morning = 210, evening = 180, pages = buckets.sumOf { it.pages }, lastPages = 0,
            pagesByDay = List(days.size) { 0 }, longest = 41, streak = 23, buckets = buckets,
            goal = org.adhkaar.app.data.GoalWeek(daily = null, fromPercent = 0, toPercent = 64),
            fullDays = 150, collections = 600, extras = 900, kahf = List(50) { it % 4 != 1 },
        )
    }

    private fun recapPage(
        page: org.adhkaar.app.ui.recap.RecapPage,
        recap: org.adhkaar.app.data.PeriodRecap = sampleRecap(),
        name: String = "recap-${page.name.lowercase()}",
    ) = shoot(name) {
        AdhkaarTheme(Auras.dawn) {
            val held = org.adhkaar.app.data.AdhkaarRepository.forSession(context, SessionType.MORNING)
                .first { it.arabic.length > 80 }
            val pages = org.adhkaar.app.ui.recap.pagesOf(recap, held)
            org.adhkaar.app.ui.recap.RecapStories(recap, held, onClose = {}, startAt = pages.indexOf(page), still = true)
        }
    }

    @Test fun recapCover() = recapPage(org.adhkaar.app.ui.recap.RecapPage.COVER)
    @Test fun recapDays() = recapPage(org.adhkaar.app.ui.recap.RecapPage.DAYS)
    @Test fun recapAdhkaar() = recapPage(org.adhkaar.app.ui.recap.RecapPage.ADHKAAR)
    @Test fun recapQuran() = recapPage(org.adhkaar.app.ui.recap.RecapPage.QURAN)
    @Test fun recapTime() = recapPage(org.adhkaar.app.ui.recap.RecapPage.TIME)
    @Test fun recapBeyond() = recapPage(org.adhkaar.app.ui.recap.RecapPage.BEYOND)
    @Test fun recapHeld() = recapPage(org.adhkaar.app.ui.recap.RecapPage.HELD)
    @Test fun recapStreak() = recapPage(org.adhkaar.app.ui.recap.RecapPage.STREAK)
    @Test fun recapClose() = recapPage(org.adhkaar.app.ui.recap.RecapPage.CLOSE)

    @Test fun monthCover() = recapPage(org.adhkaar.app.ui.recap.RecapPage.COVER, sampleMonth(), "recap-month-cover")
    @Test fun monthDays() = recapPage(org.adhkaar.app.ui.recap.RecapPage.DAYS, sampleMonth(), "recap-month-days")
    @Test fun monthTrend() = recapPage(org.adhkaar.app.ui.recap.RecapPage.TREND, sampleMonth(), "recap-month-trend")
    @Test fun monthQuran() = recapPage(org.adhkaar.app.ui.recap.RecapPage.QURAN, sampleMonth(), "recap-month-quran")
    @Test fun monthStreak() = recapPage(org.adhkaar.app.ui.recap.RecapPage.STREAK, sampleMonth(), "recap-month-streak")
    @Test fun yearCover() = recapPage(org.adhkaar.app.ui.recap.RecapPage.COVER, sampleYear(), "recap-year-cover")
    @Test fun yearDays() = recapPage(org.adhkaar.app.ui.recap.RecapPage.DAYS, sampleYear(), "recap-year-days")
    @Test fun yearTrend() = recapPage(org.adhkaar.app.ui.recap.RecapPage.TREND, sampleYear(), "recap-year-trend")
    @Test fun yearQuran() = recapPage(org.adhkaar.app.ui.recap.RecapPage.QURAN, sampleYear(), "recap-year-quran")

    /** Ramadan mode's card through the day: fasting, iftar, an odd night of the last ten, the eve, before suhoor ends on the person's own times. */
    @Test fun ramadanCards() = ramadanCards("ramadan-cards", 0..1)
    @Test fun ramadanCardsNight() = ramadanCards("ramadan-cards-night", 2..2)
    @Test fun ramadanCardsMore() = ramadanCards("ramadan-cards-more", 3..4)

    private fun ramadanCards(name: String, which: IntRange) = shoot(name) {
        Screen {
            val f = java.time.LocalTime.of(5, 20)
            val m = java.time.LocalTime.of(18, 40)
            val day = java.time.LocalDate.of(2027, 2, 20)
            fun at(h: Int, min: Int) = java.time.ZonedDateTime.of(day, java.time.LocalTime.of(h, min), java.time.ZoneId.systemDefault())
            fun r(d: Int, ph: org.adhkaar.app.data.Ramadan.Phase, night: Int? = null, exact: Boolean = true) = org.adhkaar.app.data.Ramadan.Today(d, ph, f, m, exact, night)
            androidx.compose.foundation.layout.Column(
                Modifier.padding(16.dp),
                verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(16.dp),
            ) {
                if (0 in which) org.adhkaar.app.ui.home.RamadanTodayCard(r(12, org.adhkaar.app.data.Ramadan.Phase.FASTING), at(13, 5), onDua = {}, onMore = {})
                if (1 in which) org.adhkaar.app.ui.home.RamadanTodayCard(r(12, org.adhkaar.app.data.Ramadan.Phase.IFTAR), at(18, 31), onDua = {}, onMore = {})
                if (2 in which) org.adhkaar.app.ui.home.RamadanTodayCard(r(22, org.adhkaar.app.data.Ramadan.Phase.NIGHT, night = 23), at(22, 10), onDua = {}, onMore = {})
                if (3 in which) org.adhkaar.app.ui.home.RamadanTodayCard(r(0, org.adhkaar.app.data.Ramadan.Phase.EVE), at(20, 0), onDua = {}, onMore = {})
                if (4 in which) org.adhkaar.app.ui.home.RamadanTodayCard(r(5, org.adhkaar.app.data.Ramadan.Phase.SUHOOR, exact = false), at(4, 12), onDua = {}, onMore = {})
            }
        }
    }

    /** Home in Ramadan: the card leads the day. */
    @Test
    fun todayRamadan() {
        org.adhkaar.app.data.Ramadan.preview = org.adhkaar.app.data.Ramadan.Today(12, org.adhkaar.app.data.Ramadan.Phase.FASTING, java.time.LocalTime.of(5, 20), java.time.LocalTime.of(18, 40), true, null)
        try { shoot("today-ramadan") { AppRoot() } } finally { org.adhkaar.app.data.Ramadan.preview = null }
    }

    /** The dua for breaking the fast, opened from the card. */
    @Test
    fun ramadanDua() = shoot("ramadan-dua") {
        val c = androidx.compose.ui.platform.LocalContext.current
        val dua = org.adhkaar.app.data.CollectionsRepository.get(c, "ramadan")!!.items.first { it.id == "ramadan_iftar" }
        Screen { org.adhkaar.app.ui.home.RamadanDuaDialog(dua) {} }
    }

    /** A milestone reached: forty days, and the whole Qur'an. */
    @Test fun milestoneStreak() = shoot("milestone-streak") {
        Screen { org.adhkaar.app.ui.home.MilestoneMoment(org.adhkaar.app.data.Milestones.Moment(org.adhkaar.app.data.Milestones.Kind.STREAK, 40)) {} }
    }
    @Test fun milestoneKhatm() = shoot("milestone-khatm") {
        Screen { org.adhkaar.app.ui.home.MilestoneMoment(org.adhkaar.app.data.Milestones.Moment(org.adhkaar.app.data.Milestones.Kind.PAGES, 604)) {} }
    }

    /** Your essentials: the recommended seven, and a choice of your own. */
    @Test fun essentials() = shoot("essentials") { Screen { org.adhkaar.app.ui.settings.EssentialsScreen {} } }
    @Test fun essentialsChosen() {
        val pace = org.adhkaar.app.data.PaceStore.get(androidx.test.core.app.ApplicationProvider.getApplicationContext())
        pace.essentials = setOf("ayat_al_kursi", "al_ikhlas", "al_falaq", "an_nas", "sayyid_al_istighfar", "subhanallahi_wa_bihamdihi")
        try { shoot("essentials-chosen") { Screen { org.adhkaar.app.ui.settings.EssentialsScreen {} } } } finally { pace.resetEssentials() }
    }

    /** Home the first time it opens after a recap arrives: it says so, once. */
    @Test
    fun todayRecap() {
        org.adhkaar.app.data.Recap.preview = listOf(sampleMonth(), sampleRecap())
        try {
            shoot("today-recap") { AppRoot() }
        } finally {
            org.adhkaar.app.data.Recap.preview = null
        }
    }

    /** The pill beside the streak (new, seen), the bubble after "Later", and the choice of recaps. */
    @Test
    fun recapEntry() = shoot("recap-entry") {
        Screen {
            androidx.compose.foundation.layout.Column(Modifier.padding(16.dp), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(16.dp)) {
                androidx.compose.foundation.layout.Row(
                    Modifier.fillMaxWidth(), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.End,
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                ) {
                    org.adhkaar.app.ui.recap.RecapPill(new = true) {}
                    androidx.compose.foundation.layout.Spacer(Modifier.padding(4.dp))
                    org.adhkaar.app.ui.components.GlassPill("17", color = org.adhkaar.app.ui.theme.Nur.gold, icon = androidx.compose.material.icons.Icons.Rounded.LocalFireDepartment)
                }
                androidx.compose.foundation.layout.Box(Modifier.fillMaxWidth(), contentAlignment = androidx.compose.ui.Alignment.TopEnd) {
                    org.adhkaar.app.ui.recap.RecapTip(visible = true) {}
                }
                androidx.compose.foundation.layout.Row(
                    Modifier.fillMaxWidth(), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.End,
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                ) {
                    org.adhkaar.app.ui.recap.RecapPill(new = false) {}
                    androidx.compose.foundation.layout.Spacer(Modifier.padding(4.dp))
                    org.adhkaar.app.ui.components.GlassPill("17", color = org.adhkaar.app.ui.theme.Nur.gold, icon = androidx.compose.material.icons.Icons.Rounded.LocalFireDepartment)
                }
            }
        }
    }

    @Test
    fun recapChooser() = shoot("recap-chooser") {
        Screen {
            org.adhkaar.app.ui.recap.RecapChooser(listOf(sampleYear(), sampleMonth(), sampleRecap()), isNew = { it.kind != org.adhkaar.app.data.RecapKind.YEAR }, onPick = {}, onDismiss = {})
        }
    }

    @Test
    fun recapArrivalMonth() = shoot("recap-arrival-month") {
        Screen { org.adhkaar.app.ui.recap.RecapArrival(sampleMonth(), onWatch = {}, onLater = {}) }
    }

    @Test
    fun recapArrivalWeek() = shoot("recap-arrival-week") {
        Screen { org.adhkaar.app.ui.recap.RecapArrival(sampleRecap(), onWatch = {}, onLater = {}) }
    }

    /** The pictures alone, as they are sent: a week, a month, a year. */
    @Test fun recapShareCard() = shareCardOf(sampleRecap(), "recap-share-card")
    @Test fun recapShareMonth() = shareCardOf(sampleMonth(), "recap-share-month")
    @Test fun recapShareYear() = shareCardOf(sampleYear(), "recap-share-year")

    private fun shareCardOf(recap: org.adhkaar.app.data.PeriodRecap, name: String) {
        compose.setContent {
            AdhkaarTheme(Auras.evening) {
                org.adhkaar.app.ui.recap.RecapShareCard(recap, Modifier.fillMaxWidth().testTag("recapShare"))
            }
        }
        compose.mainClock.advanceTimeBy(3_000)
        compose.waitForIdle()
        compose.onNodeWithTag("recapShare").captureRoboImage("../docs/screenshots/$name.png")
    }

    /** Suggestions from behaviour: move the reminder, or lighter for a while. */
    @Test
    fun suggestions() = shoot("suggestions") {
        Screen {
            androidx.compose.foundation.layout.Column(Modifier.padding(16.dp), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)) {
                org.adhkaar.app.ui.home.SuggestionCard(
                    org.adhkaar.app.ui.home.Suggestion.MoveReminder(SessionType.MORNING, 40, java.time.ZonedDateTime.now().withHour(6).withMinute(40)),
                ) {}
                org.adhkaar.app.ui.home.SuggestionCard(org.adhkaar.app.ui.home.Suggestion.Lighter(SessionType.EVENING, 22, 17)) {}
            }
        }
    }

    /** A broken streak open to mending, half done. */
    @Test
    fun mendCard() = shoot("mend-card") {
        Screen {
            androidx.compose.foundation.layout.Column(Modifier.padding(16.dp)) {
                org.adhkaar.app.ui.home.MendCard(org.adhkaar.app.data.Habit.Mend(19, listOf(LocalDate.now().minusDays(2)), 1, todayFull = true), Modifier) {}
            }
        }
    }

    /** The way back: a day slipped, a few days, and a longer gap (a welcome, the set lighter). */
    @Test
    fun comebackCards() = shoot("comeback-cards") {
        Screen {
            androidx.compose.foundation.layout.Column(Modifier.padding(16.dp), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)) {
                org.adhkaar.app.ui.home.ComebackCard(1, Modifier) {}
                org.adhkaar.app.ui.home.ComebackCard(2, Modifier) {}
                org.adhkaar.app.ui.home.ComebackCard(9, Modifier, lighter = true) {}
            }
        }
    }

    /** The new screens in each language: essentials, the way back, and a month's Qur'an page. */
    private fun inLanguage(code: String, what: String) {
        org.robolectric.RuntimeEnvironment.setQualifiers("+$code")
        org.adhkaar.app.data.Languages.set(context, code)
        when (what) {
            "essentials" -> shoot("lang-$code-essentials") { Screen { org.adhkaar.app.ui.settings.EssentialsScreen {} } }
            "comeback" -> shoot("lang-$code-comeback") {
                Screen {
                    androidx.compose.foundation.layout.Column(Modifier.padding(16.dp), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)) {
                        org.adhkaar.app.ui.home.ComebackCard(2, Modifier) {}
                        org.adhkaar.app.ui.home.ComebackCard(9, Modifier, lighter = true) {}
                    }
                }
            }
            "session" -> shoot("lang-$code-session") { AdhkaarTheme(Auras.dawn) { SessionScreen(SessionType.MORNING, onFinish = {}) } }
            else -> recapPage(org.adhkaar.app.ui.recap.RecapPage.QURAN, sampleMonth(), "lang-$code-recap-quran")
        }
    }
    @Test fun langArComeback() = inLanguage("ar", "comeback")
    @Test fun langArRecap() = inLanguage("ar", "recap")
    @Test fun langUrComeback() = inLanguage("ur", "comeback")
    @Test fun langUrRecap() = inLanguage("ur", "recap")
    @Test fun langHaComeback() = inLanguage("ha", "comeback")
    @Test fun langHaRecap() = inLanguage("ha", "recap")
    @Test fun langYoComeback() = inLanguage("yo", "comeback")
    @Test fun langYoRecap() = inLanguage("yo", "recap")
    @Test fun langIgComeback() = inLanguage("ig", "comeback")
    @Test fun langIgRecap() = inLanguage("ig", "recap")
    @Test fun langArSession() = inLanguage("ar", "session")
    @Test fun langUrSession() = inLanguage("ur", "session")
    @Test fun langHaSession() = inLanguage("ha", "session")
    @Test fun langYoSession() = inLanguage("yo", "session")
    @Test fun langIgSession() = inLanguage("ig", "session")
    @Test fun langArEssentials() = inLanguage("ar", "essentials")
    @Test fun langUrEssentials() = inLanguage("ur", "essentials")
    @Test fun langHaEssentials() = inLanguage("ha", "essentials")
    @Test fun langYoEssentials() = inLanguage("yo", "essentials")
    @Test fun langIgEssentials() = inLanguage("ig", "essentials")

    @Test
    fun onboardingWelcome() {
        SettingsStore.get(context).update { it.copy(onboarded = false) }
        shoot("onboarding-welcome") { AppRoot() }
    }

    /** The welcome scene's day (played once on opening), held at three moments. */
    @Test
    fun onboardingWelcomeDay() {
        SettingsStore.get(context).update { it.copy(onboarded = false) }
        // Held before the first frame, so the opening animation never runs.
        org.adhkaar.app.ui.setup.welcomeScenePhase = 0.06f
        var phase by mutableStateOf(0.06f)
        compose.setContent { androidx.compose.runtime.key(phase) { AppRoot() } }
        listOf("dawn" to 0.06f, "noon" to 0.25f, "night" to 0.6f).forEach { (name, p) ->
            org.adhkaar.app.ui.setup.welcomeScenePhase = p
            phase = p
            compose.mainClock.advanceTimeBy(3_000)
            compose.waitForIdle()
            compose.onRoot().captureRoboImage("../docs/screenshots/new-welcome-$name.png")
        }
        org.adhkaar.app.ui.setup.welcomeScenePhase = null
    }

    @Test
    fun onboardingMode() {
        SettingsStore.get(context).update { it.copy(onboarded = false) }
        compose.setContent { AppRoot() }
        compose.onNodeWithText("Get started").performClick()
        compose.mainClock.advanceTimeBy(3_000)
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("../docs/screenshots/onboarding-mode.png")
    }

    @Test
    @Config(qualifiers = "w200dp-h200dp-xhdpi")
    fun appIcon() = shoot("icon") {
        Box(Modifier.fillMaxSize().background(Color(0xFF202020)), contentAlignment = Alignment.Center) {
            Box(Modifier.size(144.dp).clip(RoundedCornerShape(36.dp))) {
                Box(
                    Modifier.fillMaxSize().background(
                        androidx.compose.ui.graphics.Brush.radialGradient(
                            0f to Color(0xFF2B4FD8), 0.5f to Color(0xFF101A4A), 1f to Color(0xFF05070F),
                            center = androidx.compose.ui.geometry.Offset(130f, 110f), radius = 560f,
                        ),
                    ),
                )
                Image(painterResource(R.drawable.ic_launcher_foreground), null, Modifier.fillMaxSize())
            }
        }
    }
}
