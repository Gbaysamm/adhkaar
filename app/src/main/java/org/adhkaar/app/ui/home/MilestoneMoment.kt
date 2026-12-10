package org.adhkaar.app.ui.home

import org.adhkaar.app.ui.components.digits
import org.adhkaar.app.ui.components.appLocale
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.launch
import org.adhkaar.app.R
import org.adhkaar.app.data.Milestones
import org.adhkaar.app.ui.components.Celebration
import org.adhkaar.app.ui.components.Haptics
import org.adhkaar.app.ui.components.PrimaryButton
import org.adhkaar.app.ui.components.SecondaryButton
import org.adhkaar.app.ui.components.glass
import org.adhkaar.app.ui.share.GoldOrnament
import org.adhkaar.app.ui.share.shareImage
import org.adhkaar.app.ui.theme.Nur
import org.adhkaar.app.ui.theme.Space
import org.adhkaar.app.ui.theme.Type

/**
 * A milestone reached: the whole screen for a moment. The number counts up through a burst of
 * light, what it means is said in a line, and a hadith sits under it. Share sends the moment as a
 * picture (without the buttons); Alhamdulillah closes it.
 */
@Composable
fun MilestoneMoment(moment: Milestones.Moment, onDone: () -> Unit) {
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val layer = rememberGraphicsLayer()
    val count = remember { Animatable(0f) }
    val rise = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        Haptics.confirm(view)
        launch { rise.animateTo(1f, tween(900, easing = FastOutSlowInEasing)) }
        count.animateTo(moment.value.toFloat(), tween(1600, delayMillis = 250, easing = FastOutSlowInEasing))
        Haptics.tick(view)
    }
    Dialog(onDismissRequest = onDone, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(Modifier.fillMaxSize().background(Color(0xFF07060C)).testTag("milestone")) {
            Column(Modifier.fillMaxSize()) {
                // What is shared: everything but the buttons.
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .drawWithContent {
                            layer.record { this@drawWithContent.drawContent() }
                            drawLayer(layer)
                        }
                        .background(Brush.verticalGradient(listOf(Color(0xFF241A3A), Color(0xFF0E0B18), Color(0xFF07060C)))),
                ) {
                    Celebration(Modifier.align(Alignment.Center).padding(bottom = 150.dp).size(420.dp).graphicsLayer { alpha = 0.6f })
                    Column(
                        Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = Space.xl),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        val lift = Modifier.graphicsLayer {
                            alpha = rise.value
                            translationY = (1f - rise.value) * 40f
                        }
                        Text(
                            stringResource(if (moment.khatm) R.string.milestone_over_khatm else R.string.milestone_over),
                            style = Type.overline.copy(color = Nur.gold),
                            modifier = lift,
                        )
                        Spacer(Modifier.height(Space.m))
                        Box(Modifier.size(250.dp), contentAlignment = Alignment.Center) {
                            MilestoneRing(moment, count.value / moment.value, Modifier.matchParentSize())
                            Text(
                                digits(count.value.toInt()),
                                style = Type.displayXl.copy(fontSize = if (moment.value >= 100) 96.sp else 112.sp, lineHeight = 112.sp, color = Nur.gold),
                            )
                        }
                        Text(
                            when (moment.kind) {
                                Milestones.Kind.STREAK -> pluralStringResource(R.plurals.milestone_streak, moment.value, moment.value)
                                Milestones.Kind.PAGES ->
                                    if (moment.khatm) stringResource(R.string.milestone_khatm)
                                    else pluralStringResource(R.plurals.milestone_pages, moment.value, moment.value)
                            },
                            style = Type.displayM,
                            textAlign = TextAlign.Center,
                            modifier = lift,
                        )
                        Spacer(Modifier.height(Space.m))
                        Text(meaning(moment), style = Type.bodyL, textAlign = TextAlign.Center, modifier = lift)
                        Spacer(Modifier.height(Space.xl))
                        GoldOrnament(modifier = lift)
                        Spacer(Modifier.height(Space.l))
                        Column(
                            lift.fillMaxWidth().glass(RoundedCornerShape(20.dp)).padding(Space.l),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                stringResource(if (moment.khatm) R.string.milestone_hadith_quran else R.string.milestone_hadith),
                                style = Type.bodyM.copy(color = Nur.textPrimary, fontSize = 15.sp, lineHeight = 22.sp),
                                textAlign = TextAlign.Center,
                            )
                            Spacer(Modifier.height(Space.s))
                            Text(
                                stringResource(if (moment.khatm) R.string.milestone_hadith_quran_ref else R.string.milestone_hadith_ref),
                                style = Type.caption,
                            )
                        }
                    }
                    Text(
                        stringResource(R.string.app_name),
                        style = Type.caption.copy(color = Nur.textTertiary),
                        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = Space.l),
                    )
                }
                Row(
                    Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = Space.gutter, vertical = Space.l),
                    horizontalArrangement = Arrangement.spacedBy(Space.s),
                ) {
                    SecondaryButton(stringResource(R.string.shot_share), Modifier.weight(1f)) {
                        Haptics.confirm(view)
                        scope.launch {
                            val bitmap = layer.toImageBitmap().asAndroidBitmap()
                            shareImage(context, bitmap, "adhkaar-${moment.id.lowercase()}", context.getString(R.string.milestone_share_text), context.getString(R.string.milestone_share_chooser))
                        }
                    }
                    PrimaryButton(stringResource(R.string.milestone_done), Modifier.weight(1f), icon = null, colors = listOf(Color(0xFFD9A441), Color(0xFFB8742C)), onClick = onDone)
                }
            }
        }
    }
}

