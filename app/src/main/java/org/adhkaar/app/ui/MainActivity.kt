package org.adhkaar.app.ui

import android.graphics.Color as AndroidColor
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import org.adhkaar.app.R
import org.adhkaar.app.ui.quran.QuranScreen
import org.adhkaar.app.data.CollectionMode
import org.adhkaar.app.data.CollectionsRepository
import org.adhkaar.app.ui.settings.ContactScreen
import org.adhkaar.app.ui.settings.GuideScreen
import org.adhkaar.app.ui.settings.PrayerTimesScreen
import org.adhkaar.app.ui.components.LocalEntrances
import org.adhkaar.app.ui.components.Entrances
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.animation.core.tween
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import org.adhkaar.app.data.ResumeState
import org.adhkaar.app.data.SessionState
import org.adhkaar.app.data.SessionType
import org.adhkaar.app.data.SettingsStore
import org.adhkaar.app.ui.components.AuraBackground
import org.adhkaar.app.ui.components.GlassTabBar
import org.adhkaar.app.ui.components.Tab
import org.adhkaar.app.ui.home.TodayScreen
import org.adhkaar.app.ui.insights.InsightsScreen
import org.adhkaar.app.ui.home.heroSession
import org.adhkaar.app.session.Notifications
import org.adhkaar.app.session.SessionLauncher
import org.adhkaar.app.ui.library.LibraryScreen
import org.adhkaar.app.ui.session.CollectionSessionScreen
import org.adhkaar.app.ui.settings.SettingsScreen
import org.adhkaar.app.ui.settings.TestKitScreen
import org.adhkaar.app.ui.setup.OnboardingScreen
import org.adhkaar.app.ui.setup.SetupScreen
import org.adhkaar.app.ui.theme.AdhkaarTheme
import org.adhkaar.app.ui.theme.Auras
import org.adhkaar.app.ui.theme.Motion
import org.adhkaar.app.ui.theme.Space
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import java.time.ZonedDateTime

/**
 * The app. Everything on screen is saved with the activity, so it reopens where the user left
 * it after Android kills the process in the background; see [ResumeState] for how to test that.
 */
class MainActivity : ComponentActivity() {
    /** A collection a reminder notification asked us to open. */
    private val openRequest = mutableStateOf<String?>(null)

    /** A page of the mushaf a Qur'an reminder asked us to open, and whether its pages count by themselves. */
    private val quranRequest = mutableStateOf<Pair<Int, Boolean>?>(null)

    private fun quranRequestOf(intent: Intent): Pair<Int, Boolean>? =
        intent.getIntExtra(Notifications.EXTRA_QURAN_PAGE, 0).takeIf { it in 1..604 }
            ?.let { it to intent.getBooleanExtra(Notifications.EXTRA_QURAN_COUNTING, true) }

    override fun attachBaseContext(base: android.content.Context) {
        super.attachBaseContext(org.adhkaar.app.data.Languages.wrap(base))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (ResumeState.actsOnLaunchIntent(intent.flags, restored = savedInstanceState != null)) {
            openRequest.value = intent.getStringExtra(Notifications.EXTRA_OPEN_COLLECTION)
            quranRequest.value = quranRequestOf(intent)
        }
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
        )
        setContent {
            AppRoot(
                openRequest.value, onRequestHandled = { openRequest.value = null },
                quranRequest = quranRequest.value, onQuranHandled = { quranRequest.value = null },
            )
        }
        // The moon-sighting list, at most twice a day; a plain download of a public file.
        Thread { org.adhkaar.app.data.MoonSighting.refreshIfDue(applicationContext) }.start()
        // Whether a newer testing build is out, at most twice a day (see AppUpdate).
        Thread { org.adhkaar.app.data.AppUpdate.refreshIfDue(applicationContext) }.start()
    }

    // A notification tapped while the app is alive, or while it's being restored after the process
    // was killed, arrives here and wins over whatever was restored.
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.getStringExtra(Notifications.EXTRA_OPEN_COLLECTION)?.let { openRequest.value = it }
        quranRequestOf(intent)?.let { quranRequest.value = it }
    }

    // The process can outlive a service the phone stopped (Full screen has no watchdog), so
    // coming back to the app also restores a pending session's alarms and enforcement.
    override fun onResume() {
        super.onResume()
        SessionLauncher.resumePending(this)
    }
}

