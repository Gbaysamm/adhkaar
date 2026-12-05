package org.adhkaar.app.ui.quran

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.adhkaar.app.R
import org.adhkaar.app.data.quran.GoalKind
import org.adhkaar.app.data.quran.GoalStatus
import org.adhkaar.app.data.quran.Mushaf
import org.adhkaar.app.data.quran.Quran
import org.adhkaar.app.data.quran.QuranStore
import org.adhkaar.app.data.quran.ReadingGoal
import org.adhkaar.app.ui.components.GlassCard
import org.adhkaar.app.ui.components.Haptics
import org.adhkaar.app.ui.components.entrance
import org.adhkaar.app.ui.components.pressable
import org.adhkaar.app.ui.theme.LocalAura
import org.adhkaar.app.ui.theme.Motion
import org.adhkaar.app.ui.theme.Nur
import org.adhkaar.app.ui.theme.Type
import org.adhkaar.app.ui.theme.UthmanicHafs
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.delay

/**
 * The page the day's reading opens on, shown as it is in the mushaf: the top of the real page
 * on its paper, fading toward the foot, where it says the goal, where you are and how much of
 * today's share is read, with a mark for each page. The whole page is the way in; it gives a
 * little under the finger, like a page about to be lifted.
 *
 * It moves only for news: a goal just set settles onto the page, each page read since it was last
 * seen lights its mark with a tick, and the day's share met makes the page glow once.
 */
@Composable
fun TodayPage(page: Int, goal: ReadingGoal, status: GoalStatus, onRead: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val view = LocalView.current
    val mushaf = remember { Mushaf.get(context) }
    val layouts = remember(density) { PageLayouts(context.applicationContext, density) }
    val settings by remember { QuranStore.get(context) }.settings.collectAsState()
    val night = remember { LocalTime.now().let { it.hour >= 19 || it.hour < 6 } }
    val colors = PageColors.of(settings.theme, night)
    val shape = RoundedCornerShape(22.dp)
    val today = LocalDate.now()
    val met = status.share > 0 && status.todayLeft == 0

    // Today's marks, in pages. They light from what was shown last time (none, the first time
    // today), so only pages read since are new, each with a tick.
    val target = when {
        status.startsIn != null || status.share == 0 -> 0f
        goal.kind != GoalKind.DAILY && status.complete -> status.share.toFloat()
        else -> status.today.coerceAtMost(status.share).toFloat()
    }
    val seenBefore = if (Shown.day == today) Shown.read.coerceAtMost(target) else 0f
    val marks = remember { Animatable(seenBefore) }
    val glow = remember { Animatable(0f) }
    LaunchedEffect(target, Shown.readerOpen) {
        if (Shown.readerOpen) return@LaunchedEffect
        val celebrate = Shown.day == today && target > Shown.read
        val metBefore = Shown.day == today && Shown.met
        Shown.day = today
        Shown.read = target
        Shown.met = met
        if (celebrate) {
            // Let the mushaf finish closing first.
            delay(300)
            // One page at a time, each landing with a tick.
            var at = marks.value
            var first = true
            while (at < target) {
                val next = (kotlin.math.floor(at) + 1f).coerceAtMost(target)
                marks.animateTo(next, tween(420, delayMillis = if (first) 450 else 60, easing = Motion.emphasized))
                first = false
                Haptics.tick(view)
                at = next
            }
            if (met && !metBefore) {
                Haptics.success(view)
                glow.animateTo(1f, tween(380))
                glow.animateTo(0f, tween(1600, easing = Motion.emphasized))
            }
        } else {
            marks.animateTo(target, tween(1000, delayMillis = 250, easing = Motion.emphasized))
        }
    }

    // A goal just set settles onto the page: from above, larger, then still, with a soft click.
    val settle = remember { Animatable(1f) }
    LaunchedEffect(goal) {
        val changed = Shown.goal != null && Shown.goal != goal
        Shown.goal = goal
        if (changed) {
            settle.snapTo(0f)
            // Wait for the page it was set on to step away, so the settling is seen.
            delay(420)
            settle.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = 260f))
            Haptics.confirm(view)
        }
    }

    Box(
        modifier
            .fillMaxWidth()
            .height(430.dp)
            .entrance(0)
            // The leaves beneath: the book's edge, two sheets under this one.
            .drawBehind {
                val r = CornerRadius(22.dp.toPx())
                listOf(10.dp to 0.5f, 5.dp to 0.3f).forEach { (d, shade) ->
                    val inset = d.toPx()
                    drawRoundRect(
                        androidx.compose.ui.graphics.lerp(colors.paper, Color.Black, shade),
                        topLeft = Offset(inset, inset * 1.2f), size = Size(size.width - inset * 2, size.height),
                        cornerRadius = r,
                    )
                }
                // The day done: the page's gold glows around it, once.
                if (glow.value > 0f) {
                    listOf(14.dp to 0.18f, 7.dp to 0.35f).forEach { (w, a) ->
                        val sw = w.toPx()
                        drawRoundRect(
                            colors.frame.copy(alpha = a * glow.value), topLeft = Offset(-sw / 2, -sw / 2),
                            size = Size(size.width + sw, size.height + sw), cornerRadius = CornerRadius(22.dp.toPx() + sw / 2),
                            style = androidx.compose.ui.graphics.drawscope.Stroke(sw),
                        )
                    }
                }
            }
            .pressable(haptic = true, scale = 0.985f, shape = shape, onClick = onRead)
            .clip(shape)
            .background(colors.paper),
    ) {
        // The real page, its top two thirds showing.
        MushafPage(
            mushaf, layouts, page, colors, selectedAyah = null,
            onAyah = { onRead() }, onBackground = onRead,
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentHeight(Alignment.Top, unbounded = true)
                .height(640.dp)
                .padding(top = 10.dp),
        )
        // The page fades into its own paper toward the foot.
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(300.dp)
                .background(Brush.verticalGradient(0f to colors.paper.copy(alpha = 0f), 0.32f to colors.paper.copy(alpha = 0.97f), 0.45f to colors.paper)),
        )

        // The goal, where you are, and today's share.
        Row(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(start = 22.dp, end = 16.dp, bottom = 20.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            Column(Modifier.weight(1f)) {
                GoalTag(goalTitle(goal), colors, settle.value)
                Spacer(Modifier.height(10.dp))
                val surah = mushaf.surahsOfPage(page).last()
                Text(
                    Quran.arabicNames[surah - 1],
                    style = Type.bodyL.copy(fontFamily = UthmanicHafs, fontSize = 26.sp, lineHeight = 34.sp, color = colors.ink),
                )
                Text(
                    stringResource(R.string.quran_page_of, page, Quran.latinNames[surah - 1]),
                    style = Type.label.copy(color = colors.ink.copy(alpha = 0.7f)),
                )
                Spacer(Modifier.height(12.dp))
                AnimatedContent(todayLine(goal, status), transitionSpec = { fadeIn(tween(220)).togetherWith(fadeOut(tween(120))) }, label = "today") { t ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (met || (goal.kind != GoalKind.DAILY && status.complete)) {
                            Icon(Icons.Rounded.Check, null, tint = colors.accent, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                        }
                        Text(t, style = Type.bodyL.copy(color = colors.accent, fontWeight = FontWeight.SemiBold))
                    }
                }
                if (status.share > 0 && status.startsIn == null) {
                    Spacer(Modifier.height(8.dp))
                    TodayMarks(status.share, marks.value, colors, Modifier.padding(end = 20.dp))
                }
            }
            // The way in, in the page's own gold.
            Box(
                Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(colors.frame),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowForward, stringResource(R.string.goal_open_page), tint = colors.paper, modifier = Modifier.size(24.dp))
            }
        }
    }
}

