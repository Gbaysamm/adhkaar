package org.adhkaar.app.ui.quran

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.unit.IntOffset
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.mutableIntStateOf
import kotlin.math.roundToInt
import androidx.compose.ui.draw.shadow
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource
import androidx.compose.foundation.border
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
import androidx.compose.ui.graphics.luminance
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

    var constraintsWidth by remember { mutableIntStateOf(0) }
    Box(
        modifier
            .fillMaxWidth()
            .height(430.dp)
            .onSizeChanged { constraintsWidth = it.width }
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
        val pageHaze = remember { HazeState() }
        val cardWidth = with(density) { constraintsWidth.toDp() }
        MushafPage(
            mushaf, layouts, page, colors, selectedAyah = null,
            onAyah = { onRead() }, onBackground = onRead,
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentHeight(Alignment.Top, unbounded = true)
                .height(640.dp)
                .padding(top = 10.dp)
                .hazeSource(pageHaze),
        )

        // Below, a pane of glass over the page itself: where you are, then today's goal with the
        // way in beside it. Inset so its corners run parallel to the card's (22 - 8).
        val panel = RoundedCornerShape(14.dp)
        // The page fades into its own paper toward the foot, and the glass rests in the fade.
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(280.dp)
                .background(pageFade(colors)),
        )
        var paneAt by remember { mutableStateOf(Offset.Zero) }
        val darkPage = colors.paper.luminance() < 0.3f
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(8.dp)
                .onPlaced { paneAt = it.positionInParent() }
                // Lifted a little off the page, as glass resting on it.
                .shadow(
                    12.dp, panel,
                    ambientColor = if (darkPage) Color.Black else colors.frame.copy(alpha = 0.25f),
                    spotColor = if (darkPage) Color.Black else colors.frame.copy(alpha = 0.3f),
                )
                .clip(panel),
        ) {
            // Liquid glass: the page seen through, bent at the rim. Before Android 13, which can't
            // bend it, frosted: the page blurred.
            if (Build.VERSION.SDK_INT >= 33) {
                // Through the glass, the card as it is around it: the page, faded into its paper.
                LiquidBackdrop(paneAt, colors, Modifier.matchParentSize()) {
                    Box(Modifier.width(cardWidth).height(430.dp).background(colors.paper)) {
                        MushafPage(
                            mushaf, layouts, page, colors, selectedAyah = null,
                            onAyah = { onRead() }, onBackground = onRead,
                            modifier = Modifier.fillMaxWidth().wrapContentHeight(Alignment.Top, unbounded = true).height(640.dp).padding(top = 10.dp),
                        )
                        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(280.dp).background(pageFade(colors)))
                    }
                }
            } else {
                Box(
                    Modifier
                        .matchParentSize()
                        .hazeEffect(
                            state = pageHaze,
                            style = HazeStyle(
                                backgroundColor = colors.paper,
                                tint = HazeTint(
                                    if (darkPage) androidx.compose.ui.graphics.lerp(colors.paper, Color.White, 0.06f).copy(alpha = 0.75f)
                                    else androidx.compose.ui.graphics.lerp(colors.paper, Color.White, 0.4f).copy(alpha = 0.7f),
                                ),
                                blurRadius = 14.dp,
                                noiseFactor = 0.04f,
                            ),
                        )
                        .border(
                            1.dp,
                            if (darkPage) Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.22f), Color.White.copy(alpha = 0.05f), colors.frame.copy(alpha = 0.3f)))
                            else Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.9f), Color.White.copy(alpha = 0.3f), colors.frame.copy(alpha = 0.2f))),
                            panel,
                        ),
                )
            }
            Column(Modifier.padding(start = 16.dp, end = 14.dp, top = 12.dp, bottom = 14.dp)) {
                val surah = mushaf.surahsOfPage(page).last()
                Row {
                    Text(
                        Quran.arabicNames[surah - 1],
                        style = Type.bodyL.copy(fontFamily = UthmanicHafs, fontSize = 22.sp, lineHeight = 30.sp, color = colors.ink),
                        modifier = Modifier.alignByBaseline(),
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        stringResource(R.string.quran_page_of, page, Quran.latinNames[surah - 1]),
                        style = Type.label.copy(color = colors.ink.copy(alpha = 0.65f)),
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        modifier = Modifier.alignByBaseline(),
                    )
                }
                Spacer(Modifier.height(10.dp))
                Box(Modifier.fillMaxWidth().height(1.dp).background(colors.frame.copy(alpha = 0.2f)))
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        GoalLabel(goalTitle(goal), colors, settle.value)
                        Spacer(Modifier.height(4.dp))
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
                            TodayMarks(status.share, marks.value, colors)
                        }
                    }
                    Spacer(Modifier.width(14.dp))
                    // The way in, in the page's own gold.
                    Box(
                        Modifier
                            .size(48.dp)
                            .pressable(haptic = true, scale = 0.9f, shape = CircleShape, onClick = onRead)
                            .shadow(8.dp, CircleShape, ambientColor = colors.frame, spotColor = colors.frame)
                            .clip(CircleShape)
                            .background(Brush.verticalGradient(listOf(androidx.compose.ui.graphics.lerp(colors.frame, Color.White, 0.12f), colors.frame))),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, stringResource(R.string.goal_open_page), tint = colors.paper, modifier = Modifier.size(22.dp))
                    }
                }
            }
        }
    }
}