@Composable
fun AppRoot(
    openCollectionRequest: String? = null,
    onRequestHandled: () -> Unit = {},
    quranRequest: Pair<Int, Boolean>? = null,
    onQuranHandled: () -> Unit = {},
) {
    val context = LocalContext.current
    val tabs = listOf(
        Tab(stringResource(R.string.tab_today), Icons.Rounded.WbTwilight),
        Tab(stringResource(R.string.tab_adhkaar), Icons.AutoMirrored.Rounded.MenuBook),
        Tab(stringResource(R.string.tab_quran), Icons.Rounded.AutoStories),
        Tab(stringResource(R.string.tab_insights), Icons.Rounded.Insights),
        Tab(stringResource(R.string.tab_settings), Icons.Rounded.Settings),
    )
    val settings by SettingsStore.get(context).flow.collectAsState()
    val pending by SessionState.get(context).pendingFlow.collectAsState()
    // The whole app takes the colours of the session it is currently about.
    val aura = Auras.of(remember(pending, settings) { heroSession(context, pending, ZonedDateTime.now()) })

    AdhkaarTheme(aura) {
        if (!settings.onboarded) {
            AuraBackground(Modifier.fillMaxSize(), aura = Auras.evening) {
                AdhkaarTheme(Auras.evening) { OnboardingScreen(onFinished = {}) }
            }
            return@AdhkaarTheme
        }

        var tab by rememberSaveable { mutableIntStateOf(0) }
        var showSetup by rememberSaveable { mutableStateOf(false) }
        var showPrayerTimes by rememberSaveable { mutableStateOf(false) }
        var showGuide by rememberSaveable { mutableStateOf(false) }
        var showTestKit by rememberSaveable { mutableStateOf(false) }
        var showContact by rememberSaveable { mutableStateOf(false) }
        var openCollection by rememberSaveable { mutableStateOf<String?>(null) }
        // The mushaf open on a page, and the reading settings.
        var quranPage by rememberSaveable { mutableStateOf<Int?>(null) }
        // Whether the pages count by themselves (the day's reading) or wait to be asked (browsing).
        var quranCounting by rememberSaveable { mutableStateOf(true) }
        // An ayah to light up as the mushaf opens (found by a search, or saved).
        var quranAyah by rememberSaveable { mutableStateOf<Int?>(null) }
        // Your reading: the goal, the pass, the reminders.
        var showQuranGoal by rememberSaveable { mutableStateOf(false) }
        // Memorisation: reviews due, what's being learned, the archive.
        var showHifz by rememberSaveable { mutableStateOf(false) }
        // A Qur'an reminder (the day's reading, al-Mulk) opens the mushaf on its page.
        LaunchedEffect(quranRequest) {
            quranRequest?.let { (page, counting) ->
                quranCounting = counting
                quranAyah = null
                quranPage = page
                onQuranHandled()
            }
        }
        var showQuranSettings by rememberSaveable { mutableStateOf(false) }
        // A shelf Today asked the Adhkaar tab to open (Everyday duas is a list, not a session).
        var shelfRequest by rememberSaveable { mutableStateOf<String?>(null) }
        LaunchedEffect(openCollectionRequest) {
            if (openCollectionRequest == org.adhkaar.app.session.HifzNotes.OPEN) {
                tab = 2
                showHifz = true
                onRequestHandled()
            } else if (openCollectionRequest != null) {
                // A reference list (Everyday duas) opens in the Adhkaar tab; the rest are sessions.
                val list = CollectionsRepository.all(context).firstOrNull { it.id == openCollectionRequest }?.mode == CollectionMode.REFERENCE ||
                    SessionType.fromKey(openCollectionRequest) != null
                if (list) {
                    shelfRequest = openCollectionRequest
                    tab = 1
                } else {
                    openCollection = openCollectionRequest
                }
                onRequestHandled()
            }
        }
        val haze = remember { HazeState() }
        BackHandler(enabled = showSetup || showPrayerTimes || showGuide || showTestKit || showContact || tab != 0 || openCollection != null || quranPage != null || showQuranGoal || showHifz) {
            when {
                quranPage != null -> quranPage = null
                showQuranGoal -> showQuranGoal = false
                showHifz -> showHifz = false
                openCollection != null -> openCollection = null
                showPrayerTimes -> showPrayerTimes = false
                showGuide -> showGuide = false
                showTestKit -> showTestKit = false
                showContact -> showContact = false
                showSetup -> showSetup = false
                else -> tab = 0
            }
        }

        // The tabs are pages side by side: a swipe moves to the next one, and a tap on the bar
        // slides there. The bar's drop follows the pages exactly, finger and all.
        val pager = androidx.compose.foundation.pager.rememberPagerState(initialPage = tab) { tabs.size }
        // A tab chosen in code (the bar, Back, a shelf to open) slides the pages there...
        LaunchedEffect(tab) { if (pager.targetPage != tab) pager.animateScrollToPage(tab, animationSpec = tween(520, easing = Motion.emphasized)) }
        // ...and a swipe that comes to rest makes its page the tab, felt once as it lands (a tap on
        // the bar has already ticked, so a tap's slide lands quietly).
        val view = androidx.compose.ui.platform.LocalView.current
        LaunchedEffect(pager) {
            snapshotFlow { pager.settledPage }.collect { page ->
                if (page != tab) org.adhkaar.app.ui.components.Haptics.tick(view)
                tab = page
            }
        }
        val dragged by pager.interactionSource.collectIsDraggedAsState()
        val shown = if (dragged || pager.isScrollInProgress) pager.targetPage else tab

        // The Qur'an has its own light, so reading it never looks like the adhkaar.
        AdhkaarTheme(if (shown == 2 || quranPage != null) Auras.mushaf else aura) {
        Box(Modifier.fillMaxSize()) {
            // Everything under the tab bar is a haze source, so the bar blurs the aura and the content.
            AuraBackground(Modifier.fillMaxSize().hazeSource(haze)) {
                androidx.compose.foundation.pager.HorizontalPager(
                    pager,
                    // Only the page in view (and, while swiping, the one coming in) is composed.
                    beyondViewportPageCount = 0,
                    key = { it },
                ) { current ->
                    // A fresh line for the cards each time a page opens.
                    CompositionLocalProvider(LocalEntrances provides remember { Entrances() }) {
                        when (current) {
                            0 -> TodayScreen(
                                onOpenSetup = { showSetup = true },
                                onOpenCollection = { openCollection = it },
                                onOpenShelf = { shelfRequest = it; tab = 1 },
                                onOpenPrayerTimes = { showPrayerTimes = true },
                                onReadPage = { page -> quranCounting = true; quranAyah = null; quranPage = page },
                                onOpenQuranGoal = { showQuranGoal = true },
                            )
                            1 -> LibraryScreen(
                                onOpenCollection = { openCollection = it },
                                openShelf = shelfRequest,
                                onShelfOpened = { shelfRequest = null },
                            )
                            2 -> QuranScreen(
                                onRead = { page, counting, ayah -> quranCounting = counting; quranAyah = ayah; quranPage = page },
                                onOpenSettings = { showQuranSettings = true },
                                onOpenGoal = { showQuranGoal = true },
                                onOpenHifz = { showHifz = true },
                            )
                            3 -> InsightsScreen()
                            else -> SettingsScreen(onOpenSetup = { showSetup = true }, onOpenPrayerTimes = { showPrayerTimes = true }, onOpenGuide = { showGuide = true }, onOpenContact = { showContact = true }, onOpenTestKit = { showTestKit = true })
                        }
                    }
                }
            }
            GlassTabBar(
                tabs, shown, haze,
                Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    // Same side margins as the page content, so the bar lines up with the cards.
                    .padding(start = Space.gutter, end = Space.gutter, bottom = Space.gutter),
                position = { pager.currentPage + pager.currentPageOffsetFraction },
            ) { tab = it }

            // Pushed screen: slides over everything, including the tab bar.
            AnimatedVisibility(
                visible = showSetup,
                enter = slideInHorizontally(Motion.enter()) { it } + fadeIn(Motion.enter()),
                exit = slideOutHorizontally(Motion.enter()) { it } + fadeOut(Motion.exit()),
            ) {
                AuraBackground(Modifier.fillMaxSize()) { SetupScreen(onBack = { showSetup = false }) }
            }

            // The prayer times editor, pushed like Setup.
            AnimatedVisibility(
                visible = showPrayerTimes,
                enter = slideInHorizontally(Motion.enter()) { it } + fadeIn(Motion.enter()),
                exit = slideOutHorizontally(Motion.enter()) { it } + fadeOut(Motion.exit()),
            ) {
                AuraBackground(Modifier.fillMaxSize()) { PrayerTimesScreen(onBack = { showPrayerTimes = false }) }
            }

            AnimatedVisibility(
                visible = showGuide,
                enter = slideInHorizontally(Motion.enter()) { it } + fadeIn(Motion.enter()),
                exit = slideOutHorizontally(Motion.enter()) { it } + fadeOut(Motion.exit()),
            ) {
                AuraBackground(Modifier.fillMaxSize()) { GuideScreen(onBack = { showGuide = false }) }
            }

            AnimatedVisibility(
                visible = showContact,
                enter = slideInHorizontally(Motion.enter()) { it } + fadeIn(Motion.enter()),
                exit = slideOutHorizontally(Motion.enter()) { it } + fadeOut(Motion.exit()),
            ) {
                AuraBackground(Modifier.fillMaxSize()) { ContactScreen(onBack = { showContact = false }) }
            }

            AnimatedVisibility(
                visible = showTestKit,
                enter = slideInHorizontally(Motion.enter()) { it } + fadeIn(Motion.enter()),
                exit = slideOutHorizontally(Motion.enter()) { it } + fadeOut(Motion.exit()),
            ) {
                AuraBackground(Modifier.fillMaxSize()) {
                    TestKitScreen(onBack = { showTestKit = false }, onOpenSetup = { showSetup = true })
                }
            }

            // A collection session rises over everything, like a sheet.
            var lastCollection by remember { mutableStateOf<String?>(null) }
            if (openCollection != null) lastCollection = openCollection
            AnimatedVisibility(
                visible = openCollection != null,
                enter = slideInVertically(Motion.enter()) { it / 3 } + fadeIn(Motion.enter()),
                exit = slideOutVertically(Motion.enter()) { it / 3 } + fadeOut(Motion.exit()),
            ) {
                // Keep showing the last collection while the exit animation runs. Keyed, so another
                // collection starts with its own saved state (its page) rather than this one's.
                lastCollection?.let { key(it) { CollectionSessionScreen(it, onFinish = { openCollection = null }) } }
            }

            // Your reading, pushed like Setup.
            AnimatedVisibility(
                visible = showQuranGoal,
                enter = slideInHorizontally(Motion.enter()) { it } + fadeIn(Motion.enter()),
                exit = slideOutHorizontally(Motion.enter()) { it } + fadeOut(Motion.exit()),
            ) {
                AuraBackground(Modifier.fillMaxSize()) { org.adhkaar.app.ui.quran.GoalPage(onBack = { showQuranGoal = false }) }
            }

            // Memorisation, pushed like Your reading.
            AnimatedVisibility(
                visible = showHifz,
                enter = slideInHorizontally(Motion.enter()) { it } + fadeIn(Motion.enter()),
                exit = slideOutHorizontally(Motion.enter()) { it } + fadeOut(Motion.exit()),
            ) {
                AuraBackground(Modifier.fillMaxSize()) {
                    org.adhkaar.app.ui.quran.HifzPage(onBack = { showHifz = false }, onRead = { page -> quranCounting = false; quranAyah = null; quranPage = page })
                }
            }

            // The mushaf rises over everything, like a collection.
            var lastQuranPage by remember { mutableStateOf(1) }
            if (quranPage != null) lastQuranPage = quranPage!!
            AnimatedVisibility(
                visible = quranPage != null,
                enter = slideInVertically(Motion.enter()) { it / 3 } + fadeIn(Motion.enter()),
                exit = slideOutVertically(Motion.enter()) { it / 3 } + fadeOut(Motion.exit()),
            ) {
                key(lastQuranPage) { org.adhkaar.app.ui.quran.QuranReader(lastQuranPage, onClose = { quranPage = null }, counting = quranCounting, focusAyah = quranAyah) }
            }
            if (showQuranSettings) org.adhkaar.app.ui.quran.QuranSettingsSheet { showQuranSettings = false }
        }
        }
    }
}

