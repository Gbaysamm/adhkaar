@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package org.adhkaar.app.ui.quran

import org.adhkaar.app.ui.theme.Motion
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.animation.core.animateFloat
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.ui.unit.em
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Animatable
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import org.adhkaar.app.R
import org.adhkaar.app.data.quran.Meanings
import org.adhkaar.app.data.quran.Mushaf
import org.adhkaar.app.data.quran.Quran
import org.adhkaar.app.data.quran.QuranPlan
import org.adhkaar.app.data.quran.QuranStore
import org.adhkaar.app.ui.components.GlassIconButton
import org.adhkaar.app.ui.components.PrimaryButton
import org.adhkaar.app.ui.components.pressable
import org.adhkaar.app.ui.settings.GlassDialog
import org.adhkaar.app.ui.theme.LocalAura
import org.adhkaar.app.ui.theme.Nur
import org.adhkaar.app.ui.theme.Space
import org.adhkaar.app.ui.theme.Type
import org.adhkaar.app.ui.theme.UthmanicHafs
import java.time.LocalDate
import java.time.LocalTime

/**
 * The mushaf, page by page. Pages turn right to left, as in print. A page counts as read after
 * it has been open for the set time (the ring at the top fills, then shows a tick), and the
 * reading continues after the last page counted. Tap an ayah for its meaning.
 *
 * [counting]: the day's reading (from the page card or a reminder) counts from the first page.
 * Opened from a list or a search, the reader is only looking something up: the time on each page
 * is still kept, quietly, but nothing counts and where you stopped stays put, until two pages in
 * a row have been read through. That is reading, so both count and the rest follow, with an Undo.
 * Time with an ayah's sheet open never counts.
 */
