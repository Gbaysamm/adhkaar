package org.adhkaar.app.ui.recap

import androidx.compose.foundation.verticalScroll
import org.adhkaar.app.ui.components.digits
import org.adhkaar.app.ui.components.appLocale
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.adhkaar.app.R
import org.adhkaar.app.data.Habit
import org.adhkaar.app.data.RecapKind
import org.adhkaar.app.data.monthName
import org.adhkaar.app.data.SessionDhikr
import org.adhkaar.app.data.PeriodRecap
import org.adhkaar.app.ui.components.Haptics
import org.adhkaar.app.ui.components.NurOrb
import org.adhkaar.app.ui.components.PrimaryButton
import org.adhkaar.app.ui.components.SecondaryButton
import org.adhkaar.app.ui.components.glass
import org.adhkaar.app.ui.components.pressable
import org.adhkaar.app.ui.share.GoldOrnament
import org.adhkaar.app.ui.share.shareImage
import org.adhkaar.app.ui.theme.InstrumentSerif
import org.adhkaar.app.ui.theme.Motion
import org.adhkaar.app.ui.theme.Nur
import org.adhkaar.app.ui.theme.Space
import org.adhkaar.app.ui.theme.Type
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import java.time.format.TextStyle as DateTextStyle

/** The pages of the week, in the order they're told; those with nothing to say are left out. */
enum class RecapPage { COVER, DAYS, TREND, ADHKAAR, QURAN, TIME, BEYOND, HELD, STREAK, CLOSE }

fun pagesOf(recap: PeriodRecap, held: SessionDhikr?): List<RecapPage> = RecapPage.entries.filter {
    when (it) {
        RecapPage.TREND -> recap.kind != RecapKind.WEEK && recap.buckets.count { it.length > 0 } >= 2
        RecapPage.ADHKAAR -> recap.adhkaar > 0
        RecapPage.QURAN -> recap.pages > 0 || recap.lastPages > 0 || recap.goal != null
        RecapPage.TIME -> recap.usualMorning != null || recap.usualEvening != null
        RecapPage.BEYOND -> recap.collections + recap.extras + recap.fullDays > 0
        RecapPage.HELD -> held != null
        else -> true
    }
}

/** How long a page stays before the next, unless held. The last one waits. */
private const val PAGE_MILLIS = 7_000

// Each page has its own light: a night of its colour and two soft glows that drift.
private class Palette(val top: Color, val mid: Color, val glowA: Color, val glowB: Color)

private val palettes = mapOf(
    RecapPage.COVER to Palette(Color(0xFF2E1322), Color(0xFF120A14), Color(0xFFFF9A62), Color(0xFFE2557A)),
    RecapPage.TREND to Palette(Color(0xFF102233), Color(0xFF07111C), Color(0xFF5EC8F2), Color(0xFFF2CF8A)),
    RecapPage.DAYS to Palette(Color(0xFF1C1640), Color(0xFF0B0920), Color(0xFFF2CF8A), Color(0xFF6A4CFF)),
    RecapPage.ADHKAAR to Palette(Color(0xFF0E2B26), Color(0xFF061412), Color(0xFF2FD3A0), Color(0xFFF2CF8A)),
    RecapPage.QURAN to Palette(Color(0xFF241D10), Color(0xFF100D08), Color(0xFFF2CF8A), Color(0xFF1E8C7E)),
    RecapPage.TIME to Palette(Color(0xFF1E1236), Color(0xFF0A0818), Color(0xFFFF9A62), Color(0xFF4B74FF)),
    RecapPage.BEYOND to Palette(Color(0xFF1D1236), Color(0xFF0C0818), Color(0xFFB48CFF), Color(0xFFF2CF8A)),
    RecapPage.HELD to Palette(Color(0xFF0C1830), Color(0xFF060C1A), Color(0xFF8FB1FF), Color(0xFF2B5BFF)),
    RecapPage.STREAK to Palette(Color(0xFF31120A), Color(0xFF140806), Color(0xFFFF6A3D), Color(0xFFF2CF8A)),
    RecapPage.CLOSE to Palette(Color(0xFF1A1626), Color(0xFF0B0A12), Color(0xFFF2CF8A), Color(0xFF6A4CFF)),
)

/**
 * The week as stories: a bar for each page across the top, tap the right to go on and the left
 * to go back, hold anywhere to pause. Each page is its own colour with one drawn picture and one
 * number as its hero, and everything on it arrives in turn. Any page can be sent as a picture
 * (the size of a status); the last one also sends the week as a card.
 */
@Composable
fun RecapStories(
    recap: PeriodRecap,
    held: SessionDhikr?,
    onClose: () -> Unit,
    startAt: Int = 0,
    still: Boolean = false,
) {
    val view = LocalView.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val pages = remember(recap, held) { pagesOf(recap, held) }
    var index by rememberSaveable { mutableIntStateOf(startAt.coerceIn(0, pages.lastIndex)) }
    var paused by remember { mutableStateOf(still) }
    var sharingWeek by remember { mutableStateOf(false) }
    val progress = remember { Animatable(if (still) 0.45f else 0f) }
    val last = index == pages.lastIndex
    val layer = rememberGraphicsLayer()

    LaunchedEffect(index) { if (!still) progress.snapTo(0f) }
    LaunchedEffect(index, paused) {
        if (last) { progress.snapTo(1f); return@LaunchedEffect }
        if (paused) return@LaunchedEffect
        val left = ((1f - progress.value) * PAGE_MILLIS).toInt()
        progress.animateTo(1f, tween(left, easing = LinearEasing))
        index++
        Haptics.tick(view)
    }
    fun go(to: Int) {
        if (to < 0) return
        if (to > pages.lastIndex) { onClose(); return }
        Haptics.tick(view)
        index = to
    }
    fun sharePage() {
        paused = true
        Haptics.confirm(view)
        scope.launch {
            val bitmap = layer.toImageBitmap().asAndroidBitmap()
            shareImage(
                context, bitmap, "adhkaar-week-${recap.start}-${pages[index].name.lowercase()}",
                context.getString(R.string.recap_share_text, recap.kept, recap.adhkaar),
                context.getString(R.string.recap_share_chooser),
            )
        }
    }

    Box(Modifier.fillMaxSize().background(Color(0xFF07060C)).testTag("recap")) {
        // What is sent: the page, its light and the quiet name at its foot, without the controls.
        Box(
            Modifier
                .fillMaxSize()
                .drawWithContent {
                    layer.record { this@drawWithContent.drawContent() }
                    drawLayer(layer)
                }
                .pointerInput(pages.size) {
                    detectTapGestures(
                        onPress = {
                            paused = true
                            tryAwaitRelease()
                            paused = still
                        },
                        onTap = { at -> if (at.x < size.width / 3f) go(index - 1) else if (!last) go(index + 1) },
                    )
                },
        ) {
            AnimatedContent(
                targetState = pages[index],
                transitionSpec = { fadeIn(tween(500)).togetherWith(fadeOut(tween(300))) },
                modifier = Modifier.fillMaxSize(),
                label = "recapPage",
            ) { page ->
                Box(Modifier.fillMaxSize()) {
                    PageLight(palettes.getValue(page))
                    Box(
                        Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                            .navigationBarsPadding()
                            .padding(start = Space.gutter, end = Space.gutter, top = 84.dp, bottom = 84.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        when (page) {
                            RecapPage.COVER -> Cover(recap)
                            RecapPage.DAYS -> Days(recap)
                            RecapPage.TREND -> Trend(recap)
                            RecapPage.ADHKAAR -> Adhkaar(recap)
                            RecapPage.QURAN -> Quran(recap)
                            RecapPage.TIME -> Times(recap)
                            RecapPage.BEYOND -> Beyond(recap)
                            RecapPage.HELD -> held?.let { Held(it, recap.heldTimes) }
                            RecapPage.STREAK -> Streak(recap)
                            RecapPage.CLOSE -> Close(onShare = { paused = true; sharingWeek = true }, onDone = onClose)
                        }
                    }
                }
            }
            // The name at the foot, so a page sent on its own says where it's from.
            Row(
                Modifier.align(Alignment.BottomStart).navigationBarsPadding().padding(start = Space.gutter, bottom = 30.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NurOrb(12.dp, float = false)
                Spacer(Modifier.width(8.dp))
                // The name and the dates as two pieces, so each keeps its own direction and the row
                // turns itself around in a right-to-left language.
                val foot = Type.caption.copy(color = Nur.textTertiary, fontSize = 11.sp)
                Text(stringResource(R.string.app_name), style = foot)
                Text("  ·  ", style = foot)
                Text(range(recap, appLocale()), style = foot)
            }
        }

        // The controls, over the page.
        Column(Modifier.fillMaxWidth().statusBarsPadding()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = Space.m, vertical = Space.s),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                pages.indices.forEach { i ->
                    val fill = when {
                        i < index -> 1f
                        i == index -> progress.value
                        else -> 0f
                    }
                    Box(Modifier.weight(1f).height(3.dp).clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.22f))) {
                        Box(Modifier.fillMaxWidth(fill).height(3.dp).background(Color.White))
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(start = Space.gutter, end = Space.s), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(32.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.10f)),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.AutoAwesome, null, tint = Nur.gold, modifier = Modifier.size(16.dp)) }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(title(recap), style = Type.label)
                    Text(range(recap, appLocale()), style = Type.caption)
                }
                val closeLabel = stringResource(R.string.recap_close_cd)
                Box(
                    Modifier.size(48.dp).pressable(shape = CircleShape, onClick = onClose).semantics { contentDescription = closeLabel },
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.Close, null, tint = Nur.textSecondary) }
            }
        }
        if (pages[index] != RecapPage.CLOSE) {
            Row(
                Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(end = Space.gutter, bottom = 20.dp)
                    .height(40.dp)
                    .glass(RoundedCornerShape(50), level = 2)
                    .pressable(shape = RoundedCornerShape(50)) { sharePage() }
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.IosShare, null, tint = Nur.textPrimary, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.recap_share_page), style = Type.label.copy(fontSize = 13.sp))
            }
        }
        if (index == 0) {
            Text(
                stringResource(R.string.recap_cover_hint),
                style = Type.caption,
                textAlign = TextAlign.Center,
                modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 76.dp),
            )
        }
    }
    if (sharingWeek) RecapShareSheet(recap) { sharingWeek = false }
}

