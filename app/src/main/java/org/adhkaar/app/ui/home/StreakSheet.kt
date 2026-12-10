package org.adhkaar.app.ui.home

import org.adhkaar.app.ui.components.digits
import org.adhkaar.app.ui.components.appLocale
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.adhkaar.app.R
import org.adhkaar.app.data.Habit
import org.adhkaar.app.data.MoonSighting
import org.adhkaar.app.data.SessionState
import org.adhkaar.app.data.SessionType
import org.adhkaar.app.data.SettingsStore
import org.adhkaar.app.data.Streaks
import org.adhkaar.app.data.quran.QuranStore
import org.adhkaar.app.ui.components.SecondaryButton
import org.adhkaar.app.ui.settings.GlassDialog
import org.adhkaar.app.ui.theme.Motion
import org.adhkaar.app.ui.theme.Nur
import org.adhkaar.app.ui.theme.Space
import org.adhkaar.app.ui.theme.Type
import java.time.LocalDate
import kotlin.random.Random

private fun nextMilestone(streak: Int): Int = org.adhkaar.app.data.Milestones.next(streak)

private fun previousMilestone(streak: Int): Int = org.adhkaar.app.data.Milestones.previous(streak)

/**
 * "Your sky", opened from the streak on Today. Each day kept is a star; a day a grace covered, a
 * fainter one. The moon grows with the days of this Hijri month that had Qur'an. Below: what
 * keeps today, the grace days held, and how far the next milestone is. No points: what grows is
 * the sky, and what it stands for.
 */
@Composable
fun StreakSheet(@Suppress("UNUSED_PARAMETER") history: Set<String>, today: LocalDate, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val habit = rememberHabit(today)
    val settings by SettingsStore.get(context).flow.collectAsState()
    val sessions by SessionState.get(context).historyFlow.collectAsState()
    val quran = remember { QuranStore.get(context) }
    val log by quran.log.collectAsState()
    val current = habit.streak
    val next = nextMilestone(current)
    val from = previousMilestone(current)
    val fill = remember { Animatable(0f) }
    LaunchedEffect(current) { fill.animateTo((current - from).toFloat() / (next - from), Motion.enter()) }

    // The moon: days of this Hijri month with some Qur'an, of thirty.
    val hijri = remember(today, settings) { MoonSighting.hijriFor(context, today, settings) }
    val monthStart = today.minusDays((hijri.day - 1).toLong())
    val quranDays = remember(log, monthStart, today) {
        generateSequence(monthStart) { it.plusDays(1) }.takeWhile { !it.isAfter(today) }.count { d -> log.any { e -> e.startsWith("$d|") } }
    }

    // In Ramadan the sky is Ramadan's: lanterns, a deeper night, and its days' stars in gold.
    val ramadanPreview = org.adhkaar.app.data.Ramadan.preview
    val ramadanDay = ramadanPreview?.day ?: hijri.day.takeIf { hijri.month == 9 }
    val ramadanDays = remember(habit, ramadanDay, settings) {
        if (ramadanDay == null) emptySet()
        else habit.days.keys.filter { d ->
            if (ramadanPreview != null) !d.isBefore(today.minusDays((ramadanPreview.day - 1).toLong()))
            else MoonSighting.hijriFor(context, d, settings).month == 9
        }.toSet()
    }

    GlassDialog(stringResource(R.string.streak_title), onDismiss, hero = { Sky(habit, quranDays / 30f, ramadanDay, ramadanDays) }) {

        // Two numbers, side by side.
        Row(horizontalArrangement = Arrangement.spacedBy(Space.m)) {
            Stat(
                Modifier.weight(1f), digits(quranDays), "/" + digits(30),
                stringResource(R.string.sky_stat_moon), stringResource(R.string.sky_stat_moon_sub),
            )
            Stat(
                Modifier.weight(1f), digits(habit.graces), "/" + digits(Habit.GRACE_MAX),
                stringResource(R.string.sky_stat_grace), stringResource(R.string.sky_stat_grace_sub, Habit.GRACE_EVERY),
            )
        }
        Spacer(Modifier.height(Space.m))

        // What keeps today: one part each, sharing the width.
        val parts = buildList {
            SessionType.entries.filter { settings.schedule(it).enabled }.forEach { type ->
                add(
                    (if (type == SessionType.MORNING) R.string.today_morning else R.string.today_evening) to
                        Streaks.isDone(sessions, today, type),
                )
            }
            if (quran.goalChosen) {
                val status = org.adhkaar.app.data.quran.GoalMath.status(quran.goal.value, log, today)
                add(R.string.insights_section_quran to (status.complete || status.share == 0 || status.todayLeft == 0))
            }
        }
        Tile {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.sky_today), style = Type.label, modifier = Modifier.weight(1f))
                Text(
                    stringResource(R.string.sky_today_done, parts.count { it.second }, parts.size),
                    style = Type.caption.copy(color = Nur.textSecondary),
                )
            }
            Spacer(Modifier.height(Space.m))
            Row(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                parts.forEach { (label, done) -> TodayPart(Modifier.weight(1f), stringResource(label), done) }
            }
        }
        Spacer(Modifier.height(Space.m))

        // The next milestone.
        Tile {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.sky_next, next), style = Type.label, modifier = Modifier.weight(1f))
                Text(
                    pluralStringResource(R.plurals.sky_to_go, next - current, next - current),
                    style = Type.caption.copy(color = Nur.gold),
                )
            }
            Spacer(Modifier.height(Space.m))
            Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.08f))) {
                Box(Modifier.fillMaxWidth(fill.value).fillMaxHeight().clip(RoundedCornerShape(50)).background(Nur.gold))
            }
        }
        Spacer(Modifier.height(Space.xl))

        Text(
            stringResource(if (ramadanDay != null) R.string.sky_hadith_ramadan else R.string.sky_hadith),
            style = Type.caption.copy(color = Nur.textSecondary, textAlign = TextAlign.Center),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(Space.xs))
        Text(
            stringResource(if (ramadanDay != null) R.string.sky_hadith_ramadan_source else R.string.sky_hadith_source),
            style = Type.caption.copy(color = Nur.gold, fontSize = 11.sp, textAlign = TextAlign.Center),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(Space.l))
        SecondaryButton(stringResource(R.string.streak_close), onClick = onDismiss)
    }
}