@Composable
fun QuranReader(
    startPage: Int,
    onClose: () -> Unit,
    target: Int? = null,
    onTargetMet: (() -> Unit)? = null,
    counting: Boolean = true,
    /** Held by a Lockdown reminder: no way out but a pause. */
    locked: () -> Boolean = { false },
    breakOptions: () -> List<Int> = { emptyList() },
    onBreak: ((minutes: Int) -> Unit)? = null,
    /** An ayah to light up as the page opens (one found by a search, or saved), fading after a moment. */
    focusAyah: Int? = null,
) {
    val context = LocalContext.current
    val mushaf = remember { Mushaf.get(context) }
    val store = remember { QuranStore.get(context) }
    val density = androidx.compose.ui.platform.LocalDensity.current
    val layouts = remember(density) { PageLayouts(context.applicationContext, density) }
    val settings by store.settings.collectAsState()
    val readingGoal by store.goal.collectAsState()
    val log by store.log.collectAsState()
    val curl = rememberCurlState((startPage - 1).coerceIn(0, Quran.PAGES - 1))
    val page = curl.current + 1
    var chrome by rememberSaveable { mutableStateOf(true) }
    var selected by rememberSaveable { mutableStateOf<Int?>(null) }
    // After a screenshot's Share: the next ayah tapped opens straight to its card, since a page
    // holds many ayahs and only the reader knows which one they meant.
    var picking by remember { mutableStateOf(org.adhkaar.app.ui.share.ScreenshotPreview.picking) }
    var shareNow by remember { mutableStateOf(false) }
    val shots = org.adhkaar.app.ui.share.rememberScreenshots()
    var flash by remember { mutableStateOf(focusAyah) }
    LaunchedEffect(Unit) {
        if (flash != null) {
            delay(4000)
            flash = null
        }
    }
    val night = remember { LocalTime.now().let { it.hour >= 19 || it.hour < 6 } }
    val colors = PageColors.of(settings.theme, night)
    val today = LocalDate.now()
    val readToday = QuranPlan.pagesReadOn(log, today)
    val pageRead = "$today|$page" in log

    var pausing by rememberSaveable { mutableStateOf(false) }
    // Held by Lockdown, back asks how long to pause instead of leaving.
    val leave = { if (locked()) pausing = true else onClose() }
    BackHandler { if (selected != null) selected = null else if (picking) picking = false else leave() }
    KeepScreenOn()

    // Full-screen reading: the bars step aside a few seconds after they appear, and the phone's
    // own bars with them; taking a page to turn it puts them away at once, so every turn is the
    // same full page. A tap on the page brings everything back.
    LaunchedEffect(chrome, selected) {
        if (chrome && selected == null) {
            delay(3500)
            chrome = false
        }
    }
    ImmersiveBars(visible = chrome)

    // The page the reader is left on joins the recent pages, so a lookup or a half-read page is
    // one tap away on the tab, without moving where the reading stopped.
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val pageNow by androidx.compose.runtime.rememberUpdatedState(page)
    DisposableEffect(Unit) {
        Shown.readerOpen = true
        onDispose { Shown.readerOpen = false }
    }
    DisposableEffect(lifecycle) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_STOP) store.addRecent(pageNow) }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            store.addRecent(pageNow)
        }
    }

    // Reading, or only looking something up (see above).
    var reading by rememberSaveable { mutableStateOf(counting) }
    // A page read through while looking up, waiting to see whether the next one is read too.
    var held by rememberSaveable { mutableStateOf<Int?>(null) }
    // After an Undo, this visit stays a lookup.
    var stayLooking by rememberSaveable { mutableStateOf(false) }
    // Pages just counted by themselves, with where the reading stood before, for the Undo.
    var justCounted by remember { mutableStateOf<Pair<List<Int>, Int>?>(null) }
    var explaining by rememberSaveable { mutableStateOf(false) }
    // Said as the mushaf opens, under the ring, for a few seconds: whether this counts as
    // reading, with the other choice one tap away.
    var hinting by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(700)
        hinting = true
        delay(ReadingHintTime.shownMillis)
        hinting = false
    }
    val view = androidx.compose.ui.platform.LocalView.current

    // The page's time: kept only while the reader is in front and no ayah sheet is open, and only
    // once a day per page. Time already spent on it today is kept, so turning away and back (or
    // coming back later) carries on from there.
    var seconds by remember(page) { mutableIntStateOf(store.secondsOn(page, today)) }
    LaunchedEffect(page, pageRead, selected != null, reading) {
        if (selected != null) return@LaunchedEffect
        if (pageRead) {
            // Already read today: as good as read through, for telling reading from looking.
            if (!reading) held = page
            return@LaunchedEffect
        }
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (seconds < settings.secondsPerPage) {
                delay(1000)
                seconds++
                store.setSecondsOn(page, seconds, today)
            }
            if (reading) {
                store.markRead(page)
                store.setLastPage(page)
                org.adhkaar.app.ui.components.Haptics.tick(view)
            } else {
                val before = held
                if (!stayLooking && before != null && page == before + 1) {
                    // Two pages in a row, each read through: this is reading.
                    justCounted = listOf(before, page) to store.lastPage.value
                    store.markRead(before)
                    store.markRead(page)
                    store.setLastPage(page)
                    reading = true
                    held = null
                    org.adhkaar.app.ui.components.Haptics.confirm(view)
                } else {
                    held = page
                }
            }
        }
    }
    // The note that pages were counted stays a few seconds, then goes.
    LaunchedEffect(justCounted) {
        if (justCounted != null) {
            delay(6000)
            justCounted = null
        }
    }
    LaunchedEffect(readToday) {
        if (target != null && readToday >= target) onTargetMet?.invoke()
    }
    // Today's share read, here or anywhere: a reminder holding the day's Qur'an lets go.
    LaunchedEffect(log, readingGoal) {
        val status = org.adhkaar.app.data.quran.GoalMath.status(readingGoal, log, today)
        if (status.share > 0 && status.todayLeft == 0) {
            org.adhkaar.app.session.QuranReminders.releaseIfDone(context, today)
            if (target == null) onTargetMet?.invoke()
        }
    }

    // Opening: the mushaf opens like a cover, turning out from its spine on the right as it comes up.
    val open = remember { Animatable(0f) }
    LaunchedEffect(Unit) { open.animateTo(1f, tween(620, easing = CubicBezierEasing(0.2f, 0.9f, 0.25f, 1f))) }

    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                val t = open.value
                transformOrigin = TransformOrigin(1f, 0.5f)
                cameraDistance = 40f * this.density
                rotationY = -24f * (1f - t)
                scaleX = 0.94f + 0.06f * t
                scaleY = 0.94f + 0.06f * t
                alpha = (t * 1.6f).coerceAtMost(1f)
            }
            .background(colors.paper),
    ) {
        // Turned like paper: right to left, as in a printed mushaf.
        CurlPager(
            curl, mushaf, layouts, colors, selected ?: flash,
            onAyah = {
                if (picking) {
                    picking = false
                    shareNow = true
                }
                selected = it
            },
            onBackground = { if (picking) picking = false else chrome = !chrome },
            onTurnStart = { chrome = false },
            // Inset by the phone's bars even while they're hidden, so the page never jumps.
            pageModifier = Modifier.windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility)
                .windowInsetsPadding(WindowInsets.navigationBarsIgnoringVisibility).padding(top = 52.dp, bottom = 44.dp),
        )

        // The bar: back, where you are, and the page's time.
        AnimatedVisibility(chrome, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.align(Alignment.TopCenter)) {
            Box(
                Modifier.fillMaxWidth().background(colors.paper).windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility).height(56.dp).padding(horizontal = Space.s),
            ) {
                if (locked()) {
                    // Held: the way out is a pause, said plainly.
                    Text(
                        stringResource(R.string.quran_pause),
                        style = Type.label.copy(color = colors.ink),
                        modifier = Modifier.align(Alignment.CenterStart).clip(RoundedCornerShape(50)).background(colors.band)
                            .pressable(onClick = { pausing = true }).padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                } else {
                    Box(
                        Modifier.align(Alignment.CenterStart).size(48.dp).clip(CircleShape).pressable(onClick = onClose),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.quran_close), tint = colors.ink, modifier = Modifier.size(22.dp))
                    }
                }
                Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                    val surah = mushaf.surahsOfPage(page).last()
                    Text(Quran.latinNames[surah - 1], style = Type.titleM.copy(color = colors.ink, lineHeight = 20.sp))
                    Text(
                        stringResource(R.string.quran_page_juz, page, mushaf.juzOfPage(page)),
                        style = Type.caption.copy(color = colors.ink.copy(alpha = 0.6f), lineHeight = 14.sp),
                    )
                }
            }
        }

        // The page's time stays in view when the bars step aside: it's what the reading counts by.
        Box(
            Modifier.align(Alignment.TopEnd).windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility)
                .height(56.dp).padding(end = Space.s),
            contentAlignment = Alignment.Center,
        ) {
            PageTimer({ seconds }, settings.secondsPerPage, pageRead, reading, colors) { explaining = !explaining }
        }

        // As it opens: counting or only looking, and the switch to the other.
        AnimatedVisibility(
            hinting && !explaining,
            enter = fadeIn(tween(240)) + androidx.compose.animation.scaleIn(tween(320, easing = Motion.emphasized), initialScale = 0.85f, transformOrigin = TransformOrigin(0.92f, 0f)),
            exit = fadeOut(tween(220)) + androidx.compose.animation.scaleOut(targetScale = 0.92f, transformOrigin = TransformOrigin(0.92f, 0f)),
            modifier = Modifier.align(Alignment.TopEnd).windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility)
                .padding(top = 50.dp, end = Space.s),
        ) {
            ReadingHint(
                reading, colors,
                onSwitch = {
                    hinting = false
                    if (reading) {
                        // Only looking: nothing more counts until asked.
                        reading = false
                        stayLooking = true
                    } else {
                        reading = true
                        held = null
                        if (seconds >= settings.secondsPerPage && !pageRead) {
                            store.markRead(page)
                            store.setLastPage(page)
                        }
                    }
                    org.adhkaar.app.ui.components.Haptics.confirm(view)
                },
                onDismiss = { hinting = false },
            )
        }

        // What the ring means while only looking, and a way to count from here.
        AnimatedVisibility(
            explaining, enter = fadeIn() + androidx.compose.animation.scaleIn(initialScale = 0.9f, transformOrigin = TransformOrigin(1f, 0f)),
            exit = fadeOut() + androidx.compose.animation.scaleOut(targetScale = 0.9f, transformOrigin = TransformOrigin(1f, 0f)),
            modifier = Modifier.align(Alignment.TopEnd).windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility)
                .padding(top = 56.dp, end = Space.m),
        ) {
            TimerNote(
                reading, colors,
                onCount = {
                    explaining = false
                    reading = true
                    held = null
                    // A page already read through counts at once.
                    if (seconds >= settings.secondsPerPage && !pageRead) {
                        store.markRead(page)
                        store.setLastPage(page)
                    }
                    org.adhkaar.app.ui.components.Haptics.confirm(view)
                },
                onDismiss = { explaining = false },
            )
        }

        // Pages that counted by themselves, said once, with a way back.
        AnimatedVisibility(
            justCounted != null,
            enter = fadeIn() + androidx.compose.animation.slideInVertically { it / 2 },
            exit = fadeOut() + androidx.compose.animation.slideOutVertically { it / 2 },
            modifier = Modifier.align(Alignment.BottomCenter).windowInsetsPadding(WindowInsets.navigationBarsIgnoringVisibility)
                .padding(bottom = 52.dp),
        ) {
            Row(
                Modifier.clip(RoundedCornerShape(50)).background(colors.ink).padding(start = 18.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Check, null, tint = colors.paper, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.quran_counted_auto), style = Type.caption.copy(color = colors.paper, fontSize = 13.sp))
                Spacer(Modifier.width(10.dp))
                Text(
                    stringResource(R.string.quran_counted_undo),
                    style = Type.label.copy(color = colors.paper, fontSize = 13.sp),
                    modifier = Modifier.clip(RoundedCornerShape(50)).pressable(onClick = {
                        justCounted?.let { (pages, before) ->
                            store.unmarkRead(pages)
                            store.setLastPage(before)
                        }
                        justCounted = null
                        reading = false
                        stayLooking = true
                    }).padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }

        // Today's reading, at the foot of the page.
        AnimatedVisibility(chrome, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.align(Alignment.BottomCenter)) {
            val status = org.adhkaar.app.data.quran.GoalMath.status(readingGoal, log, today)
            val goal = target ?: status.share
            Column(
                Modifier.fillMaxWidth().background(colors.paper).windowInsetsPadding(WindowInsets.navigationBarsIgnoringVisibility)
                    .padding(start = Space.l, end = Space.l, bottom = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    if (!reading) stringResource(R.string.quran_looking)
                    else stringResource(R.string.quran_today_progress, (if (target != null) readToday else status.today).coerceAtMost(goal), goal),
                    style = Type.caption.copy(color = colors.ink, fontSize = 13.sp),
                    modifier = Modifier.background(colors.band, RoundedCornerShape(50)).padding(horizontal = 14.dp, vertical = 6.dp),
                )
            }
        }

        // The first time: ayahs can be tapped.
        val (ayahTip, hideAyahTip) = org.adhkaar.app.ui.components.rememberTip(org.adhkaar.app.ui.components.Tips.AYAH_TAP, ready = !picking)
        org.adhkaar.app.ui.components.TipBubble(
            stringResource(R.string.tip_ayah_tap), ayahTip && !picking,
            Modifier.align(Alignment.BottomCenter).windowInsetsPadding(WindowInsets.navigationBarsIgnoringVisibility).padding(bottom = 14.dp),
            arrow = org.adhkaar.app.ui.components.TipArrow.NONE, onDismiss = hideAyahTip,
        )

        // A screenshot of the page: offer a clean card of one of its ayahs instead.
        org.adhkaar.app.ui.share.ScreenshotNudge(
            shots = if (selected == null && !picking) shots else 0,
            subject = stringResource(R.string.shot_subject_ayah),
            modifier = Modifier.align(Alignment.TopCenter).windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility).padding(top = 60.dp),
        ) {
            chrome = false
            picking = true
        }
        // Which ayah: asked plainly, at the foot of the page, until one is tapped (or let go).
        AnimatedVisibility(
            picking,
            enter = fadeIn() + androidx.compose.animation.slideInVertically { it / 2 },
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter).windowInsetsPadding(WindowInsets.navigationBarsIgnoringVisibility).padding(bottom = Space.xl),
        ) {
            val pulse by androidx.compose.animation.core.rememberInfiniteTransition(label = "pick").animateFloat(
                0.55f, 1f, androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(900), androidx.compose.animation.core.RepeatMode.Reverse), label = "pickPulse",
            )
            Row(
                Modifier.background(colors.ink, RoundedCornerShape(50)).padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.TouchApp, null, tint = colors.paper, modifier = Modifier.size(16.dp).graphicsLayer { alpha = pulse })
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.shot_pick), style = Type.caption.copy(color = colors.paper, fontSize = 13.sp))
                Spacer(Modifier.width(6.dp))
                Icon(
                    Icons.Rounded.Close, stringResource(R.string.quran_done), tint = colors.paper.copy(alpha = 0.7f),
                    modifier = Modifier.clip(RoundedCornerShape(50)).pressable { picking = false }.padding(8.dp).size(16.dp),
                )
            }
        }
    }

    selected?.let { ayah -> AyahSheet(ayah, startSharing = shareNow, onDismiss = { selected = null; shareNow = false }) }
    if (pausing) PauseDialog(breakOptions(), onDismiss = { pausing = false }) { minutes ->
        pausing = false
        onBreak?.invoke(minutes)
    }
}

