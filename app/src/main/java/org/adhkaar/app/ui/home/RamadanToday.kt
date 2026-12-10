package org.adhkaar.app.ui.home

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.adhkaar.app.R
import org.adhkaar.app.data.Ramadan
import org.adhkaar.app.data.SessionDhikr
import org.adhkaar.app.ui.components.PrimaryButton
import org.adhkaar.app.ui.components.SecondaryButton
import org.adhkaar.app.ui.components.formatCountdown
import org.adhkaar.app.ui.components.formatTime
import org.adhkaar.app.ui.components.pressable
import org.adhkaar.app.ui.settings.GlassDialog
import org.adhkaar.app.ui.share.GoldOrnament
import org.adhkaar.app.ui.share.ShareSheet
import org.adhkaar.app.ui.theme.Nur
import org.adhkaar.app.ui.theme.Radius
import org.adhkaar.app.ui.theme.Space
import org.adhkaar.app.ui.theme.Type
import java.time.Duration
import java.time.ZonedDateTime
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

/** What the card offers to read now. */
enum class RamadanDua(val id: String) { IFTAR("ramadan_iftar"), QADR("ramadan_laylat_al_qadr") }

/** The colour of the land and the mosque against the sky; the card's foot is the same ground. */
private val Ground = Color(0xFF0A0817)
private val Lamp = Color(0xFFFFC874)

/** The sky of each part of the fasting day, top to horizon. */
private fun skyOf(phase: Ramadan.Phase): List<Color> = when (phase) {
    Ramadan.Phase.SUHOOR -> listOf(Color(0xFF070A22), Color(0xFF141A48), Color(0xFF33276A))
    Ramadan.Phase.FASTING -> listOf(Color(0xFF1A2A62), Color(0xFF3D4290), Color(0xFF8A6AA6))
    Ramadan.Phase.IFTAR -> listOf(Color(0xFF221A4C), Color(0xFF6E3370), Color(0xFFE5824F))
    Ramadan.Phase.EVE, Ramadan.Phase.NIGHT -> listOf(Color(0xFF05071A), Color(0xFF0F1440), Color(0xFF241B55))
}

private val Ramadan.Phase.dark get() = this != Ramadan.Phase.FASTING && this != Ramadan.Phase.IFTAR

/**
 * Ramadan on the home page, every Ramadan: a sky that follows the fasting day (suhoor's dark, the
 * day's blue, the sunset of iftar, the night with its stars) over a mosque at the horizon, lanterns
 * swaying from the top. On it: the day of the month among its thirty, how long until suhoor ends or
 * iftar, both times on the ground below, and the dua the moment asks for.
 */