/** One number under the sky: the figure (its whole in a dimmer tone), what it counts, and a note. */
@Composable
private fun Stat(modifier: Modifier, value: String, of: String, label: String, note: String) {
    Tile(modifier) {
        Row {
            Text(value, style = Type.countdown.copy(fontSize = 24.sp, lineHeight = 28.sp, color = Nur.textPrimary), modifier = Modifier.alignByBaseline())
            Text(of, style = Type.caption.copy(color = Nur.textTertiary), modifier = Modifier.alignByBaseline().padding(start = 2.dp))
        }
        Spacer(Modifier.height(Space.xs))
        Text(label, style = Type.caption.copy(color = Nur.textPrimary), maxLines = 1)
        Text(note, style = Type.caption.copy(color = Nur.textTertiary, fontSize = 11.sp), maxLines = 1)
    }
}

/** The sheet's one surface: the numbers, today, and the milestone all sit on the same tile. */
@Composable
private fun Tile(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White.copy(alpha = 0.05f))
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) { content() }
}

@Composable
private fun TodayPart(modifier: Modifier, label: String, done: Boolean) {
    Row(
        modifier
            .clip(RoundedCornerShape(50))
            .background(if (done) Nur.gold.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.05f))
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(16.dp).clip(CircleShape).background(if (done) Nur.gold else Color.White.copy(alpha = 0.10f)),
            contentAlignment = Alignment.Center,
        ) {
            if (done) Icon(Icons.Rounded.Check, null, tint = Nur.ink, modifier = Modifier.size(12.dp))
        }
        Spacer(Modifier.width(6.dp))
        Text(label, style = Type.caption.copy(color = if (done) Nur.textPrimary else Nur.textSecondary), maxLines = 1)
    }
}