/** How long to pause a held reading: the pauses that end before the reminder's hour does. */
@Composable
internal fun PauseDialog(options: List<Int>, onDismiss: () -> Unit, onPick: (Int) -> Unit) {
    if (options.isEmpty()) {
        // No pause left before the reminder lets go: said plainly, with one way on.
        org.adhkaar.app.ui.settings.GlassDialog(stringResource(R.string.break_last_title), onDismiss) {
            Text(stringResource(R.string.quran_pause_none), style = Type.bodyM.copy(color = Nur.textSecondary))
            Spacer(Modifier.height(Space.xl))
            org.adhkaar.app.ui.components.PrimaryButton(stringResource(R.string.break_keep_reading), Modifier.fillMaxWidth(), icon = null, onClick = onDismiss)
        }
        return
    }
    org.adhkaar.app.ui.settings.GlassDialog(stringResource(R.string.quran_pause_title), onDismiss) {
        Text(stringResource(R.string.quran_pause_hint), style = Type.bodyM)
        Spacer(Modifier.height(Space.l))
        options.forEach { minutes ->
            org.adhkaar.app.ui.components.SecondaryButton(stringResource(R.string.quran_pause_for, minutes)) { onPick(minutes) }
            Spacer(Modifier.height(Space.s))
        }
    }
}