/** "Your week", "Your Rajab", "Your year". */
@Composable
internal fun title(recap: PeriodRecap): String = when (recap.kind) {
    RecapKind.WEEK -> stringResource(R.string.recap_title_week)
    RecapKind.MONTH -> stringResource(R.string.recap_title_month, monthName(recap.hijriMonth))
    RecapKind.YEAR -> stringResource(R.string.recap_title_year)
}

@Composable
private fun monthName(month: Int): String =
    org.adhkaar.app.data.IslamicCalendar.monthName(LocalContext.current, month.coerceIn(1, 12))

/** The stretch's own word: week, month, year. */
@Composable
private fun period(recap: PeriodRecap): String = stringResource(
    when (recap.kind) {
        RecapKind.WEEK -> R.string.recap_period_week
        RecapKind.MONTH -> R.string.recap_period_month
        RecapKind.YEAR -> R.string.recap_period_year
    },
)

internal fun range(recap: PeriodRecap, locale: Locale = Locale.getDefault()): String {
    // In the app's language (which may differ from the phone's), with its own digits.
    val day = DateTimeFormatter.ofPattern(if (recap.kind == RecapKind.YEAR) "d MMM yyyy" else "d MMM", locale)
        .withDecimalStyle(java.time.format.DecimalStyle.of(locale))
    // Isolated, so in a right-to-left language the dates keep their order ("8 Feb – 9 Mar").
    return "⁨${recap.start.format(day)} – ${recap.end.format(day)}⁩"
}

// ——— The light behind a page ———

@Composable
private fun PageLight(p: Palette) {
    val drift by rememberInfiniteTransition(label = "light").animateFloat(
        0f, 1f, infiniteRepeatable(tween(9_000, easing = LinearEasing), RepeatMode.Reverse), label = "drift",
    )
    Canvas(Modifier.fillMaxSize()) {
        drawRect(Brush.verticalGradient(listOf(p.top, p.mid, Color(0xFF060509))))
        val a = Offset(size.width * (0.2f + 0.25f * drift), size.height * (0.16f + 0.06f * drift))
        drawRect(Brush.radialGradient(listOf(p.glowA.copy(alpha = 0.34f), Color.Transparent), center = a, radius = size.width * 0.9f))
        val b = Offset(size.width * (0.95f - 0.2f * drift), size.height * (0.82f - 0.05f * drift))
        drawRect(Brush.radialGradient(listOf(p.glowB.copy(alpha = 0.26f), Color.Transparent), center = b, radius = size.width * 0.85f))
        // A fine grain of stars, fixed, for depth.
        repeat(40) { i ->
            val x = ((i * 97) % 100) / 100f * size.width
            val y = ((i * 61 + 17) % 100) / 100f * size.height
            drawCircle(Color.White.copy(alpha = 0.05f + (i % 4) * 0.025f), radius = 0.8.dp.toPx() + (i % 3) * 0.4f, center = Offset(x, y))
        }
    }
}

// ——— Motion: everything arrives in turn ———

/** Rises into place after [delay]: up, in, and to full size, on the app's emphasized curve. */
@Composable
private fun Rise(delay: Int, modifier: Modifier = Modifier, from: Dp = 28.dp, content: @Composable () -> Unit) {
    val a = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(delay.toLong())
        a.animateTo(1f, tween(800, easing = Motion.emphasized))
    }
    Box(
        modifier.graphicsLayer {
            alpha = a.value
            translationY = (1f - a.value) * from.toPx()
            val s = 0.94f + 0.06f * a.value
            scaleX = s; scaleY = s
        },
        contentAlignment = Alignment.Center,
    ) { content() }
}

/** 0 → 1 after [delay] over [millis]: the clock a drawing is drawn by. */
@Composable
private fun drawn(delay: Int, millis: Int = 1_400): Float {
    val a = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(delay.toLong())
        a.animateTo(1f, tween(millis, easing = Motion.emphasized))
    }
    return a.value
}

/** The page's one number: it counts up to itself and lands with a small spring. */
@Composable
private fun Count(value: Int, delay: Int, style: TextStyle, color: Color = Nur.gold) {
    val n = remember { Animatable(0f) }
    val pop = remember { Animatable(0.7f) }
    LaunchedEffect(value) {
        delay(delay.toLong())
        launch { pop.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessLow)) }
        n.animateTo(value.toFloat(), tween(1_200, easing = Motion.emphasized))
    }
    val text = digits(n.value.roundToInt())
    // The display face's tight spacing is for its own (Latin) figures; another script's digits,
    // drawn by a fallback face, keep their natural spacing and height.
    val latin = text.all { it in '0'..'9' }
    Text(
        text,
        style = if (latin) style.copy(color = color) else style.copy(
            // Digits have nothing above or below them, so their line is trimmed to the figures.
            fontFamily = org.adhkaar.app.ui.theme.Type.uiFamily, fontWeight = FontWeight.SemiBold,
            color = color, letterSpacing = 0.sp, lineHeight = style.fontSize,
            lineHeightStyle = androidx.compose.ui.text.style.LineHeightStyle(
                androidx.compose.ui.text.style.LineHeightStyle.Alignment.Center,
                androidx.compose.ui.text.style.LineHeightStyle.Trim.Both,
            ),
        ),
        textAlign = TextAlign.Center,
        // One line always: in a language with its own digits the display face falls back to a
        // wider one, which must shrink rather than break the number in two.
        maxLines = 1,
        softWrap = false,
        modifier = Modifier.graphicsLayer {
            alpha = ((pop.value - 0.7f) / 0.3f).coerceIn(0f, 1f)
            scaleX = pop.value; scaleY = pop.value
        },
    )
}

private val heroStyle: TextStyle get() = Type.displayXl.copy(fontSize = 104.sp, lineHeight = 104.sp, letterSpacing = (-3).sp)

