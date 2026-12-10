package org.adhkaar.app.ui

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.adhkaar.app.data.SessionType
import org.adhkaar.app.data.SettingsStore
import org.adhkaar.app.data.quran.Hifz
import org.adhkaar.app.data.quran.HifzStore
import org.adhkaar.app.ui.components.AuraBackground
import org.adhkaar.app.ui.quran.HifzPreview
import org.adhkaar.app.ui.theme.AdhkaarTheme
import org.adhkaar.app.ui.theme.Auras
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/**
 * Memorisation, for review without a phone. Output: docs/screenshots/hifz-*.png, shown in docs/screens.html.
 * Run: ./gradlew :app:testDebugUnitTest --tests "org.adhkaar.app.ui.HifzScreenshotTest"
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w393dp-h852dp-xhdpi")
class HifzScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private val today = LocalDate.now()
    private lateinit var store: HifzStore

    @Before
    fun setUp() {
        SettingsStore.get(context).update { it.copy(onboarded = true) }
        context.getSharedPreferences("hifz", Context.MODE_PRIVATE).edit().clear().commit()
        HifzStore::class.java.getDeclaredField("instance").apply { isAccessible = true }.set(null, null)
        store = HifzStore.get(context)
    }

    @After
    fun tearDown() {
        HifzPreview.step = null
        HifzPreview.heard = null
        HifzPreview.lit = null
        HifzPreview.at = null
        HifzPreview.lengths = null
        HifzPreview.surahLengths = null
    }

    private fun shoot(name: String, content: @Composable () -> Unit) {
        compose.setContent { AdhkaarTheme(Auras.of(SessionType.EVENING)) { AuraBackground(Modifier.fillMaxSize()) { content() } } }
        compose.mainClock.advanceTimeBy(3_000)
        compose.waitForIdle()
        captureScreenRoboImage("../docs/screenshots/hifz-$name.png")
    }

    /** A person some weeks in: the last surahs held at different strengths, two due, al-Mulk half learned. */
    private fun someMemorised() {
        listOf(114 to 4, 113 to 2, 112 to 5, 111 to 1, 110 to 3, 1 to 6).forEach { (s, stage) ->
            store.put(Hifz.start(s, true, today.minusDays(40)).copy(stage = stage, due = today.plusDays((stage * 4 - 3).toLong()), reviews = stage + 1))
        }
        store.put(Hifz.start(108, true, today.minusDays(10)).copy(stage = 2, due = today))
        store.put(Hifz.start(103, true, today.minusDays(10)).copy(stage = 1, due = today.minusDays(2)))
        store.put(Hifz.start(67, false, today.minusDays(5)).copy(learned = 12))
    }

    @Test
    fun empty() = shoot("01-empty") { org.adhkaar.app.ui.quran.HifzPage(onBack = {}, onRead = {}) }

    @Test
    fun page() {
        someMemorised()
        shoot("02-page") { org.adhkaar.app.ui.quran.HifzPage(onBack = {}, onRead = {}) }
    }

    @Test
    fun learnRead() {
        store.put(Hifz.start(67, false, today).copy(learned = 1))
        shoot("03-learn-read") { org.adhkaar.app.ui.quran.HifzLearn(67) {} }
    }

    @Test
    fun learnHalf() {
        store.put(Hifz.start(67, false, today).copy(learned = 1))
        HifzPreview.step = Hifz.Step.HALF
        shoot("04-learn-half") { org.adhkaar.app.ui.quran.HifzLearn(67) {} }
    }

    @Test
    fun learnHints() {
        store.put(Hifz.start(67, false, today).copy(learned = 1))
        HifzPreview.step = Hifz.Step.HINTS
        shoot("05-learn-hints") { org.adhkaar.app.ui.quran.HifzLearn(67) {} }
    }

    @Test
    fun learnBlank() {
        store.put(Hifz.start(67, false, today).copy(learned = 1))
        HifzPreview.step = Hifz.Step.BLANK
        shoot("06-learn-blank") { org.adhkaar.app.ui.quran.HifzLearn(67) {} }
    }

    @Test
    fun learnHeard() {
        store.put(Hifz.start(67, false, today))
        HifzPreview.step = Hifz.Step.BLANK
        HifzPreview.heard = "تبارك الذي بيده الملك وهو"
        shoot("10-learn-heard") { org.adhkaar.app.ui.quran.HifzLearn(67) {} }
    }

    @Test
    fun reviewHeard() {
        someMemorised()
        HifzPreview.heard = "قل هو الله احد الله الصمد لم يلد"
        shoot("11-review-heard") { org.adhkaar.app.ui.quran.HifzReview(112) {} }
    }

    @Test
    fun review() {
        store.put(Hifz.start(112, true, today.minusDays(3)))
        shoot("07-review") { org.adhkaar.app.ui.quran.HifzReview(112) {} }
    }

    @Test
    fun memorised() {
        store.put(Hifz.start(112, false, today).copy(learned = 4, memorised = today, due = today.plusDays(1)))
        shoot("08-memorised") { org.adhkaar.app.ui.quran.HifzLearn(112) {} }
    }

    @Test
    fun entry() {
        someMemorised()
        shoot("09-entry") { Box(Modifier.padding(16.dp)) { org.adhkaar.app.ui.quran.HifzEntry {} } }
    }

    @Test
    fun goal() {
        someMemorised()
        store.setGoal(org.adhkaar.app.data.quran.HifzGoal(Hifz.Target.JUZ_AMMA, today.minusDays(40), today.plusMonths(5)))
        shoot("12-goal") { org.adhkaar.app.ui.quran.HifzPage(onBack = {}, onRead = {}) }
    }

    @Test
    fun prayers() {
        someMemorised()
        val picks = store.forPrayer(today)
        store.put(Hifz.prayed(store.of(picks.first())!!, today))
        shoot("13-prayers") {
            Box(Modifier.padding(16.dp)) { org.adhkaar.app.ui.quran.HifzPrayers(picks, store.surahs.value, today, Modifier) {} }
        }
    }

    @Test
    fun report() {
        val r = org.adhkaar.app.data.quran.HifzReport(Hifz.Target.JUZ_AMMA, LocalDate.of(2026, 3, 2), LocalDate.of(2026, 11, 28), 272, 37, Hifz.Target.JUZ_AMMA.ayahs, 214, 181, 96)
        shoot("14-report") { Box(Modifier.padding(16.dp)) { org.adhkaar.app.ui.quran.HifzReportCard(r, Modifier) {} } }
    }

    @Test
    fun goalDialog() = shoot("15-goal-dialog") { org.adhkaar.app.ui.quran.HifzGoalDialog(null, today, {}, {}, {}) }

    @Test
    fun listening() {
        store.put(Hifz.start(112, false, today).copy(learned = 2))
        HifzPreview.lit = 1
        HifzPreview.at = 1500
        shoot("16-listen") { org.adhkaar.app.ui.quran.HifzLearn(112) {} }
    }
}
