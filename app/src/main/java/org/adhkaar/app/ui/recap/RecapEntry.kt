package org.adhkaar.app.ui.recap

import org.adhkaar.app.ui.components.digits
import org.adhkaar.app.ui.components.appLocale
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import org.adhkaar.app.R
import org.adhkaar.app.data.PeriodRecap
import org.adhkaar.app.data.RecapKind
import org.adhkaar.app.data.monthName
import org.adhkaar.app.ui.components.Celebration
import org.adhkaar.app.ui.components.PrimaryButton
import org.adhkaar.app.ui.components.glass
import org.adhkaar.app.ui.components.pressable
import org.adhkaar.app.ui.settings.GlassDialog
import org.adhkaar.app.ui.theme.LocalAura
import org.adhkaar.app.ui.theme.Motion
import org.adhkaar.app.ui.theme.Nur
import org.adhkaar.app.ui.theme.Space
import org.adhkaar.app.ui.theme.Type

/**
 * The way in, beside the streak and the same size as it: a quiet glass pill. While something new
 * is waiting its words turn gold and a dot pulses on its corner.
 */
@Composable
fun RecapPill(new: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val label = stringResource(R.string.recap_open_cd)
    val pulse by rememberInfiniteTransition(label = "recapDot").animateFloat(
        0f, 1f, infiniteRepeatable(tween(1_600), RepeatMode.Restart), label = "pulse",
    )
    Box(modifier.semantics { contentDescription = label }) {
        Row(
            Modifier
                .height(28.dp)
                .glass(RoundedCornerShape(50), level = 2)
                .pressable(shape = RoundedCornerShape(50), onClick = onClick)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val tint = if (new) Nur.gold else Nur.textSecondary
            Icon(Icons.Rounded.AutoAwesome, null, tint = tint, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.recap_pill), style = Type.caption.copy(fontWeight = FontWeight.SemiBold, color = tint))
        }
        if (new) {
            // A dot on the corner, and a ring going out from it.
            Canvas(Modifier.size(12.dp).align(Alignment.TopEnd).offset(x = 3.dp, y = (-3).dp)) {
                drawCircle(Nur.gold.copy(alpha = 0.5f * (1f - pulse)), size.minDimension / 2 * (0.6f + 0.9f * pulse))
                drawCircle(Color(0xFF07060C), size.minDimension * 0.36f)
                drawCircle(Nur.gold, size.minDimension * 0.26f)
            }
        }
    }
}

/** A small bubble under the pill, its point on it: where the recaps live. Goes after a few seconds. */
@Composable
fun RecapTip(visible: Boolean, modifier: Modifier = Modifier, onGone: () -> Unit) {
    LaunchedEffect(visible) {
        if (visible) {
            delay(4_500)
            onGone()
        }
    }
    org.adhkaar.app.ui.components.TipBubble(stringResource(R.string.recap_tip), visible, modifier, onDismiss = onGone)
}

/** "Your week is here" (or month, or year), named for what arrived. */
@Composable
private fun arrivalTitle(recap: PeriodRecap): String = when (recap.kind) {
    RecapKind.WEEK -> stringResource(R.string.recap_arrive_title_week)
    RecapKind.MONTH -> stringResource(
        R.string.recap_arrive_title_month,
        org.adhkaar.app.data.IslamicCalendar.monthName(LocalContext.current, recap.hijriMonth.coerceIn(1, 12)),
    )
    RecapKind.YEAR -> stringResource(R.string.recap_arrive_title_year)
}

/**
 * The first time the app opens after a recap is ready: a card that says so, with a glimpse of it
 * (the days, drawn as they are in the recap), to watch now or later.
 */
@Composable
fun RecapArrival(recap: PeriodRecap, onWatch: () -> Unit, onLater: () -> Unit) {
    val headline = arrivalTitle(recap)
    GlassDialog(headline, onDismiss = onLater, hero = { ArrivalHero(recap, headline) }) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(stringResource(R.string.recap_arrive_text), style = Type.bodyM, textAlign = TextAlign.Center)
            Spacer(Modifier.height(Space.xl))
            PrimaryButton(stringResource(R.string.recap_arrive_watch), Modifier.fillMaxWidth(), onClick = onWatch)
            Spacer(Modifier.height(Space.xs))
            Box(
                Modifier.fillMaxWidth().height(44.dp).pressable(shape = RoundedCornerShape(50), onClick = onLater),
                contentAlignment = Alignment.Center,
            ) { Text(stringResource(R.string.recap_arrive_later), style = Type.label.copy(color = Nur.textSecondary)) }
        }
    }
}

@Composable
private fun ArrivalHero(recap: PeriodRecap, headline: String) {
    val aura = LocalAura.current
    val t = remember { Animatable(0f) }
    LaunchedEffect(Unit) { t.animateTo(1f, tween(1_600, easing = Motion.emphasized)) }
    Box(
        Modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Nur.gold.copy(alpha = 0.22f), aura.glows.last().copy(alpha = 0.18f), Color.Transparent)))
            .padding(top = Space.xl, bottom = Space.l),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(contentAlignment = Alignment.Center) {
                Celebration(Modifier.size(170.dp))
                when (recap.kind) {
                    RecapKind.WEEK -> Box(Modifier.size(124.dp), contentAlignment = Alignment.Center) {
                        DaysRing(recap, t.value, Modifier.size(124.dp), labels = false, stroke = 11.dp)
                        Text(digits(recap.kept), style = Type.displayL.copy(color = Nur.gold))
                    }
                    RecapKind.MONTH -> MonthGrid(recap, t.value, cell = 15.dp)
                    RecapKind.YEAR -> Box(Modifier.width(200.dp)) { YearColumns(recap, t.value, height = 90.dp) }
                }
            }
            Spacer(Modifier.height(Space.m))
            Text(headline, style = Type.displayM, textAlign = TextAlign.Center)
            Spacer(Modifier.height(2.dp))
            Text(range(recap, appLocale()), style = Type.caption.copy(color = Nur.textSecondary))
        }
    }
}

/** More than one waiting (a month and a week): which to open. */
@Composable
fun RecapChooser(recaps: List<PeriodRecap>, isNew: (PeriodRecap) -> Boolean, onPick: (PeriodRecap) -> Unit, onDismiss: () -> Unit) {
    GlassDialog(stringResource(R.string.recap_choose_title), onDismiss = onDismiss) {
        Column(verticalArrangement = Arrangement.spacedBy(Space.s)) {
            recaps.forEach { recap ->
                val new = isNew(recap)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .glass(RoundedCornerShape(20.dp), level = 2)
                        .pressable(shape = RoundedCornerShape(20.dp)) { onPick(recap) }
                        .padding(horizontal = Space.l, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier.size(36.dp).clip(CircleShape).background(Nur.gold.copy(alpha = if (new) 0.18f else 0.08f)),
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Rounded.AutoAwesome, null, tint = if (new) Nur.gold else Nur.textSecondary, modifier = Modifier.size(18.dp)) }
                    Spacer(Modifier.width(Space.m))
                    Column(Modifier.weight(1f)) {
                        Text(title(recap), style = Type.titleM)
                        Text(range(recap, appLocale()), style = Type.caption)
                    }
                    if (new) {
                        Text(
                            stringResource(R.string.recap_new),
                            style = Type.caption.copy(color = Color(0xFF241A08), fontWeight = FontWeight.SemiBold),
                            modifier = Modifier.clip(RoundedCornerShape(50)).background(Nur.gold).padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                        Spacer(Modifier.width(Space.s))
                    }
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = Nur.textTertiary)
                }
            }
        }
    }
}