@Composable
private fun Overline(text: String, color: Color = Nur.gold) {
    Text(text.uppercase(), style = Type.overline.copy(color = color, letterSpacing = 2.sp), textAlign = TextAlign.Center)
}

@Composable
private fun Headline(text: String) {
    Text(text, style = Type.displayL.copy(fontSize = 38.sp, lineHeight = 42.sp, lineBreak = LineBreak.Heading), textAlign = TextAlign.Center)
}

@Composable
private fun Body(text: String) {
    Text(text, style = Type.bodyL.copy(lineBreak = LineBreak.Paragraph), textAlign = TextAlign.Center)
}

/** How it compares, in a glass pill with its direction. */
@Composable
private fun Compare(text: String, up: Boolean?) {
    Row(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(Color.White.copy(alpha = 0.08f))
            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(50))
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (up != null) {
            Icon(
                if (up) Icons.AutoMirrored.Rounded.TrendingUp else Icons.AutoMirrored.Rounded.TrendingDown, null,
                tint = if (up) Nur.success else Nur.textSecondary, modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = Type.label.copy(color = Nur.textPrimary), textAlign = TextAlign.Center)
    }
}

@Composable
private fun Centered(content: @Composable () -> Unit) {
    // Scrolls if a page can't fit (a small phone, a taller script) rather than squeezing its last row.
    Column(
        Modifier.fillMaxWidth().verticalScroll(androidx.compose.foundation.rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) { content() }
}

private fun letters(recap: PeriodRecap): List<String> =
    recap.days.indices.map { recap.start.plusDays(it.toLong()).dayOfWeek.getDisplayName(DateTextStyle.NARROW, Locale.getDefault()) }

// ——— The pages ———

/** Jumu'ah mubarak: the week as seven lights along the sun's arc, then the title. */
@Composable
private fun Cover(recap: PeriodRecap) = Centered {
    val t = drawn(200, 2_000)
    val measurer = rememberTextMeasurer()
    val letters = if (recap.kind == RecapKind.WEEK) letters(recap) else emptyList()
    // The lights: a week's days, a month's days, or a year's months (lit by how much was kept).
    val lights: List<Float> = when (recap.kind) {
        RecapKind.YEAR -> recap.buckets.map { it.rate }
        else -> recap.days.map { when (it) { Habit.Day.KEPT -> 1f; Habit.Day.GRACED -> 0.5f; else -> 0f } }
    }
    val sun by rememberInfiniteTransition(label = "sun").animateFloat(0f, 360f, infiniteRepeatable(tween(40_000, easing = LinearEasing)), label = "rays")
    Box(Modifier.fillMaxWidth().aspectRatio(1.35f), contentAlignment = Alignment.BottomCenter) {
        Canvas(Modifier.fillMaxSize()) {
            val cx = size.width / 2
            val cy = size.height * 0.92f
            val r = size.width * 0.42f
            // The sun, risen from below the arc, its rays turning slowly.
            val rise = (t * 1.4f).coerceAtMost(1f)
            val sunC = Offset(cx, cy - r * 0.38f * rise)
            drawCircle(Brush.radialGradient(listOf(Color(0xFFFFC58A).copy(alpha = 0.55f * rise), Color.Transparent), sunC, r * 0.75f), r * 0.75f, sunC)
            rotate(sun, sunC) {
                repeat(16) { i ->
                    val ang = i / 16f * 2 * PI.toFloat()
                    val a1 = r * 0.24f
                    val a2 = r * (if (i % 2 == 0) 0.40f else 0.33f)
                    drawLine(
                        Nur.gold.copy(alpha = 0.35f * rise),
                        Offset(sunC.x + cos(ang) * a1, sunC.y + sin(ang) * a1), Offset(sunC.x + cos(ang) * a2, sunC.y + sin(ang) * a2),
                        strokeWidth = 1.5.dp.toPx(), cap = StrokeCap.Round,
                    )
                }
            }
            drawCircle(Brush.verticalGradient(listOf(Color(0xFFFFE2B0), Color(0xFFFF9A62)), sunC.y - r * 0.18f, sunC.y + r * 0.18f), r * 0.18f * rise, sunC)
            // The horizon.
            drawLine(Color.White.copy(alpha = 0.14f), Offset(0f, cy), Offset(size.width, cy), 1.dp.toPx())
            // The arc, drawn as the week goes, and a light for each day on it.
            drawArc(
                Color.White.copy(alpha = 0.16f), 180f, 180f * t, false, Offset(cx - r, cy - r), Size(2 * r, 2 * r),
                style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 6.dp.toPx()))),
            )
            val n = lights.size
            val big = when { n <= 7 -> 13.dp.toPx(); n <= 12 -> 10.dp.toPx(); else -> 5.dp.toPx() }
            lights.forEachIndexed { i, lit ->
                val k = (t * (n + 2f) - i - 1f).coerceIn(0f, 1f)
                if (k <= 0f) return@forEachIndexed
                val ang = PI.toFloat() * (1f - i / (n - 1f).coerceAtLeast(1f))
                val c = Offset(cx + cos(ang) * r, cy - sin(ang) * r)
                val dot = big * (0.6f + 0.4f * k)
                when {
                    lit >= 0.99f || (recap.kind == RecapKind.YEAR && lit > 0f) -> {
                        val a = if (recap.kind == RecapKind.YEAR) 0.35f + 0.65f * lit else 1f
                        val ramadan = recap.kind == RecapKind.YEAR && recap.buckets.getOrNull(i)?.ramadan == true
                        val tint = if (ramadan) Color(0xFF2FD3A0) else Nur.gold
                        drawCircle(tint.copy(alpha = 0.35f * k * a), dot * 2f, c)
                        drawCircle(Brush.radialGradient(listOf(Color(0xFFFFF1CF), tint), c, dot), dot, c, alpha = k * a)
                    }
                    lit > 0f -> drawCircle(Nur.gold.copy(alpha = 0.9f * k), dot, c, style = Stroke(1.5.dp.toPx()))
                    else -> drawCircle(Color.White.copy(alpha = 0.18f * k), dot * 0.7f, c)
                }
                letters.getOrNull(i)?.let {
                    val label = measurer.measure(it, Type.caption.copy(color = Nur.textTertiary.copy(alpha = 0.48f * k)))
                    drawText(label, topLeft = Offset(c.x - label.size.width / 2f, c.y + dot + 6.dp.toPx()))
                }
            }
        }
    }
    Spacer(Modifier.height(Space.xl))
    Rise(900) {
        Overline(
            when {
                recap.kind == RecapKind.WEEK -> stringResource(R.string.recap_cover_overline)
                recap.ramadan -> stringResource(R.string.recap_cover_overline_eid)
                recap.kind == RecapKind.MONTH -> stringResource(R.string.recap_cover_overline_month, monthName(recap.hijriMonth), recap.hijriYear)
                else -> stringResource(R.string.recap_cover_overline_year, recap.hijriYear)
            },
        )
    }
    Spacer(Modifier.height(Space.m))
    Rise(1_050) {
        Text(
            title(recap),
            style = Type.displayXl.copy(fontSize = 52.sp, lineHeight = 54.sp, letterSpacing = (-1.4).sp),
            textAlign = TextAlign.Center,
        )
    }
    Spacer(Modifier.height(Space.m))
    Rise(1_250) { Body(range(recap, appLocale())) }
}

/** Days kept: a ring of seven for a week, the month as a calendar, a year as its twelve months. */
@Composable
private fun Days(recap: PeriodRecap) = Centered {
    Rise(0) { Overline(stringResource(R.string.recap_days_overline)) }
    Spacer(Modifier.height(Space.xl))
    val t = drawn(250, 1_600)
    if (recap.kind == RecapKind.WEEK) {
        Box(Modifier.size(280.dp), contentAlignment = Alignment.Center) {
            DaysRing(recap, t, Modifier.fillMaxSize(), labels = true)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Count(recap.kept, 350, heroStyle)
                Text(stringResource(R.string.recap_of_n, recap.length), style = Type.titleM.copy(color = Nur.textSecondary))
            }
        }
    } else {
        Row(verticalAlignment = Alignment.Bottom) {
            Count(recap.kept, 200, heroStyle)
            Text(" " + stringResource(R.string.recap_of_n, recap.length), style = Type.titleL.copy(color = Nur.textSecondary), modifier = Modifier.padding(bottom = 16.dp))
        }
        Spacer(Modifier.height(Space.l))
        if (recap.kind == RecapKind.MONTH) MonthGrid(recap, t) else YearColumns(recap, t)
    }
    Spacer(Modifier.height(Space.xl))
    Rise(1_300) { Headline(stringResource(R.string.recap_days_unit_title)) }
    Spacer(Modifier.height(Space.l))
    Rise(1_550) { KeptCompare(recap) }
}