/**
 * A ring that fills over the page's time, then a tick. While only looking something up it fills
 * in the ink's own grey, not the gold: the time is kept, but it isn't counting yet.
 */
@Composable
private fun PageTimer(secondsOf: () -> Int, total: Int, read: Boolean, counting: Boolean, colors: PageColors, onClick: () -> Unit) {
    // Read here, not by the reader: the tick each second redraws only this ring.
    val seconds = secondsOf()
    val left = (total - seconds).coerceAtLeast(0)
    val fill by androidx.compose.animation.animateColorAsState(if (counting || read) colors.accent else colors.ink.copy(alpha = 0.4f), tween(400), label = "ring")
    Box(Modifier.size(48.dp).clip(CircleShape).pressable(onClick = onClick), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(38.dp)) {
            val stroke = 3.dp.toPx()
            val inset = stroke / 2
            drawArc(colors.frame.copy(alpha = 0.25f), 0f, 360f, false, Offset(inset, inset), Size(size.width - stroke, size.height - stroke), style = Stroke(stroke))
            drawArc(
                fill, -90f, 360f * (if (read) 1f else (seconds / total.toFloat()).coerceAtMost(1f)), false,
                Offset(inset, inset), Size(size.width - stroke, size.height - stroke), style = Stroke(stroke, cap = StrokeCap.Round),
            )
        }
        if (read) {
            Icon(Icons.Rounded.Check, null, tint = colors.accent, modifier = Modifier.size(18.dp))
        } else {
            Text("${left / 60}:${"%02d".format(left % 60)}", style = Type.caption.copy(color = colors.ink, fontSize = 10.sp))
        }
    }
}