/** What the tab last showed, kept while the app runs, so only what's new is celebrated. */
internal object Shown {
    var day: LocalDate? = null
    var read = 0f
    var met = false
    var goal: ReadingGoal? = null
    /** The mushaf is open over the tab: news waits until it closes, to be seen. */
    var readerOpen by mutableStateOf(false)

    fun reset() {
        day = null
        read = 0f
        met = false
        goal = null
    }
}

/** The goal, as a small tag on the page; [settle] runs 0 to 1 as a new goal comes down onto it. */
@Composable
private fun GoalTag(title: String, colors: PageColors, settle: Float) {
    Row(
        Modifier
            .graphicsLayer {
                translationY = (1f - settle) * -36.dp.toPx()
                val sc = 1f + (1f - settle) * 0.25f
                scaleX = sc
                scaleY = sc
                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0.5f)
                alpha = settle.coerceIn(0f, 1f)
            }
            .clip(RoundedCornerShape(50))
            .background(colors.frame.copy(alpha = 0.16f + 0.3f * (1f - settle.coerceIn(0f, 1f))))
            .padding(start = 8.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Flag, null, tint = colors.accent, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(5.dp))
        Text(title, style = Type.caption.copy(color = colors.ink, fontWeight = FontWeight.SemiBold), maxLines = 1)
    }
}

/**
 * Today's share as marks, one for each page, lit in the page's gold as each is read ([read] runs
 * from 0 to [share], so a mark fills as it's counted). Past ten pages the marks would crowd, so
 * they join into one bar.
 */
@Composable
private fun TodayMarks(share: Int, read: Float, colors: PageColors, modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxWidth().height(8.dp)) {
        val off = colors.frame.copy(alpha = 0.22f)
        val r = CornerRadius(size.height / 2)
        if (share > 10) {
            drawRoundRect(off, cornerRadius = r)
            drawRoundRect(colors.frame, size = Size(size.width * (read / share).coerceIn(0f, 1f), size.height), cornerRadius = r)
        } else {
            val gap = 6.dp.toPx()
            // Marks no longer than a fingertip, so one or two pages don't stretch across the page.
            val w = ((size.width - gap * (share - 1)) / share).coerceAtMost(44.dp.toPx())
            repeat(share) { i ->
                val x = i * (w + gap)
                drawRoundRect(off, Offset(x, 0f), Size(w, size.height), r)
                val lit = (read - i).coerceIn(0f, 1f)
                if (lit > 0f) drawRoundRect(colors.frame, Offset(x, 0f), Size(w * lit, size.height), r)
            }
        }
    }
}

@Composable
private fun todayLine(goal: ReadingGoal, status: GoalStatus): String = when {
    status.startsIn != null -> pluralStringResource(R.plurals.goal_starts_in, status.startsIn, status.startsIn)
    goal.kind != GoalKind.DAILY && status.complete -> stringResource(R.string.quran_goal_complete)
    goal.kind != GoalKind.DAILY && status.overdue -> stringResource(R.string.quran_goal_overdue)
    status.share > 0 && status.todayLeft == 0 -> stringResource(R.string.goal_today_done)
    else -> pluralStringResource(R.plurals.quran_today_of, status.share, status.today.coerceAtMost(status.share), status.share)
}