@Composable
fun RamadanTodayCard(
    today: Ramadan.Today,
    now: ZonedDateTime,
    modifier: Modifier = Modifier,
    onDua: (RamadanDua) -> Unit,
    onMore: () -> Unit,
) {
    val context = LocalContext.current
    val fajr = now.with(today.fajr)
    val maghrib = now.with(today.maghrib)
    val span = Duration.between(today.fajr, today.maghrib).toMinutes().coerceAtLeast(1)
    val dayProgress = (Duration.between(today.fajr, now.toLocalTime()).toMinutes().toFloat() / span).coerceIn(0f, 1f)
    val shape = RoundedCornerShape(Radius.card)
    val time by rememberInfiniteTransition(label = "ramadan").animateFloat(
        0f, 1f, infiniteRepeatable(tween(6000, easing = LinearEasing), RepeatMode.Restart), label = "t",
    )

    Box(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.22f), Color.White.copy(alpha = 0.04f))), shape)
            .pressable(shape = shape, onClick = onMore),
    ) {
        // The sky, its stars and the lanterns, behind everything.
        Canvas(Modifier.matchParentSize()) {
            drawRect(Brush.verticalGradient(skyOf(today.phase)))
            if (today.phase.dark) drawStars(time, size.height * 0.62f)
            drawLanterns(time)
        }
        Column {
            Column(Modifier.padding(start = Space.gutter, end = Space.gutter, top = Space.gutter)) {
                Text(
                    if (today.day == 0) stringResource(R.string.ramadan_mubarak) else stringResource(R.string.ramadan_day, today.day),
                    style = Type.overline.copy(color = Lamp),
                )
                Spacer(Modifier.height(Space.xl))
                // The one thing that matters now.
                val (label, big) = when (today.phase) {
                    Ramadan.Phase.EVE -> null to stringResource(R.string.ramadan_eve)
                    Ramadan.Phase.SUHOOR -> stringResource(R.string.ramadan_until_suhoor) to formatCountdown(context, now, fajr)
                    Ramadan.Phase.FASTING -> stringResource(R.string.ramadan_until_iftar) to formatCountdown(context, now, maghrib)
                    Ramadan.Phase.IFTAR ->
                        if (now.isBefore(maghrib)) stringResource(R.string.ramadan_until_iftar) to formatCountdown(context, now, maghrib)
                        else null to stringResource(R.string.ramadan_iftar_now)
                    Ramadan.Phase.NIGHT ->
                        if (today.lastTen) null to stringResource(R.string.ramadan_seek_qadr)
                        else null to stringResource(R.string.ramadan_night_rest)
                }
                label?.let {
                    Text(it, style = Type.caption.copy(color = Color.White.copy(alpha = 0.7f)))
                    Spacer(Modifier.height(2.dp))
                }
                Text(
                    big,
                    style = if (label != null) Type.displayL.copy(fontSize = 48.sp, lineHeight = 50.sp, color = Color.White)
                    else Type.displayM.copy(fontSize = 30.sp, lineHeight = 34.sp, color = Color.White),
                    // Clear of the lanterns.
                    modifier = Modifier.fillMaxWidth(0.7f),
                )
                today.night?.let { n ->
                    Spacer(Modifier.height(Space.xs))
                    Text(
                        stringResource(if (today.oddNight) R.string.ramadan_night_odd else R.string.ramadan_night, n),
                        style = Type.caption.copy(color = if (today.oddNight) Lamp else Color.White.copy(alpha = 0.7f)),
                    )
                }
            }
            Spacer(Modifier.height(Space.m))
            // The horizon: sun or moon, and the mosque against it.
            Canvas(Modifier.fillMaxWidth().height(96.dp)) {
                drawHorizon(today.phase, dayProgress, time)
            }
            // The ground: both times, the dua of the moment.
            Column(Modifier.fillMaxWidth().background(Ground).padding(start = Space.gutter, end = Space.gutter, bottom = Space.gutter, top = 2.dp)) {
                val nextIsIftar = today.phase == Ramadan.Phase.FASTING || today.phase == Ramadan.Phase.IFTAR
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    TimeHalf(stringResource(R.string.ramadan_suhoor_ends), formatTime(context, fajr), lit = !nextIsIftar, Modifier.weight(1f))
                    Box(Modifier.width(1.dp).height(36.dp).background(Color.White.copy(alpha = 0.1f)))
                    TimeHalf(stringResource(R.string.ramadan_iftar), formatTime(context, maghrib), lit = nextIsIftar, Modifier.weight(1f), end = true)
                }
                if (!today.exact) {
                    Spacer(Modifier.height(Space.s))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Info, null, tint = Nur.textTertiary, modifier = Modifier.size(12.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.ramadan_times_yours), style = Type.caption.copy(fontSize = 11.sp))
                    }
                }
                val dua = when {
                    today.phase == Ramadan.Phase.IFTAR || today.phase == Ramadan.Phase.FASTING && Duration.between(now, maghrib).toMinutes() < 60 -> RamadanDua.IFTAR
                    today.lastTen && (today.phase == Ramadan.Phase.NIGHT || today.phase == Ramadan.Phase.SUHOOR) -> RamadanDua.QADR
                    else -> null
                }
                if (dua != null) {
                    Spacer(Modifier.height(Space.m))
                    val pill = RoundedCornerShape(50)
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(pill)
                            .background(Brush.horizontalGradient(listOf(Lamp.copy(alpha = 0.2f), Lamp.copy(alpha = 0.08f))))
                            .border(1.dp, Lamp.copy(alpha = 0.3f), pill)
                            .pressable(shape = pill) { onDua(dua) }
                            .padding(horizontal = Space.l, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, null, tint = Lamp, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(Space.s))
                        Text(
                            stringResource(if (dua == RamadanDua.IFTAR) R.string.ramadan_dua_iftar else R.string.ramadan_dua_qadr),
                            style = Type.label.copy(color = Lamp),
                            modifier = Modifier.weight(1f),
                        )
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = Lamp, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

/** One of the two times on the ground; the next one is lit. */
@Composable
private fun TimeHalf(label: String, time: String, lit: Boolean, modifier: Modifier, end: Boolean = false) {
    Column(modifier.padding(vertical = 4.dp), horizontalAlignment = if (end) Alignment.End else Alignment.Start) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (lit && !end) LitDot()
            Text(label.uppercase(), style = Type.caption.copy(fontSize = 10.sp, letterSpacing = 1.sp, color = if (lit) Lamp else Nur.textTertiary))
            if (lit && end) LitDot(start = true)
        }
        Spacer(Modifier.height(2.dp))
        Text(time, style = Type.titleL.copy(color = if (lit) Color.White else Nur.textSecondary))
    }
}