/** Against the stretch before: more, fewer, the same, or every day. */
@Composable
private fun KeptCompare(recap: PeriodRecap) {
    val last = recap.lastKept
    val word = period(recap)
    when {
        recap.kept == recap.length -> Compare(stringResource(R.string.recap_days_all), up = null)
        last == null -> Compare(stringResource(R.string.recap_first, word), up = null)
        recap.kept > last -> Compare(pluralStringResource(R.plurals.recap_more, recap.kept - last, recap.kept - last, word), up = true)
        recap.kept < last -> Compare(pluralStringResource(R.plurals.recap_fewer, last - recap.kept, last - recap.kept, word), up = false)
        else -> Compare(stringResource(R.string.recap_same, word), up = null)
    }
}

/** A week's seven days as a ring of segments, lit in turn by [t]. */
@Composable
internal fun DaysRing(recap: PeriodRecap, t: Float, modifier: Modifier, labels: Boolean, stroke: Dp = 20.dp) {
    val measurer = rememberTextMeasurer()
    val letters = letters(recap)
    Canvas(modifier) {
        val sw = stroke.toPx()
        val r = size.minDimension / 2 - sw - (if (labels) 16.dp.toPx() else 2.dp.toPx())
        val c = center
        val n = recap.days.size
        val seg = 360f / n
        // Wide enough that the round ends of two lit days don't meet.
        val gap = 17f * 7 / n
        val box = Size(2 * r, 2 * r)
        val tl = Offset(c.x - r, c.y - r)
        recap.days.forEachIndexed { i, day ->
            val start = -90f + i * seg + gap / 2
            val sweep = seg - gap
            val k = (t * (n + 1f) - i).coerceIn(0f, 1f)
            drawArc(Color.White.copy(alpha = 0.07f), start, sweep, false, tl, box, style = Stroke(sw, cap = StrokeCap.Round))
            when (day) {
                Habit.Day.KEPT -> {
                    drawArc(Nur.gold.copy(alpha = 0.18f * k), start, sweep * k, false, tl, box, style = Stroke(sw * 2f, cap = StrokeCap.Round))
                    drawArc(
                        Brush.sweepGradient(listOf(Color(0xFFFFE7B8), Nur.gold, Color(0xFFE8A85C), Color(0xFFFFE7B8)), c),
                        start, sweep * k, false, tl, box, style = Stroke(sw, cap = StrokeCap.Round),
                    )
                }
                Habit.Day.GRACED -> drawArc(Nur.gold.copy(alpha = 0.7f * k), start, sweep, false, tl, box, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
                else -> Unit
            }
            if (labels) {
                val mid = Math.toRadians((start + sweep / 2).toDouble())
                val lr = r + sw / 2 + 14.dp.toPx()
                val label = measurer.measure(letters[i], Type.caption.copy(color = if (day == Habit.Day.KEPT) Nur.textSecondary else Nur.textTertiary))
                drawText(label, topLeft = Offset(c.x + cos(mid).toFloat() * lr - label.size.width / 2f, c.y + sin(mid).toFloat() * lr - label.size.height / 2f))
            }
        }
    }
}

/** A month as a calendar: a row for each week, a cell for each day, lit in turn. */
@Composable
internal fun MonthGrid(recap: PeriodRecap, t: Float, cell: Dp = 34.dp) {
    val rows = recap.days.chunked(7)
    // Small (a glimpse) it's only the colours: no numbers, and a gap and corner to its size.
    val numbered = cell >= 22.dp
    val gap = if (numbered) 7.dp else cell * 0.28f
    Column(verticalArrangement = Arrangement.spacedBy(gap)) {
        rows.forEachIndexed { row, week ->
            Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                week.forEachIndexed { col, day ->
                    val i = row * 7 + col
                    val k = (t * (recap.length + 4f) - i).coerceIn(0f, 1f)
                    Box(
                        Modifier
                            .size(cell)
                            .graphicsLayer { val sc = 0.6f + 0.4f * k; scaleX = sc; scaleY = sc; alpha = 0.3f + 0.7f * k }
                            .clip(RoundedCornerShape(cell * 0.3f))
                            .background(
                                when (day) {
                                    Habit.Day.KEPT -> Brush.linearGradient(listOf(Color(0xFFFFE7B8), Nur.gold))
                                    Habit.Day.GRACED -> Brush.linearGradient(listOf(Nur.gold.copy(alpha = 0.28f), Nur.gold.copy(alpha = 0.18f)))
                                    else -> Brush.linearGradient(listOf(Color.White.copy(alpha = 0.07f), Color.White.copy(alpha = 0.05f)))
                                },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (numbered) Text(
                            "${i + 1}",
                            style = Type.caption.copy(
                                fontSize = 11.sp,
                                color = if (day == Habit.Day.KEPT) Color(0xFF3A2A10) else Nur.textTertiary,
                                fontWeight = FontWeight.SemiBold,
                            ),
                        )
                    }
                }
            }
        }
    }
}

/** A year as its months: a column for each, as tall as the share of its days kept; Ramadan in green. */
@Composable
internal fun YearColumns(recap: PeriodRecap, t: Float, height: Dp = 170.dp) {
    val measurer = rememberTextMeasurer()
    val locale = appLocale()
    Canvas(Modifier.fillMaxWidth().height(height)) {
        val labelH = 20.dp.toPx()
        val h = size.height - labelH
        val n = recap.buckets.size.coerceAtLeast(1)
        val col = size.width / n
        val w = col * 0.58f
        recap.buckets.forEachIndexed { i, b ->
            val k = (t * (n + 2f) - i).coerceIn(0f, 1f)
            val x = col * i + (col - w) / 2
            val bh = max(4.dp.toPx(), h * b.rate * k)
            drawRoundRect(Color.White.copy(alpha = 0.06f), Offset(x, 0f), Size(w, h), CornerRadius(w / 2))
            val tint = if (b.ramadan) listOf(Color(0xFFB8FFE4), Color(0xFF2FD3A0)) else listOf(Color(0xFFFFE7B8), Nur.gold)
            drawRoundRect(Brush.verticalGradient(tint, h - bh, h), Offset(x, h - bh), Size(w, bh), CornerRadius(w / 2))
            val l = measurer.measure(digits(b.label, locale), Type.caption.copy(fontSize = 10.sp, color = if (b.ramadan) Color(0xFF7DEBC6) else Nur.textTertiary))
            drawText(l, topLeft = Offset(x + w / 2 - l.size.width / 2f, size.height - l.size.height.toFloat()))
        }
    }
}

/** Over time (a month or a year): how steady each part was, as a line rising or falling. */
@Composable
private fun Trend(recap: PeriodRecap) = Centered {
    val parts = recap.buckets.filter { it.length > 0 }
    val first = parts.first()
    val last = parts.last()
    val change = last.rate - first.rate
    Rise(0) { Overline(stringResource(R.string.recap_trend_overline), color = Color(0xFF9EDCF7)) }
    Spacer(Modifier.height(Space.m))
    Rise(120) {
        Headline(
            stringResource(
                when {
                    change >= 0.1f -> R.string.recap_trend_up
                    change <= -0.1f -> R.string.recap_trend_down
                    else -> R.string.recap_trend_steady
                },
            ),
        )
    }
    Spacer(Modifier.height(Space.xxl))
    val t = drawn(400, 1_800)
    val measurer = rememberTextMeasurer()
    val labels = parts.map { b ->
        if (recap.kind == RecapKind.MONTH) stringResource(R.string.recap_trend_week_label, b.label) else "${b.label}"
    }
    Canvas(Modifier.fillMaxWidth().height(200.dp)) {
        val labelH = 24.dp.toPx()
        val top = 14.dp.toPx()
        val h = size.height - labelH - top
        val pad = 14.dp.toPx()
        val w = size.width - pad * 2
        val step = if (parts.size > 1) w / (parts.size - 1) else 0f
        // A faint guide at full and half.
        listOf(0f, 0.5f, 1f).forEach { g ->
            val y = top + h * (1 - g)
            drawLine(Color.White.copy(alpha = 0.06f), Offset(pad, y), Offset(pad + w, y), 1.dp.toPx())
        }
        val points = parts.mapIndexed { i, b -> Offset(pad + step * i, top + h * (1 - b.rate)) }
        val upTo = t * (points.size - 1)
        val path = androidx.compose.ui.graphics.Path()
        val area = androidx.compose.ui.graphics.Path()
        points.forEachIndexed { i, p ->
            if (i > upTo + 1) return@forEachIndexed
            val q = if (i <= upTo) p else {
                val a = points[i - 1]
                val f = upTo - (i - 1)
                Offset(a.x + (p.x - a.x) * f, a.y + (p.y - a.y) * f)
            }
            if (i == 0) { path.moveTo(q.x, q.y); area.moveTo(q.x, top + h); area.lineTo(q.x, q.y) } else { path.lineTo(q.x, q.y); area.lineTo(q.x, q.y) }
            if (i == points.lastIndex || i + 1 > upTo + 1) { area.lineTo(q.x, top + h); area.close() }
        }
        drawPath(area, Brush.verticalGradient(listOf(Color(0xFF5EC8F2).copy(alpha = 0.35f), Color.Transparent), top, top + h))
        drawPath(path, Brush.horizontalGradient(listOf(Color(0xFF5EC8F2), Nur.gold)), style = Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
        points.forEachIndexed { i, p ->
            if (i > upTo + 0.01f) return@forEachIndexed
            val ramadan = parts[i].ramadan
            drawCircle(if (ramadan) Color(0xFF2FD3A0) else Color.White, 5.dp.toPx(), p)
            drawCircle(Color(0xFF07111C), 2.dp.toPx(), p)
            val l = measurer.measure(labels[i], Type.caption.copy(fontSize = 10.sp, color = if (ramadan) Color(0xFF7DEBC6) else Nur.textTertiary))
            drawText(l, topLeft = Offset(p.x - l.size.width / 2f, size.height - l.size.height.toFloat()))
        }
    }
    Spacer(Modifier.height(Space.xl))
    Rise(1_500) {
        Compare(
            if (recap.kind == RecapKind.MONTH) {
                stringResource(R.string.recap_trend_from_week, (first.rate * 7).roundToInt(), (last.rate * 7).roundToInt())
            } else {
                stringResource(R.string.recap_trend_from_percent, (first.rate * 100).roundToInt(), (last.rate * 100).roundToInt())
            },
            up = when { change >= 0.1f -> true; change <= -0.1f -> false; else -> null },
        )
    }
    if (recap.longest > 0) {
        Spacer(Modifier.height(Space.m))
        Rise(1_750) { Body(pluralStringResource(R.plurals.recap_longest, recap.longest, recap.longest)) }
    }
}

/** Adhkaar read: a tasbih of 33, lit bead by bead as far as the week's sets reach. */
@Composable
private fun Adhkaar(recap: PeriodRecap) = Centered {
    Rise(0) { Overline(stringResource(R.string.recap_adhkaar_overline), color = Color(0xFF7DEBC6)) }
    Spacer(Modifier.height(Space.xl))
    val t = drawn(250, 1_800)
    val lit = if (recap.sessions == 0) 0 else (33 * recap.sessions / 14f).roundToInt().coerceIn(1, 33)
    Box(Modifier.size(280.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val r = size.minDimension / 2 - 16.dp.toPx()
            val bead = 7.5.dp.toPx()
            drawCircle(Color.White.copy(alpha = 0.08f), r, center, style = Stroke(1.dp.toPx()))
            repeat(33) { i ->
                val ang = -PI.toFloat() / 2 + (i + 0.5f) / 33f * 2 * PI.toFloat()
                val c = Offset(center.x + cos(ang) * r, center.y + sin(ang) * r)
                val on = i < lit && t * 33f * 1.15f > i
                if (on) {
                    drawCircle(Color(0xFF2FD3A0).copy(alpha = 0.22f), bead * 1.9f, c)
                    drawCircle(
                        Brush.radialGradient(listOf(Color(0xFFE9FFF6), Color(0xFF2FD3A0), Color(0xFF138A69)), c + Offset(-bead * 0.3f, -bead * 0.3f), bead * 1.4f),
                        bead, c,
                    )
                } else {
                    drawCircle(Color.White.copy(alpha = 0.10f), bead, c)
                }
            }
            drawCircle(Nur.gold, bead * 0.55f, Offset(center.x, center.y - r))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Count(recap.adhkaar, 300, heroStyle.copy(fontSize = 88.sp, lineHeight = 88.sp), color = Nur.textPrimary)
            Text(pluralStringResource(R.plurals.recap_adhkaar_unit, recap.adhkaar), style = Type.titleM.copy(color = Color(0xFF7DEBC6)))
        }
    }
    Spacer(Modifier.height(Space.xl))
    Rise(1_200) {
        Row(horizontalArrangement = Arrangement.spacedBy(Space.m)) {
            SetChip(Icons.Rounded.WbSunny, pluralStringResource(R.plurals.recap_mornings_n, recap.morning, recap.morning), Color(0xFFFFB36B))
            SetChip(Icons.Rounded.Bedtime, pluralStringResource(R.plurals.recap_evenings_n, recap.evening, recap.evening), Color(0xFF8FB1FF))
        }
    }
    if (recap.minutes > 0) {
        Spacer(Modifier.height(Space.l))
        Rise(1_450) { Body(pluralStringResource(R.plurals.recap_minutes, recap.minutes, recap.minutes)) }
    }
}

@Composable
private fun SetChip(icon: ImageVector, text: String, tint: Color) {
    Row(
        Modifier.height(44.dp).glass(RoundedCornerShape(50), level = 2).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(text, style = Type.label)
    }
}

/** The Qur'an: pages each day as columns rising, the number above, the goal beneath. */
@Composable
private fun Quran(recap: PeriodRecap) = Centered {
    Rise(0) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.AutoMirrored.Rounded.MenuBook, null, tint = Nur.gold, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Overline(stringResource(R.string.recap_quran_overline))
        }
    }
    Spacer(Modifier.height(Space.l))
    Count(recap.pages, 200, heroStyle)
    Text(pluralStringResource(R.plurals.recap_quran_unit, recap.pages), style = Type.titleM.copy(color = Nur.textSecondary))
    Spacer(Modifier.height(Space.xl))
    val t = drawn(500, 1_400)
    val measurer = rememberTextMeasurer()
    val locale = appLocale()
    // A column a day for a week or a month; a column a month for a year.
    val columns: List<Int> = if (recap.kind == RecapKind.YEAR) recap.buckets.map { it.pages } else recap.pagesByDay
    val goalLine = recap.goal?.daily?.takeIf { recap.kind != RecapKind.YEAR }
    val top = max(columns.maxOrNull() ?: 0, goalLine ?: 0).coerceAtLeast(1)
    val letters = when (recap.kind) {
        RecapKind.WEEK -> letters(recap)
        RecapKind.YEAR -> recap.buckets.map { digits(it.label, locale) }
        RecapKind.MONTH -> columns.indices.map { if (it % 7 == 0) digits(it + 1, locale) else "" }
    }
    Canvas(Modifier.fillMaxWidth().height(170.dp)) {
        val labelH = 22.dp.toPx()
        val numberH = 20.dp.toPx()
        val h = size.height - labelH - numberH
        val col = size.width / columns.size
        val w = col * (if (columns.size > 12) 0.6f else 0.46f)
        columns.forEachIndexed { i, n ->
            val k = (t * (columns.size + 2f) - i).coerceIn(0f, 1f)
            val x = col * i + (col - w) / 2
            val bh = if (n == 0) 4.dp.toPx() else max(8.dp.toPx(), h * n / top) * k
            val y = numberH + h - bh
            drawRoundRect(Color.White.copy(alpha = 0.06f), Offset(x, numberH), Size(w, h), CornerRadius(w / 2))
            if (n == 0) {
                drawRoundRect(Color.White.copy(alpha = 0.16f), Offset(x, y), Size(w, bh), CornerRadius(w / 2))
            } else {
                drawRoundRect(
                    Brush.verticalGradient(listOf(Color(0xFFFFE7B8), Nur.gold, Color(0xFFB9853F)), y, y + bh),
                    Offset(x, y), Size(w, bh), CornerRadius(w / 2),
                )
            }
            if (n > 0 && k > 0.6f && columns.size <= 12) {
                val num = measurer.measure(digits(n, locale), Type.caption.copy(color = Nur.textPrimary, fontWeight = FontWeight.SemiBold))
                drawText(num, topLeft = Offset(x + w / 2 - num.size.width / 2f, y - num.size.height - 3.dp.toPx()))
            }
            if (letters[i].isNotEmpty()) {
                val l = measurer.measure(letters[i], Type.caption.copy(color = Nur.textTertiary))
                drawText(l, topLeft = Offset(x + w / 2 - l.size.width / 2f, size.height - l.size.height.toFloat()))
            }
        }
        // A daily goal as a line across: the columns that reach it met it.
        goalLine?.let { g ->
            val y = numberH + h - h * g / top
            drawLine(
                Nur.gold.copy(alpha = 0.7f * t), Offset(0f, y), Offset(size.width * t, y), 1.5.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 5.dp.toPx())),
            )
        }
    }
    Spacer(Modifier.height(Space.xl))
    Rise(1_300) {
        val goal = recap.goal
        when {
            goal?.daily != null -> GoalLine(
                pluralStringResource(R.plurals.recap_goal_daily, goal.daily, goal.daily),
                stringResource(R.string.recap_goal_met, goal.metDays, recap.length),
                goal.metDays / recap.length.toFloat(),
            )
            goal != null -> GoalLine(
                stringResource(if (goal.complete) R.string.recap_goal_done else R.string.recap_goal_overline),
                stringResource(R.string.recap_goal_progress, goal.fromPercent, goal.toPercent),
                goal.toPercent / 100f, from = goal.fromPercent / 100f,
            )
            else -> {
                val diff = recap.pages - recap.lastPages
                when {
                    recap.pages == 0 -> Compare(stringResource(R.string.recap_quran_none), up = null)
                    diff > 0 -> Compare(pluralStringResource(R.plurals.recap_more, diff, diff, period(recap)), up = true)
                    diff < 0 -> Compare(pluralStringResource(R.plurals.recap_quran_fewer, -diff, -diff, period(recap)), up = false)
                    else -> Compare(stringResource(R.string.recap_quran_same, period(recap)), up = null)
                }
            }
        }
    }
    // Al-Kahf on Friday: told when it was read, never as a count of Fridays missed.
    if (recap.kahfRead > 0) {
        Spacer(Modifier.height(Space.m))
        Rise(1_500) { KahfLine(recap) }
    }
}

