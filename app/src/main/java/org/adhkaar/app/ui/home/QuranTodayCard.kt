package org.adhkaar.app.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.adhkaar.app.R
import org.adhkaar.app.data.quran.GoalKind
import org.adhkaar.app.data.quran.GoalMath
import org.adhkaar.app.data.quran.Mushaf
import org.adhkaar.app.data.quran.Quran
import org.adhkaar.app.data.quran.QuranPlan
import org.adhkaar.app.data.quran.QuranStore
import org.adhkaar.app.ui.components.GlassSurface
import org.adhkaar.app.ui.quran.goalTitle
import org.adhkaar.app.ui.quran.todayLine
import org.adhkaar.app.ui.theme.Motion
import org.adhkaar.app.ui.theme.Nur
import org.adhkaar.app.ui.theme.Radius
import org.adhkaar.app.ui.theme.Space
import org.adhkaar.app.ui.theme.Type
import org.adhkaar.app.ui.theme.UthmanicHafs
import java.time.LocalDate

/**
 * Today's Qur'an on the home page: the goal, how much of today's share is read (a ring that fills),
 * and the page to go on from. A tap opens the mushaf there, counting. The mushaf's data is read
 * off the main thread, so the card comes in a moment after the page and never slows it.
 */
@Composable
internal fun QuranTodayCard(modifier: Modifier, onRead: (page: Int) -> Unit) {
    val context = LocalContext.current
    val store = remember { QuranStore.get(context) }
    val mushaf by produceState<Mushaf?>(null) { value = withContext(Dispatchers.Default) { Mushaf.get(context) } }
    val settings by store.settings.collectAsState()
    val lastPage by store.lastPage.collectAsState()
    val log by store.log.collectAsState()
    val pass by store.pass.collectAsState()
    val goal by store.goal.collectAsState()
    val today = LocalDate.now()
    val status = remember(goal, log, today) { GoalMath.status(goal, log, today) }

    AnimatedVisibility(mushaf != null, modifier, enter = fadeIn(tween(320)) + expandVertically(tween(320, easing = Motion.emphasized))) {
        val m = mushaf ?: return@AnimatedVisibility
        val page = QuranPlan.startPage(settings, lastPage, pass, today, goal, log) { m.pagesOfSurah(it) }
        val surah = m.surahsOfPage(page).last()
        val done = (status.share > 0 && status.todayLeft == 0) || (goal.kind != GoalKind.DAILY && status.complete)
        val share = if (status.share == 0 || status.startsIn != null) 0f else (status.today.toFloat() / status.share).coerceIn(0f, 1f)
        val fill = remember { Animatable(0f) }
        LaunchedEffect(share) { fill.animateTo(share, tween(900, delayMillis = 200, easing = Motion.emphasized)) }
        val accent = Nur.gold

        GlassSurface(Modifier.fillMaxWidth(), RoundedCornerShape(Radius.card), onClick = { onRead(page) }) {
            Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(accent.copy(alpha = 0.12f), Color.Transparent))))
            Row(Modifier.padding(Space.gutter), verticalAlignment = Alignment.CenterVertically) {
                // Today's share as a ring around the book; a tick once it's read.
                Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.matchParentSize()) {
                        val stroke = 3.dp.toPx()
                        val box = Size(size.width - stroke, size.height - stroke)
                        val at = Offset(stroke / 2, stroke / 2)
                        drawArc(Color.White.copy(alpha = 0.10f), 0f, 360f, false, at, box, style = Stroke(stroke))
                        if (fill.value > 0f) drawArc(accent, -90f, 360f * fill.value, false, at, box, style = Stroke(stroke, cap = StrokeCap.Round))
                    }
                    Icon(
                        if (done) Icons.Rounded.Check else Icons.AutoMirrored.Rounded.MenuBook, null,
                        tint = accent, modifier = Modifier.size(20.dp),
                    )
                }
                Spacer(Modifier.width(Space.l))
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.home_quran_overline, goalTitle(goal)), style = Type.overline.copy(color = accent), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(2.dp))
                    Text(todayLine(goal, status), style = Type.titleM)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        stringResource(if (done) R.string.home_quran_more else R.string.home_quran_next, Quran.latinNames[surah - 1], page),
                        style = Type.caption, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(Space.s))
                Text(Quran.arabicNames[surah - 1], style = Type.bodyM.copy(fontFamily = UthmanicHafs, fontSize = 20.sp, color = Nur.textSecondary))
                Spacer(Modifier.width(Space.xs))
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = Nur.textTertiary)
            }
        }
    }
}