/**
 * The night: a star for each day of the streak (graced days fainter), coming out one after
 * another as the sheet opens and then breathing softly, the moon in its phase, and the streak.
 * Stars keep clear of the streak's figure and of the moon, so nothing sits on either.
 */
@Composable
private fun Sky(habit: Habit.Status, moon: Float, ramadanDay: Int? = null, ramadanDays: Set<LocalDate> = emptySet()) {
    // Each star: graced (fainter), and whether its day was in Ramadan (gold).
    val days = remember(habit, ramadanDays) {
        habit.days.entries.toList().takeLastWhile { it.value != Habit.Day.MISSED }.map { (it.value == Habit.Day.GRACED) to (it.key in ramadanDays) }
    }
    val ramadan = ramadanDay != null
    // A calm sky: past a few months, the oldest stars rest (the figure still counts them all).
    val shown = days.takeLast(90)
    val appear = remember { Animatable(0f) }
    LaunchedEffect(shown.size) { appear.animateTo(shown.size.toFloat(), tween((300 + shown.size * 20).coerceAtMost(1400), easing = Motion.emphasized)) }
    val breath by rememberInfiniteTransition(label = "sky").animateFloat(0f, 1f, infiniteRepeatable(tween(4000, easing = LinearEasing), RepeatMode.Restart), label = "breath")
    val moonFill = remember { Animatable(0f) }
    LaunchedEffect(moon) { moonFill.animateTo(moon.coerceIn(0f, 1f), tween(1200, delayMillis = 300, easing = Motion.emphasized)) }

    // The night runs to the sheet's edges and fades into its glass at the foot.
    Box(
        Modifier
            .fillMaxWidth()
            .height(232.dp)
            .background(
                if (ramadan) Brush.verticalGradient(
                    0f to Color(0xFF03101A), 0.55f to Color(0xFF0A2733), 0.82f to Color(0xFF103238).copy(alpha = 0.6f), 1f to Color.Transparent,
                ) else Brush.verticalGradient(
                    0f to Color(0xFF060918), 0.55f to Color(0xFF141A3C), 0.82f to Color(0xFF1A1940).copy(alpha = 0.6f), 1f to Color.Transparent,
                ),
            ),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val moonAt = Offset(size.width - 56.dp.toPx(), 58.dp.toPx())
            val moonR = 16.dp.toPx()
            // A faint backdrop of the night, not counted: the sky is never bare, and the day's
            // stars stand out against it.
            repeat(28) { i ->
                val r = Random(i * 104729 + 3)
                val x = size.width * (0.03f + 0.94f * r.nextFloat())
                val y = size.height * (0.04f + 0.80f * r.nextFloat())
                drawCircle(Color.White.copy(alpha = 0.10f + 0.10f * r.nextFloat()), (0.5f + 0.4f * r.nextFloat()).dp.toPx(), Offset(x, y))
            }
            shown.forEachIndexed { i, (graced, inRamadan) ->
                val lit = (appear.value - i).coerceIn(0f, 1f)
                if (lit <= 0f) return@forEachIndexed
                val r = Random(i * 7919 + 17)
                // Its own place, the same night every time; tried again if it lands on the figure or the moon.
                var x = 0f
                var y = 0f
                for (attempt in 0 until 12) {
                    x = size.width * (0.05f + 0.90f * r.nextFloat())
                    y = size.height * (0.06f + 0.74f * r.nextFloat())
                    val onTitle = x < size.width * 0.50f && y < size.height * 0.28f
                    val onFigure = x < size.width * 0.42f && y > size.height * 0.40f
                    val onMoon = (Offset(x, y) - moonAt).getDistance() < moonR * 2.4f
                    val onLanterns = ramadan && x > size.width * 0.52f && x < size.width * 0.76f && y < size.height * 0.40f
                    if (!onTitle && !onFigure && !onMoon && !onLanterns) break
                }
                val bright = r.nextFloat() < 0.18f
                val twinkle = 0.7f + 0.3f * kotlin.math.sin((breath + r.nextFloat()) * 2f * Math.PI.toFloat())
                val radius = (if (bright) 1.6f else 0.8f + 0.6f * r.nextFloat()).dp.toPx()
                // A day of Ramadan kept: a gold star with its own glow.
                val gold = inRamadan && !graced
                val size1 = if (gold) radius.coerceAtLeast(1.3.dp.toPx()) else radius
                if ((bright || gold) && !graced) drawCircle(
                    Brush.radialGradient(listOf((if (gold) Color(0xFFFFC870) else Color(0xFFFFE6A6)).copy(alpha = (if (gold) 0.26f else 0.16f) * lit * twinkle), Color.Transparent), Offset(x, y), size1 * 3.2f),
                    size1 * 3.2f, Offset(x, y),
                )
                val alpha = if (graced) 0.3f * lit else (if (bright || gold) 0.95f else 0.6f) * lit * twinkle
                drawCircle((if (gold) Color(0xFFFFD98A) else Color(0xFFFFF4DA)).copy(alpha = alpha), size1, Offset(x, y))
            }
            drawMoon(moonAt, moonR, moonFill.value)
            // Ramadan's lanterns, hung between the title and the moon, swaying a little.
            if (ramadan) listOf(Triple(0.58f, 14f, 0f), Triple(0.69f, 40f, 0.5f)).forEach { (fx, cord, phase) ->
                val anchor = Offset(size.width * fx, 0f)
                val swing = 2.5f * kotlin.math.sin(2f * Math.PI.toFloat() * (breath + phase))
                rotate(swing, anchor) { drawLantern(anchor, cord.dp.toPx(), if (phase == 0f) 0.72f else 0.86f) }
            }
        }
        Column(Modifier.align(Alignment.TopStart).padding(start = Space.gutter, top = Space.gutter)) {
            Text(stringResource(R.string.streak_title), style = Type.displayM.copy(color = Color.White))
            if (ramadanDay != null) Text(
                stringResource(R.string.sky_ramadan_day, digits(ramadanDay.coerceAtLeast(1))),
                style = Type.caption.copy(color = Color(0xFFFFD98A)),
            )
        }
        Column(Modifier.align(Alignment.BottomStart).padding(start = Space.gutter, bottom = 28.dp)) {
            Text(digits(habit.streak), style = Type.countdown.copy(fontSize = 44.sp, lineHeight = 46.sp, color = Color.White))
            Text(
                pluralStringResource(R.plurals.sky_days_kept, habit.streak),
                style = Type.caption.copy(color = Color.White.copy(alpha = 0.7f)),
                // The figure's glyphs sit a little in from their box; the label lines up with the ink.
                modifier = Modifier.padding(start = 3.dp),
            )
        }
    }
}