/** Al-Kahf on the Fridays: a light for each (a week has one, a month four or five); a year in words. */
@Composable
private fun KahfLine(recap: PeriodRecap) {
    // Built as the goal line is (a column in the glass, the row inside it), so its words get the
    // same room in every script.
    Column(Modifier.fillMaxWidth().glass(RoundedCornerShape(22.dp), level = 2).padding(horizontal = Space.l, vertical = 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.recap_kahf_title), style = Type.label, modifier = Modifier.weight(1f))
            if (recap.kind == RecapKind.WEEK || recap.kahf.size > 6) {
                Text(
                    if (recap.kind == RecapKind.WEEK) stringResource(R.string.recap_kahf_read)
                    else stringResource(R.string.recap_kahf_of, recap.kahfRead, recap.kahf.size),
                    style = Type.label.copy(color = Nur.gold),
                )
            } else {
                val t = drawn(1_700, 900)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    recap.kahf.forEachIndexed { i, read ->
                        val k = (t * recap.kahf.size - i).coerceIn(0f, 1f)
                        Box(
                            Modifier.size(10.dp).clip(CircleShape)
                                .background(if (read) Nur.gold.copy(alpha = 0.25f + 0.75f * k) else Color.White.copy(alpha = 0.14f)),
                        )
                    }
                }
            }
        }
    }
}