/** How long the opening hint stays; tests hold it to capture it. */
internal object ReadingHintTime {
    var shownMillis = 5_000L
}

/**
 * Under the ring as the mushaf opens, pointing up at it: "Counting as reading" with "Just
 * looking" beside it, or the other way round.
 */
@Composable
private fun ReadingHint(counting: Boolean, colors: PageColors, onSwitch: () -> Unit, onDismiss: () -> Unit) {
    Column(horizontalAlignment = Alignment.End) {
        // The pointer, under the ring's middle.
        Box(
            Modifier
                .padding(end = 18.dp)
                .size(12.dp)
                .graphicsLayer { rotationZ = 45f; translationY = 6.dp.toPx() }
                .background(colors.ink, RoundedCornerShape(2.dp)),
        )
        Row(
            Modifier.clip(RoundedCornerShape(50)).background(colors.ink).pressable(haptic = false, onClick = onDismiss)
                .padding(start = 14.dp, end = 5.dp, top = 5.dp, bottom = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(if (counting) colors.accent else colors.paper.copy(alpha = 0.5f)))
            Spacer(Modifier.width(8.dp))
            Text(
                stringResource(if (counting) R.string.quran_hint_counting else R.string.quran_hint_looking),
                style = Type.caption.copy(color = colors.paper, fontSize = 13.sp),
            )
            Spacer(Modifier.width(10.dp))
            Text(
                stringResource(if (counting) R.string.quran_hint_to_looking else R.string.quran_hint_to_counting),
                style = Type.label.copy(color = colors.ink, fontSize = 13.sp),
                modifier = Modifier.clip(RoundedCornerShape(50)).background(colors.paper).pressable(onClick = onSwitch)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }
    }
}

/** Under the ring when it's tapped: what it counts, and (while looking up) a way to count from here. */
@Composable
private fun TimerNote(counting: Boolean, colors: PageColors, onCount: () -> Unit, onDismiss: () -> Unit) {
    Column(
        Modifier.width(250.dp).clip(RoundedCornerShape(18.dp)).background(colors.band).pressable(haptic = false, onClick = onDismiss)
            .padding(16.dp),
    ) {
        Text(
            stringResource(if (counting) R.string.quran_ring_counting else R.string.quran_ring_looking),
            style = Type.caption.copy(color = colors.ink, fontSize = 13.sp, lineHeight = 18.sp),
        )
        if (!counting) {
            Spacer(Modifier.height(12.dp))
            Text(
                stringResource(R.string.quran_count_from_here),
                style = Type.label.copy(color = colors.paper, fontSize = 13.sp),
                modifier = Modifier.clip(RoundedCornerShape(50)).background(colors.accent).pressable(onClick = onCount)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            )
        }
    }
}

/**
 * An ayah: its words, its meaning with its footnotes, and what can be done with it. The Arabic
 * reads right to left from the right edge, the meaning left to right from the left, both across
 * the same width.
 */
@Composable
private fun AyahSheet(ayah: Int, startSharing: Boolean = false, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val mushaf = remember { Mushaf.get(context) }
    val meanings = remember { Meanings.get(context) }
    val store = remember { QuranStore.get(context) }
    val saved by store.saved.collectAsState()
    val (surah, number) = Quran.ref(ayah)
    val meaning = remember(ayah) { meanings.of(ayah) }
    val arabic = mushaf.ayahs[ayah].joinToString(" ")
    val accent = LocalAura.current.accent
    var sharing by remember { mutableStateOf(startSharing) }
    GlassDialog("${Quran.latinNames[surah - 1]} · $surah:$number", onDismiss) {
        Column(Modifier.fillMaxWidth().heightIn(max = 460.dp).verticalScroll(rememberScrollState())) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                Text(
                    arabic + " " + Quran.arabicDigits(number),
                    style = Type.arabicReading.copy(
                        fontFamily = UthmanicHafs, fontSize = 25.sp, lineHeight = 2.05.em, color = Nur.textPrimary,
                        textDirection = TextDirection.Rtl,
                    ),
                    textAlign = TextAlign.Start,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(Modifier.height(Space.m))
            Box(Modifier.fillMaxWidth().height(1.dp).background(Nur.textPrimary.copy(alpha = 0.1f)))
            Spacer(Modifier.height(Space.m))
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Column(Modifier.fillMaxWidth()) {
                    Text(meaning.text, style = Type.bodyL.copy(color = Nur.textPrimary, textDirection = TextDirection.Ltr), textAlign = TextAlign.Start, modifier = Modifier.fillMaxWidth())
                    meaning.footnotes.forEach {
                        Spacer(Modifier.height(Space.s))
                        Text(it, style = Type.caption.copy(textDirection = TextDirection.Ltr), textAlign = TextAlign.Start, modifier = Modifier.fillMaxWidth())
                    }
                    Spacer(Modifier.height(Space.m))
                    Text(meanings.credit, style = Type.caption.copy(fontSize = 10.sp, color = accent.copy(alpha = 0.7f)), modifier = Modifier.fillMaxWidth())
                }
            }
        }
        Spacer(Modifier.height(Space.l))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.s)) {
            val isSaved = ayah in saved
            SheetAction(if (isSaved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder, stringResource(if (isSaved) R.string.quran_saved else R.string.quran_save), Modifier.weight(1f)) {
                store.toggleSaved(ayah)
            }
            SheetAction(Icons.Rounded.ContentCopy, stringResource(R.string.quran_copy), Modifier.weight(1f)) {
                val text = "$arabic\n\n${meaning.text}\n— ${Quran.latinNames[surah - 1]} $surah:$number"
                (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("ayah", text))
            }
            SheetAction(Icons.Rounded.IosShare, stringResource(R.string.quran_share), Modifier.weight(1f)) { sharing = true }
        }
        Spacer(Modifier.height(Space.m))
        PrimaryButton(stringResource(R.string.quran_done), Modifier.fillMaxWidth(), icon = null, onClick = onDismiss)
    }
    if (sharing) {
        // The card carries the meaning only when it has no footnote markers: QuranEnc allows no
        // edits, and markers pointing at notes the card can't hold would mislead.
        val withMeaning = meaning.footnotes.isEmpty() && !Regex("\\[\\d+]").containsMatchIn(meaning.text)
        val card = org.adhkaar.app.data.SessionDhikr(
            id = "ayah_$ayah",
            title = "${Quran.latinNames[surah - 1]} · $surah:$number",
            count = 1,
            arabic = arabic,
            transliteration = "",
            translation = if (withMeaning) meaning.text else "",
            reference = if (withMeaning) "Qur'an $surah:$number · Rowwad Translation Center, QuranEnc.com" else "Qur'an $surah:$number",
            virtue = null,
        )
        org.adhkaar.app.ui.share.ShareSheet(card, quran = true, onDismiss = { sharing = false })
    }
}