@Composable
private fun LitDot(start: Boolean = false) {
    if (start) Spacer(Modifier.width(6.dp))
    Box(Modifier.size(6.dp).clip(RoundedCornerShape(50)).background(Lamp))
    if (!start) Spacer(Modifier.width(6.dp))
}

// ---- The scene ----

// Few and faint, kept to the right of the words and the top edge, so they never sit behind text.
private val starField = Random(11).let { r -> List(16) { Triple(0.5f + r.nextFloat() * 0.5f, 0.35f + r.nextFloat() * 0.65f, r.nextFloat()) } }

private fun DrawScope.drawStars(t: Float, depth: Float) {
    starField.forEach { (x, y, p) ->
        val twinkle = 0.5f + 0.5f * abs(sin(2 * PI * (t + p)).toFloat())
        val r = (0.5f + p * 0.7f).dp.toPx()
        drawCircle(Color.White.copy(alpha = 0.45f * twinkle), r, Offset(x * size.width, y * depth))
    }
}

/** Three lanterns hanging at the top right on their cords, each swaying a little in its own time. */
private fun DrawScope.drawLanterns(t: Float) {
    listOf(Triple(0.74f, 22f, 0.0f), Triple(0.84f, 52f, 0.33f), Triple(0.93f, 32f, 0.66f)).forEachIndexed { i, (fx, cord, phase) ->
        val anchor = Offset(size.width * fx, 0f)
        val swing = 2.5f * sin(2 * PI * (t + phase)).toFloat()
        val scale = if (i == 1) 0.9f else 0.74f
        rotate(swing, anchor) { drawLantern(anchor, cord.dp.toPx(), scale) }
    }
}

internal fun DrawScope.drawLantern(anchor: Offset, cord: Float, scale: Float) {
    val w = 18.dp.toPx() * scale
    val h = 28.dp.toPx() * scale
    val top = anchor.y + cord
    val cx = anchor.x
    // Cord and ring.
    drawLine(Lamp.copy(alpha = 0.45f), anchor, Offset(cx, top - 4.dp.toPx() * scale), 1.dp.toPx())
    drawCircle(Lamp.copy(alpha = 0.8f), 2.dp.toPx() * scale, Offset(cx, top - 4.dp.toPx() * scale), style = Stroke(1.dp.toPx()))
    // The glow it throws.
    val mid = Offset(cx, top + h * 0.55f)
    drawCircle(Brush.radialGradient(listOf(Lamp.copy(alpha = 0.22f), Color.Transparent), mid, w * 1.5f), w * 1.5f, mid)
    // Cap: a small dome.
    val cap = Path().apply {
        moveTo(cx - w * 0.36f, top + h * 0.16f)
        quadraticTo(cx, top - h * 0.12f, cx + w * 0.36f, top + h * 0.16f)
        close()
    }
    drawPath(cap, Color(0xFFC9923F))
    // Body: a six-sided glass, lit from within.
    val body = Path().apply {
        moveTo(cx - w * 0.36f, top + h * 0.16f)
        lineTo(cx + w * 0.36f, top + h * 0.16f)
        lineTo(cx + w * 0.5f, top + h * 0.5f)
        lineTo(cx + w * 0.32f, top + h * 0.84f)
        lineTo(cx - w * 0.32f, top + h * 0.84f)
        lineTo(cx - w * 0.5f, top + h * 0.5f)
        close()
    }
    drawPath(body, Brush.verticalGradient(listOf(Color(0xFFFFE3A8), Lamp, Color(0xFFE59A3A)), top, top + h))
    drawPath(body, Color(0xFF8A5A22), style = Stroke(1.dp.toPx() * scale))
    // The frame's ribs.
    drawLine(Color(0xFF8A5A22).copy(alpha = 0.7f), Offset(cx, top + h * 0.16f), Offset(cx, top + h * 0.84f), 0.8.dp.toPx())
    drawLine(Color(0xFF8A5A22).copy(alpha = 0.7f), Offset(cx - w * 0.5f, top + h * 0.5f), Offset(cx + w * 0.5f, top + h * 0.5f), 0.8.dp.toPx())
    // Base and finial.
    drawRect(Color(0xFFC9923F), Offset(cx - w * 0.3f, top + h * 0.84f), Size(w * 0.6f, h * 0.07f))
    val fin = Path().apply {
        moveTo(cx - w * 0.14f, top + h * 0.91f)
        lineTo(cx + w * 0.14f, top + h * 0.91f)
        lineTo(cx, top + h * 1.05f)
        close()
    }
    drawPath(fin, Color(0xFFC9923F))
}