@Composable
private fun meaning(moment: Milestones.Moment): String = stringResource(meaningRes(moment))

/** The line that says what a milestone means; the notification uses it too. */
@androidx.annotation.StringRes
internal fun meaningRes(moment: Milestones.Moment): Int = when {
    moment.khatm -> R.string.milestone_mean_khatm
    moment.kind == Milestones.Kind.PAGES -> R.string.milestone_mean_pages
    moment.value == 7 -> R.string.milestone_mean_7
    moment.value == 30 -> R.string.milestone_mean_30
    moment.value == 40 -> R.string.milestone_mean_40
    moment.value == 100 -> R.string.milestone_mean_100
    moment.value < 365 -> R.string.milestone_mean_more
    else -> R.string.milestone_mean_year
}

/**
 * Around the number: one light per day of the streak (a hundred at most), or the thirty juz of
 * the Qur'an, lighting in turn as the number counts up.
 */
@Composable
private fun MilestoneRing(moment: Milestones.Moment, progress: Float, modifier: Modifier) {
    androidx.compose.foundation.Canvas(modifier) {
        val c = center
        val r = size.minDimension / 2 - 8.dp.toPx()
        if (moment.kind == Milestones.Kind.STREAK) {
            val n = if (moment.value <= 100) moment.value else 100
            val lit = (progress * n).toInt()
            val dot = (if (n > 60) 2.2f else 3f).dp.toPx()
            for (i in 0 until n) {
                val a = (-PI / 2 + 2 * PI * i / n).toFloat()
                val p = androidx.compose.ui.geometry.Offset(c.x + r * kotlin.math.cos(a), c.y + r * kotlin.math.sin(a))
                if (i < lit) {
                    drawCircle(Nur.gold.copy(alpha = 0.25f), dot * 2.2f, p)
                    drawCircle(Nur.gold, dot, p)
                } else {
                    drawCircle(Color.White.copy(alpha = 0.14f), dot * 0.8f, p)
                }
            }
        } else {
            // Thirty juz as arcs, filled as far as the pages reach.
            val juz = 30
            val filled = progress * (moment.value / 604f) * juz
            val gap = 3f
            val sweep = 360f / juz - gap
            val stroke = androidx.compose.ui.graphics.drawscope.Stroke(5.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round)
            val box = androidx.compose.ui.geometry.Size(r * 2, r * 2)
            val tl = androidx.compose.ui.geometry.Offset(c.x - r, c.y - r)
            for (i in 0 until juz) {
                val start = -90f + i * (sweep + gap) + gap / 2
                drawArc(Color.White.copy(alpha = 0.1f), start, sweep, false, tl, box, style = stroke)
                val f = (filled - i).coerceIn(0f, 1f)
                if (f > 0f) drawArc(Nur.gold, start, sweep * f, false, tl, box, style = stroke)
            }
        }
    }
}

private const val PI = Math.PI