@Composable
private fun SheetAction(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, modifier: Modifier, onClick: () -> Unit) {
    Row(
        modifier
            .height(44.dp)
            .background(Color.White.copy(alpha = 0.07f), RoundedCornerShape(50))
            .pressable(onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = LocalAura.current.accent, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(Space.s))
        Text(label, style = Type.label)
    }
}

/** Hides the phone's status and navigation bars while [visible] is false; a swipe from the edge shows them briefly. */
@Composable
private fun ImmersiveBars(visible: Boolean) {
    val view = androidx.compose.ui.platform.LocalView.current
    val window = (LocalContext.current as? android.app.Activity)?.window ?: return
    DisposableEffect(visible) {
        val controller = androidx.core.view.WindowCompat.getInsetsController(window, view)
        controller.systemBarsBehavior = androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (visible) controller.show(androidx.core.view.WindowInsetsCompat.Type.systemBars())
        else controller.hide(androidx.core.view.WindowInsetsCompat.Type.systemBars())
        onDispose { controller.show(androidx.core.view.WindowInsetsCompat.Type.systemBars()) }
    }
}

/** Reading keeps the screen on, as a session does. */
@Composable
private fun KeepScreenOn() {
    val context = LocalContext.current
    DisposableEffect(Unit) {
        val window = (context as? android.app.Activity)?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }
}