/** The horizon strip: the sun along the day (low and large at iftar) or the moon, and the mosque. */
private fun DrawScope.drawHorizon(phase: Ramadan.Phase, progress: Float, t: Float) {
    val w = size.width
    val h = size.height
    when (phase) {
        // By day Home's own sky already carries the sun; here the day is only its colour.
        Ramadan.Phase.FASTING -> Unit
        Ramadan.Phase.IFTAR -> {
            val c = Offset(w * 0.3f, h * 0.86f)
            drawCircle(Brush.radialGradient(listOf(Color(0xFFFFB066).copy(alpha = 0.7f), Color.Transparent), c, 90.dp.toPx()), 90.dp.toPx(), c)
            drawCircle(Color(0xFFFFC47A), 20.dp.toPx(), c)
        }
        else -> Unit
    }
    if (phase.dark) {
        drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color(0xFF4A3C8C).copy(alpha = 0.55f)), startY = h * 0.15f, endY = h))
    }
    drawMosque(phase.dark)
}

/**
 * The mosque against the sky: a great dome between two minarets, smaller domes beside it, low
 * walls running to the edges. Windows are lit after dark.
 */
private fun DrawScope.drawMosque(lit: Boolean) {
    val w = size.width
    val h = size.height
    val base = h
    val s = Path()
    // Domes are drawn as shapes of their own: overlapping the walls in one path, their opposite
    // winding cut thin light seams where they met.
    val domes = mutableListOf<Path>()
    fun Path.dome(cx: Float, baseY: Float, width: Float, height: Float) { domes += Path().apply { domeShape(cx, baseY, width, height) } }
    // Walls to the edges.
    s.addRect(Rect(0f, base - h * 0.16f, w, base))
    s.addRect(Rect(w * 0.06f, base - h * 0.24f, w * 0.2f, base))
    // Left small dome.
    s.dome(w * 0.13f, base - h * 0.24f, h * 0.2f, h * 0.17f)
    // Main hall, the drum, and the great dome: taller than wide, swelling a little past the drum
    // and rising to a point, as a mosque's dome does, with its finial above.
    val cx = w * 0.56f
    val domeW = h * 0.62f
    s.addRect(Rect(w * 0.42f, base - h * 0.3f, w * 0.7f, base))
    s.addRect(Rect(cx - domeW * 0.46f, base - h * 0.4f, cx + domeW * 0.46f, base - h * 0.29f))
    s.addRect(Rect(cx - domeW * 0.52f, base - h * 0.42f, cx + domeW * 0.52f, base - h * 0.39f))
    s.dome(cx, base - h * 0.41f, domeW, h * 0.44f)
    s.addRect(Rect(cx - 0.8.dp.toPx(), base - h * 0.93f, cx + 0.8.dp.toPx(), base - h * 0.84f))
    // Side domes on the hall's corners.
    s.dome(w * 0.455f, base - h * 0.3f, h * 0.2f, h * 0.2f)
    s.dome(w * 0.665f, base - h * 0.3f, h * 0.2f, h * 0.2f)
    // Two minarets: shaft, balcony, cone.
    listOf(0.34f, 0.79f).forEach { mx ->
        val x = w * mx
        val mw = 7.dp.toPx()
        s.addRect(Rect(x - mw / 2, base - h * 0.86f, x + mw / 2, base))
        s.addRect(Rect(x - mw * 0.85f, base - h * 0.66f, x + mw * 0.85f, base - h * 0.62f))
        s.moveTo(x - mw * 0.6f, base - h * 0.86f)
        s.lineTo(x, base - h * 1.0f)
        s.lineTo(x + mw * 0.6f, base - h * 0.86f)
        s.close()
    }
    // Right: a low house and a dome.
    s.addRect(Rect(w * 0.86f, base - h * 0.22f, w, base))
    s.dome(w * 0.93f, base - h * 0.22f, h * 0.18f, h * 0.15f)
    drawPath(s, Ground)
    domes.forEach { drawPath(it, Ground) }
    // The crescent on the great dome's spire.
    val tip = Offset(cx, base - h * 0.96f)
    val cr = 3.5.dp.toPx()
    drawPath(
        Path.combine(PathOperation.Difference, Path().apply { addOval(Rect(tip, cr)) }, Path().apply { addOval(Rect(tip + Offset(cr * 0.5f, -cr * 0.2f), cr * 0.85f)) }),
        Lamp.copy(alpha = 0.9f),
    )
    if (lit) {
        // Arched windows, warm from inside.
        val win = Lamp.copy(alpha = 0.5f)
        val ww = 4.dp.toPx()
        val wh = 7.dp.toPx()
        listOf(0.47f, 0.51f, 0.61f, 0.65f).forEach { fx ->
            val y = base - h * 0.17f
            drawRoundRect(win, Offset(w * fx - ww / 2, y - wh / 2), Size(ww, wh), CornerRadius(ww / 2, ww / 2))
        }
        drawRoundRect(win, Offset(cx - 5.dp.toPx(), base - h * 0.15f), Size(10.dp.toPx(), h * 0.15f), CornerRadius(5.dp.toPx(), 5.dp.toPx()))
    }
}