/** The moon at [fill] (0 new, 1 full), lit from the right with a curved terminator, as it waxes. */
private fun DrawScope.drawMoon(center: Offset, r: Float, fill: Float) {
    val dark = Color(0xFF1C2246)
    val light = Color(0xFFFFEDC2)
    if (fill > 0.01f) drawCircle(
        Brush.radialGradient(
            0f to light.copy(alpha = 0.12f * fill), 0.6f to light.copy(alpha = 0.04f * fill), 1f to Color.Transparent,
            center = center, radius = r * 2.4f,
        ),
        r * 2.4f, center,
    )
    drawCircle(dark, r, center)
    if (fill <= 0.01f) return
    val box = androidx.compose.ui.geometry.Rect(center, r)
    clipPath(Path().apply { addOval(box) }) {
        // The right half lit; then the terminator: a dark ellipse eating into it, or a lit one past half.
        drawArc(light, -90f, 180f, useCenter = true, topLeft = box.topLeft, size = box.size)
        val rx = r * kotlin.math.abs(1f - 2f * fill)
        drawOval(
            if (fill < 0.5f) dark else light,
            topLeft = Offset(center.x - rx, center.y - r), size = androidx.compose.ui.geometry.Size(rx * 2f, r * 2f),
        )
    }
    // A faint rim, so the unlit side still reads as a round moon.
    drawCircle(light.copy(alpha = 0.14f), r, center, style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))
}