/** A goal: what it is, how it went, and a bar (what this week added, brighter). */
@Composable
private fun GoalLine(title: String, detail: String, to: Float, from: Float = 0f) {
    val t = drawn(1_500, 1_200)
    Column(Modifier.fillMaxWidth().glass(RoundedCornerShape(22.dp), level = 2).padding(horizontal = Space.l, vertical = 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = Type.label, modifier = Modifier.weight(1f))
            Text(detail, style = Type.label.copy(color = Nur.gold))
        }
        Spacer(Modifier.height(10.dp))
        Canvas(Modifier.fillMaxWidth().height(8.dp)) {
            val cr = CornerRadius(size.height / 2)
            drawRoundRect(Color.White.copy(alpha = 0.10f), cornerRadius = cr)
            drawRoundRect(Nur.gold.copy(alpha = 0.35f), size = Size(size.width * from, size.height), cornerRadius = cr)
            val end = from + (to - from) * t
            drawRoundRect(Nur.gold, size = Size(size.width * end.coerceIn(0f, 1f), size.height), cornerRadius = cr)
        }
    }
}

/** Your time: a day's dial, the morning's sun and the evening's moon where you usually read. */
@Composable
private fun Times(recap: PeriodRecap) = Centered {
    Rise(0) { Overline(stringResource(R.string.recap_time_overline)) }
    Spacer(Modifier.height(Space.m))
    Rise(120) { Headline(stringResource(R.string.recap_time_title)) }
    Spacer(Modifier.height(Space.xl))
    val t = drawn(400, 1_600)
    val measurer = rememberTextMeasurer()
    Box(Modifier.size(250.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val r = size.minDimension / 2 - 24.dp.toPx()
            fun at(minute: Int, rr: Float = r): Offset {
                // Noon at the top, as the sun is: mornings on the left, evenings on the right.
                val ang = minute / 1440f * 2 * PI.toFloat() + PI.toFloat() / 2
                return Offset(center.x + cos(ang) * rr, center.y + sin(ang) * rr)
            }
            drawCircle(Color.White.copy(alpha = 0.05f), r + 14.dp.toPx(), center)
            drawCircle(Color.White.copy(alpha = 0.10f), r, center, style = Stroke(1.dp.toPx()))
            repeat(24) { h ->
                val major = h % 6 == 0
                drawLine(
                    Color.White.copy(alpha = if (major) 0.4f else 0.15f),
                    at(h * 60, r - (if (major) 10 else 5).dp.toPx()), at(h * 60, r), (if (major) 2 else 1).dp.toPx(), StrokeCap.Round,
                )
            }
            listOf("00" to 0, "06" to 360, "12" to 720, "18" to 1080).forEach { (s, m) ->
                val l = measurer.measure(s, Type.caption.copy(color = Nur.textTertiary, fontSize = 10.sp))
                val p = at(m, r - 22.dp.toPx())
                drawText(l, topLeft = Offset(p.x - l.size.width / 2f, p.y - l.size.height / 2f))
            }
            val m = recap.usualMorning
            val e = recap.usualEvening
            // The day between them, drawn from the morning round to the evening.
            if (m != null && e != null && e > m) {
                drawArc(
                    Brush.sweepGradient(listOf(Color(0xFFFFB36B), Color(0xFFFF9A62), Color(0xFF8FB1FF), Color(0xFFFFB36B)), center),
                    m / 1440f * 360f + 90f, (e - m) / 1440f * 360f * t, false,
                    Offset(center.x - r, center.y - r), Size(2 * r, 2 * r), style = Stroke(6.dp.toPx(), cap = StrokeCap.Round),
                )
            }
            m?.let {
                val p = at(it)
                drawCircle(Color(0xFFFFB36B).copy(alpha = 0.3f * t), 18.dp.toPx(), p)
                drawCircle(Color(0xFFFFD49A), 9.dp.toPx() * t, p)
            }
            e?.let {
                val p = at(it)
                drawCircle(Color(0xFF8FB1FF).copy(alpha = 0.3f * t), 18.dp.toPx(), p)
                drawCircle(Color(0xFFDCE6FF), 9.dp.toPx() * t, p)
                drawCircle(Color(0xFF1E1236), 7.dp.toPx() * t, p + Offset(4.dp.toPx(), -3.dp.toPx()))
            }
        }
    }
    Spacer(Modifier.height(Space.xl))
    Rise(1_200) {
        Row(horizontalArrangement = Arrangement.spacedBy(Space.xl)) {
            recap.usualMorning?.let { TimeLabel(Icons.Rounded.WbSunny, stringResource(R.string.recap_mornings), it, Color(0xFFFFB36B)) }
            recap.usualEvening?.let { TimeLabel(Icons.Rounded.Bedtime, stringResource(R.string.recap_evenings), it, Color(0xFF8FB1FF)) }
        }
    }
    Spacer(Modifier.height(Space.l))
    Rise(1_450) { Body(stringResource(R.string.recap_time_text)) }
}