/** A dome on [baseY], [width] across and [height] tall: it swells a little past its base and rises to a soft point. */
private fun Path.domeShape(cx: Float, baseY: Float, width: Float, height: Float) {
    val half = width / 2
    moveTo(cx - half, baseY)
    cubicTo(cx - half * 1.22f, baseY - height * 0.5f, cx - half * 0.42f, baseY - height * 0.78f, cx, baseY - height)
    cubicTo(cx + half * 0.42f, baseY - height * 0.78f, cx + half * 1.22f, baseY - height * 0.5f, cx + half, baseY)
    close()
}

/** The top of the dua dialog: a small night with a lantern, the title over it. */
@Composable
private fun DuaHero(title: String) {
    val t by rememberInfiniteTransition(label = "duaHero").animateFloat(
        0f, 1f, infiniteRepeatable(tween(6000, easing = LinearEasing), RepeatMode.Restart), label = "t",
    )
    Box(Modifier.fillMaxWidth().height(128.dp)) {
        Canvas(Modifier.matchParentSize()) {
            // Night at the top, fading into the dialog's own glass below.
            drawRect(Brush.verticalGradient(listOf(Color(0xFF0F1440), Color(0xFF241B55).copy(alpha = 0.7f), Color.Transparent)))
            drawStars(t, size.height * 0.6f)
            val anchor = Offset(size.width * 0.86f, 0f)
            rotate(2.5f * sin(2 * PI * t).toFloat(), anchor) { drawLantern(anchor, 26.dp.toPx(), 0.9f) }
        }
        Column(Modifier.align(Alignment.BottomStart).padding(Space.l)) {
            Text(stringResource(R.string.ramadan_title), style = Type.overline.copy(color = Lamp))
            Spacer(Modifier.height(2.dp))
            Text(title, style = Type.displayM.copy(fontSize = 26.sp, lineHeight = 30.sp, color = Color.White))
        }
    }
}

/** A Ramadan dua, read in full, with its source and a way to share it as a card. */
@Composable
fun RamadanDuaDialog(dua: SessionDhikr, onDismiss: () -> Unit) {
    var sharing by remember { mutableStateOf(false) }
    GlassDialog(dua.title, onDismiss, hero = { DuaHero(dua.title) }) {
        Column(
            Modifier.fillMaxWidth().heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                dua.arabic,
                style = Type.arabicReading.copy(fontSize = 27.sp, color = Color.White, textDirection = TextDirection.Rtl),
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(Space.m))
            GoldOrnament(rule = 32.dp, star = 8.dp)
            Spacer(Modifier.height(Space.m))
            Text(
                dua.transliteration,
                style = Type.bodyM.copy(color = Lamp, fontStyle = FontStyle.Italic, lineHeight = 21.sp),
                textAlign = TextAlign.Center,
            )
            if (dua.translation.isNotBlank()) {
                Spacer(Modifier.height(Space.m))
                Text(dua.translation, style = Type.bodyL.copy(color = Nur.textPrimary), textAlign = TextAlign.Center)
            }
            Spacer(Modifier.height(Space.l))
            Text(
                dua.reference,
                style = Type.caption.copy(fontSize = 11.sp),
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .background(Color.White.copy(alpha = 0.06f), RoundedCornerShape(50))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }
        Spacer(Modifier.height(Space.l))
        Row(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
            SecondaryButton(stringResource(R.string.shot_share), Modifier.weight(1f)) { sharing = true }
            PrimaryButton(
                stringResource(R.string.quran_done), Modifier.weight(1f), icon = null,
                colors = listOf(Color(0xFFD9A441), Color(0xFFB8742C)), onClick = onDismiss,
            )
        }
    }
    if (sharing) ShareSheet(dua, onDismiss = { sharing = false })
}