/**
 * The page fading into its paper toward the card's foot: almost, not wholly, so a trace of the
 * words still runs on under the glass and the glass has something to bend.
 */
private fun pageFade(colors: PageColors) =
    Brush.verticalGradient(0f to colors.paper.copy(alpha = 0f), 0.42f to colors.paper.copy(alpha = 0.8f), 0.6f to colors.paper.copy(alpha = 0.84f))

/**
 * Liquid glass: the page under the pane drawn again inside it, a touch softened, and bent toward
 * the middle near the rim as through a thick lens; then lit along its edges. [at] is where the
 * pane sits on the card, so the page inside lines up with the page around it.
 */
@RequiresApi(33)
@Composable
private fun LiquidBackdrop(at: Offset, colors: PageColors, modifier: Modifier, page: @Composable () -> Unit) {
    val shader = remember { RuntimeShader(LIQUID) }
    val density = LocalDensity.current
    Box(
        modifier
            .clipToBounds()
            .graphicsLayer {
                shader.setFloatUniform("size", size.width, size.height)
                shader.setFloatUniform("radius", 14.dp.toPx())
                shader.setFloatUniform("edge", 18.dp.toPx())
                renderEffect = android.graphics.RenderEffect.createChainEffect(
                    android.graphics.RenderEffect.createRuntimeShaderEffect(shader, "content"),
                    android.graphics.RenderEffect.createBlurEffect(2.5.dp.toPx(), 2.5.dp.toPx(), android.graphics.Shader.TileMode.CLAMP),
                ).asComposeRenderEffect()
            },
    ) {
        Box(
            Modifier
                .wrapContentSize(Alignment.TopStart, unbounded = true)
                .offset { IntOffset(-at.x.roundToInt(), -at.y.roundToInt()) },
        ) { page() }
    }
    // A veil of the paper, so the words on the glass read, and the light on its edges. On a dark
    // page the glass is smoked, not milky: a whisper of light, a dim rim with gold at its foot.
    val dark = colors.paper.luminance() < 0.3f
    Box(
        modifier.drawBehind {
            drawRect(
                if (dark) androidx.compose.ui.graphics.lerp(colors.paper, Color.White, 0.06f).copy(alpha = 0.6f)
                else androidx.compose.ui.graphics.lerp(colors.paper, Color.White, 0.35f).copy(alpha = 0.5f),
            )
            // A sheen across the top, as light on a curved surface.
            drawRect(Brush.verticalGradient(0f to Color.White.copy(alpha = if (dark) 0.07f else 0.45f), 0.35f to Color.White.copy(alpha = 0f)))
            // The underside a little darker, where the glass thickens.
            drawRect(Brush.verticalGradient(0.75f to Color.Transparent, 1f to (if (dark) Color.Black.copy(alpha = 0.18f) else colors.frame.copy(alpha = 0.10f))))
            val r = CornerRadius(14.dp.toPx())
            val w = (if (dark) 1.dp else 1.2.dp).toPx()
            drawRoundRect(
                if (dark) Brush.linearGradient(
                    0f to Color.White.copy(alpha = 0.26f), 0.45f to Color.White.copy(alpha = 0.05f),
                    0.75f to colors.frame.copy(alpha = 0.12f), 1f to colors.frame.copy(alpha = 0.35f),
                    start = Offset.Zero, end = Offset(size.width, size.height),
                ) else Brush.linearGradient(
                    0f to Color.White.copy(alpha = 0.95f), 0.45f to Color.White.copy(alpha = 0.15f),
                    0.7f to colors.frame.copy(alpha = 0.15f), 1f to Color.White.copy(alpha = 0.6f),
                    start = Offset.Zero, end = Offset(size.width, size.height),
                ),
                topLeft = Offset(w / 2, w / 2), size = Size(size.width - w, size.height - w),
                cornerRadius = r, style = androidx.compose.ui.graphics.drawscope.Stroke(w),
            )
        },
    )
}