@Composable
private fun TimeLabel(icon: ImageVector, label: String, minute: Int, tint: Color) {
    val clock = LocalTime.of(minute / 60, minute % 60).format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT))
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = tint, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(6.dp))
            Text(label, style = Type.caption.copy(color = Nur.textSecondary))
        }
        Text(clock, style = Type.displayM.copy(fontSize = 34.sp))
    }
}

/** Beyond the set: the full days, the moments read, the rest read after a set. */
@Composable
private fun Beyond(recap: PeriodRecap) = Centered {
    Rise(0) { Overline(stringResource(R.string.recap_beyond_overline), color = Color(0xFFD9C4FF)) }
    Spacer(Modifier.height(Space.m))
    Rise(120) { Headline(stringResource(R.string.recap_beyond_title)) }
    Spacer(Modifier.height(Space.xxl))
    val rows = listOfNotNull(
        recap.fullDays.takeIf { it > 0 }?.let { Triple(it, R.string.recap_beyond_full, R.string.recap_beyond_full_sub) },
        recap.collections.takeIf { it > 0 }?.let { Triple(it, R.string.recap_beyond_moments, R.string.recap_beyond_moments_sub) },
        recap.extras.takeIf { it > 0 }?.let { Triple(it, R.string.recap_beyond_extras, R.string.recap_beyond_extras_sub) },
    )
    Column(verticalArrangement = Arrangement.spacedBy(Space.m)) {
        rows.forEachIndexed { i, (n, title, sub) ->
            Rise(400 + i * 220, from = 40.dp) {
                Row(
                    Modifier.fillMaxWidth().glass(RoundedCornerShape(24.dp), level = 2).padding(Space.l),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.width(84.dp), contentAlignment = Alignment.Center) {
                        Count(n, 550 + i * 220, Type.displayXl.copy(fontSize = 50.sp, lineHeight = 50.sp), color = Color(0xFFD9C4FF))
                    }
                    Spacer(Modifier.width(Space.m))
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(title), style = Type.titleM)
                        Spacer(Modifier.height(2.dp))
                        Text(stringResource(sub), style = Type.caption.copy(color = Nur.textSecondary))
                    }
                }
            }
        }
    }
}

/** The one that asked the most: its words arrive one by one, in a halo. */
@Composable
private fun Held(dhikr: SessionDhikr, times: Int) = Centered {
    Rise(0) { Overline(stringResource(R.string.recap_held_overline), color = Color(0xFFBFD0FF)) }
    Spacer(Modifier.height(Space.xxl))
    val all = dhikr.arabic.trim().split(Regex("\\s+"))
    val words = all.take(9)
    val shown = drawn(300, 2_000)
    Box(contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(320.dp, 200.dp)) {
            drawOval(Brush.radialGradient(listOf(Color(0xFF8FB1FF).copy(alpha = 0.22f), Color.Transparent), center, size.width / 2))
        }
        if (dhikr.arabic.isNotBlank()) {
            Text(
                words.filterIndexed { i, _ -> shown * words.size >= i + 0.5f }.joinToString(" ") +
                    if (shown >= 1f && all.size > words.size) " …" else "",
                style = Type.arabicAccent.copy(fontSize = 30.sp, lineHeight = 1.9.em, textDirection = TextDirection.Rtl, color = Nur.textPrimary),
                textAlign = TextAlign.Center,
                maxLines = 3,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
    Spacer(Modifier.height(Space.l))
    Rise(1_600) { Text(dhikr.title, style = Type.titleL, textAlign = TextAlign.Center) }
    Spacer(Modifier.height(Space.xl))
    Rise(1_850) { Body(pluralStringResource(R.plurals.recap_held_text, times, times)) }
}

/** The streak: a flame that breathes, the number, and the road to the next milestone. */
@Composable
private fun Streak(recap: PeriodRecap) = Centered {
    val breathe by rememberInfiniteTransition(label = "flame").animateFloat(
        0.94f, 1.06f, infiniteRepeatable(tween(1_400), RepeatMode.Reverse), label = "breathe",
    )
    Rise(0) { Overline(stringResource(R.string.recap_streak_overline), color = Color(0xFFFFB38F)) }
    Spacer(Modifier.height(Space.s))
    Rise(150) {
        Box(contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(150.dp)) {
                drawCircle(Brush.radialGradient(listOf(Color(0xFFFF6A3D).copy(alpha = 0.45f), Color.Transparent)), size.minDimension / 2 * breathe)
            }
            Icon(
                Icons.Rounded.LocalFireDepartment, null, tint = Color(0xFFFFA15C),
                modifier = Modifier.size(88.dp).graphicsLayer { scaleX = breathe; scaleY = breathe },
            )
        }
    }
    Count(recap.streak, 400, heroStyle)
    Text(pluralStringResource(R.plurals.recap_streak_unit, recap.streak), style = Type.titleM.copy(color = Nur.textSecondary))
    Spacer(Modifier.height(Space.xxl))
    val next = recap.next
    if (recap.streak == 0 || next == null) {
        Rise(1_100) { Compare(stringResource(R.string.recap_streak_zero), up = null) }
    } else {
        val from = org.adhkaar.app.data.Recap.MILESTONES.lastOrNull { it <= recap.streak } ?: 0
        val t = drawn(1_000, 1_400)
        val measurer = rememberTextMeasurer()
        val locale = appLocale()
        Canvas(Modifier.fillMaxWidth().height(56.dp)) {
            val y = size.height * 0.4f
            val pad = 16.dp.toPx()
            val w = size.width - pad * 2
            drawLine(Color.White.copy(alpha = 0.12f), Offset(pad, y), Offset(pad + w, y), 6.dp.toPx(), StrokeCap.Round)
            val f = ((recap.streak - from).toFloat() / (next - from)).coerceIn(0f, 1f) * t
            drawLine(
                Brush.horizontalGradient(listOf(Color(0xFFFF6A3D), Color(0xFFFFB36B)), pad, pad + w),
                Offset(pad, y), Offset(pad + w * f, y), 6.dp.toPx(), StrokeCap.Round,
            )
            drawCircle(Nur.gold, 7.dp.toPx(), Offset(pad + w, y), style = Stroke(2.dp.toPx()))
            drawCircle(Color.White, 9.dp.toPx(), Offset(pad + w * f, y))
            drawCircle(Color(0xFFFF6A3D), 5.dp.toPx(), Offset(pad + w * f, y))
            listOf(from to pad, next to pad + w).forEach { (n, x) ->
                val l = measurer.measure(digits(n, locale), Type.caption.copy(color = if (n == next) Nur.gold else Nur.textTertiary, fontWeight = FontWeight.SemiBold))
                drawText(l, topLeft = Offset(x - l.size.width / 2f, y + 14.dp.toPx()))
            }
        }
        Spacer(Modifier.height(Space.s))
        Rise(1_700) { Body(pluralStringResource(R.plurals.recap_streak_next, next - recap.streak, next - recap.streak, next)) }
    }
    if (recap.kind != RecapKind.WEEK && recap.longest > 0) {
        Spacer(Modifier.height(Space.l))
        Rise(1_900) { Compare(pluralStringResource(R.plurals.recap_longest, recap.longest, recap.longest), up = null) }
    }
}

/** To carry into the week: the hadith, under its ornament, and the week to send. */
@Composable
private fun Close(onShare: () -> Unit, onDone: () -> Unit) = Centered {
    Rise(0) { Overline(stringResource(R.string.recap_close_overline)) }
    Spacer(Modifier.height(Space.xl))
    Rise(200) { GoldOrnament(rule = 60.dp, star = 14.dp) }
    Spacer(Modifier.height(Space.xl))
    Rise(400) {
        Text(
            stringResource(R.string.sky_hadith),
            style = TextStyle(
                fontFamily = InstrumentSerif, fontSize = 34.sp, lineHeight = 40.sp, color = Nur.textPrimary,
                lineBreak = LineBreak.Heading, textAlign = TextAlign.Center,
            ),
        )
    }
    Spacer(Modifier.height(Space.l))
    Rise(700) { Text(stringResource(R.string.sky_hadith_source), style = Type.caption.copy(color = Nur.gold), textAlign = TextAlign.Center) }
    Spacer(Modifier.height(Space.huge))
    Rise(950) {
        Column {
            PrimaryButton(stringResource(R.string.recap_share), Modifier.fillMaxWidth(), icon = Icons.Rounded.IosShare, onClick = onShare)
            Spacer(Modifier.height(Space.s))
            SecondaryButton(stringResource(R.string.recap_done), onClick = onDone)
        }
    }
}

// ——— The week as one picture ———

/**
 * The week to send, status-shaped (9:16), in the look of the other share cards: night lit warm
 * from the top edge, a glass badge, the ring of days kept as the hero, three numbers in a row,
 * then the hadith under a gold ornament and the app's name at the foot.
 */
@Composable
internal fun RecapShareCard(recap: PeriodRecap, modifier: Modifier = Modifier) {
    Box(
        modifier
            .aspectRatio(9f / 16f)
            .background(Brush.verticalGradient(listOf(Color(0xFF1C1640), Color(0xFF110F1B), Color(0xFF0B0A12)))),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            drawRect(Brush.radialGradient(listOf(Nur.gold.copy(alpha = 0.18f), Color.Transparent), Offset(size.width / 2, 0f), size.width * 0.9f))
            drawRect(Brush.radialGradient(listOf(Color(0xFF6A4CFF).copy(alpha = 0.22f), Color.Transparent), Offset(size.width, size.height), size.width))
        }
        Column(
            Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                Modifier.size(36.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.06f))
                    .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.22f), Color.White.copy(alpha = 0.06f))), CircleShape),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Rounded.AutoAwesome, null, tint = Nur.gold, modifier = Modifier.size(18.dp)) }
            Spacer(Modifier.height(12.dp))
            Text(title(recap), style = Type.caption.copy(color = Nur.textSecondary, fontWeight = FontWeight.SemiBold))
            Spacer(Modifier.height(2.dp))
            Text(range(recap, appLocale()), style = Type.caption.copy(color = Nur.gold))

            Column(Modifier.weight(1f).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                if (recap.kind == RecapKind.WEEK) {
                    Box(Modifier.size(190.dp), contentAlignment = Alignment.Center) {
                        DaysRing(recap, 1f, Modifier.fillMaxSize(), labels = false, stroke = 14.dp)
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(digits(recap.kept), style = Type.displayXl.copy(fontSize = 72.sp, lineHeight = 72.sp, color = Nur.gold, letterSpacing = (-2).sp))
                            Text(stringResource(R.string.recap_of_n, recap.length), style = Type.label.copy(color = Nur.textSecondary))
                        }
                    }
                } else {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(digits(recap.kept), style = Type.displayXl.copy(fontSize = 64.sp, lineHeight = 64.sp, color = Nur.gold, letterSpacing = (-2).sp))
                        Text(" " + stringResource(R.string.recap_of_n, recap.length), style = Type.label.copy(color = Nur.textSecondary), modifier = Modifier.padding(bottom = 10.dp))
                    }
                    Spacer(Modifier.height(12.dp))
                    if (recap.kind == RecapKind.MONTH) MonthGrid(recap, 1f, cell = 24.dp) else YearColumns(recap, 1f, height = 110.dp)
                }
                Spacer(Modifier.height(12.dp))
                Text(stringResource(R.string.recap_share_days, period(recap)), style = Type.titleM)
                Spacer(Modifier.height(28.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    val items = listOfNotNull(
                        recap.adhkaar.takeIf { it > 0 }?.let { it to pluralStringResource(R.plurals.recap_share_adhkaar, it) },
                        recap.pages.takeIf { it > 0 }?.let { it to pluralStringResource(R.plurals.recap_share_pages, it) },
                        recap.streak.takeIf { it > 0 }?.let { it to pluralStringResource(R.plurals.recap_share_streak, it) },
                    )
                    items.forEachIndexed { i, (n, label) ->
                        if (i > 0) Box(Modifier.width(1.dp).height(34.dp).background(Color.White.copy(alpha = 0.12f)))
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(digits(n), style = Type.displayM.copy(fontSize = 30.sp, lineHeight = 32.sp))
                            Text(label, style = Type.caption.copy(fontSize = 10.5.sp), textAlign = TextAlign.Center, maxLines = 1)
                        }
                    }
                }
            }

            GoldOrnament(rule = 52.dp, star = 12.dp)
            Spacer(Modifier.height(12.dp))
            Text(
                stringResource(R.string.sky_hadith),
                style = TextStyle(
                    fontFamily = InstrumentSerif, fontSize = 18.sp, lineHeight = 1.3.em, lineBreak = LineBreak.Heading,
                    color = Nur.textPrimary.copy(alpha = 0.88f), textAlign = TextAlign.Center,
                ),
            )
            Spacer(Modifier.height(6.dp))
            Text(stringResource(R.string.sky_hadith_source), style = Type.caption.copy(color = Nur.gold, fontWeight = FontWeight.SemiBold, fontSize = 11.sp))
            Spacer(Modifier.height(18.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                NurOrb(10.dp, float = false)
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.app_name), style = Type.caption.copy(color = Nur.textTertiary, fontSize = 10.sp))
            }
        }
    }
}

@Composable
private fun RecapShareSheet(recap: PeriodRecap, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val layer = rememberGraphicsLayer()
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.75f)).pointerInput(Unit) { detectTapGestures { onDismiss() } },
            contentAlignment = Alignment.Center,
        ) {
            Column(
                Modifier.padding(horizontal = Space.gutter).navigationBarsPadding().pointerInput(Unit) { detectTapGestures { } },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                RecapShareCard(
                    recap,
                    Modifier.fillMaxWidth(0.72f).drawWithContent {
                        layer.record { this@drawWithContent.drawContent() }
                        drawLayer(layer)
                    },
                )
                Spacer(Modifier.height(Space.l))
                Row(horizontalArrangement = Arrangement.spacedBy(Space.m)) {
                    SecondaryButton(stringResource(R.string.share_cancel), Modifier.weight(1f), onClick = onDismiss)
                    PrimaryButton(stringResource(R.string.share_action), Modifier.weight(1f), icon = Icons.Rounded.IosShare) {
                        scope.launch {
                            val bitmap = layer.toImageBitmap().asAndroidBitmap()
                            shareImage(
                                context, bitmap, "adhkaar-week-${recap.start}",
                                context.getString(R.string.recap_share_text, recap.kept, recap.adhkaar),
                                context.getString(R.string.recap_share_chooser),
                            )
                            onDismiss()
                        }
                    }
                }
            }
        }
    }
}

/** The dhikr a recap names, found among the morning and evening adhkaar. */
fun heldDhikr(context: android.content.Context, recap: PeriodRecap): SessionDhikr? = recap.held?.let { id ->
    org.adhkaar.app.data.SessionType.entries.asSequence()
        .flatMap { org.adhkaar.app.data.AdhkaarRepository.forSession(context, it).asSequence() }
        .firstOrNull { it.id == id }
}