// For each point of the pane, the page is read from a little further in the nearer it is to the
// rim, so the edge bends what's under it like the lip of a lens.
private const val LIQUID = """
uniform shader content;
uniform float2 size;
uniform float radius;
uniform float edge;

float box(float2 p, float2 b, float r) {
    float2 q = abs(p) - b + float2(r);
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
}

half4 main(float2 coord) {
    float2 c = size * 0.5;
    float2 p = coord - c;
    float d = box(p, c, radius);
    float t = clamp(1.0 + d / edge, 0.0, 1.0);
    float k = t * t * t;
    float2 e = float2(1.0, 0.0);
    float2 n = normalize(float2(box(p + e.xy, c, radius) - box(p - e.xy, c, radius), box(p + e.yx, c, radius) - box(p - e.yx, c, radius)) + 0.0001);
    return content.eval(coord - n * edge * 0.9 * k);
}
"""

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

/**
 * The heading of the goal part: "Today's goal" and the goal itself. [settle] runs 0 to 1 as a new
 * goal comes down onto the page.
 */
@Composable
private fun GoalLabel(title: String, colors: PageColors, settle: Float) {
    Row(
        Modifier.graphicsLayer {
            translationY = (1f - settle) * -28.dp.toPx()
            val sc = 1f + (1f - settle) * 0.2f
            scaleX = sc
            scaleY = sc
            transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0.5f)
            alpha = settle.coerceIn(0f, 1f)
        },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Flag, null, tint = colors.accent, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(6.dp))
        Text(
            stringResource(R.string.quran_todays_goal),
            style = Type.caption.copy(color = colors.ink.copy(alpha = 0.6f), fontWeight = FontWeight.SemiBold),
            maxLines = 1,
        )
        Text(
            " · $title",
            style = Type.caption.copy(color = colors.ink, fontWeight = FontWeight.SemiBold),
            maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
        )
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
internal fun todayLine(goal: ReadingGoal, status: GoalStatus): String = when {
    status.startsIn != null -> pluralStringResource(R.plurals.goal_starts_in, status.startsIn, status.startsIn)
    goal.kind != GoalKind.DAILY && status.complete -> stringResource(R.string.quran_goal_complete)
    goal.kind != GoalKind.DAILY && status.overdue -> stringResource(R.string.quran_goal_overdue)
    status.share > 0 && status.todayLeft == 0 -> stringResource(R.string.goal_today_done)
    else -> pluralStringResource(R.plurals.quran_today_of, status.share, status.today.coerceAtMost(status.share), status.share)
}
