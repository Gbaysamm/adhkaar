package org.adhkaar.app.ui.quran

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import org.adhkaar.app.R
import org.adhkaar.app.data.quran.GoalKind
import org.adhkaar.app.data.quran.GoalMath
import org.adhkaar.app.data.quran.Mushaf
import org.adhkaar.app.data.quran.Quran
import org.adhkaar.app.data.quran.QuranPlan
import org.adhkaar.app.data.quran.QuranStore
import org.adhkaar.app.ui.components.GlassCard
import org.adhkaar.app.ui.components.GlassIconButton
import org.adhkaar.app.ui.components.PrimaryButton
import org.adhkaar.app.ui.components.SecondaryButton
import org.adhkaar.app.ui.components.entrance
import org.adhkaar.app.ui.theme.LocalAura
import org.adhkaar.app.ui.theme.Motion
import org.adhkaar.app.ui.theme.Nur
import org.adhkaar.app.ui.theme.Space
import org.adhkaar.app.ui.theme.Type
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/**
 * Your reading, behind the flag: the goal and how far along it is, the pass through the whole
 * Qur'an, the reminders, and the goals before this one. Starting a goal comes back to the tab,
 * where the new goal settles onto the page card.
 */
@Composable
fun GoalPage(onBack: () -> Unit) {
    val context = LocalContext.current
    val store = remember { QuranStore.get(context) }
    val mushaf = remember { Mushaf.get(context) }
    val goal by store.goal.collectAsState()
    val log by store.log.collectAsState()
    val pass by store.pass.collectAsState()
    val history by store.history.collectAsState()
    val today = LocalDate.now()
    val status = GoalMath.status(goal, log, today)
    val accent = LocalAura.current.accent
    val daily = goal.kind == GoalKind.DAILY
    val dates = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
    var editing by rememberSaveable { mutableStateOf(false) }
    if (editing) GoalEditor(onDismiss = { editing = false }, onStarted = {
        editing = false
        onBack()
    })

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(Modifier.padding(horizontal = Space.iconEdge, vertical = Space.xs)) {
            GlassIconButton(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.setup_back), onClick = onBack)
        }
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Space.gutter)
                .navigationBarsPadding()
                .padding(bottom = Space.xl),
            verticalArrangement = Arrangement.spacedBy(Space.m),
        ) {
            Column(Modifier.padding(top = Space.s, bottom = Space.s)) {
                Text(stringResource(R.string.reading_title), style = Type.displayL)
                Spacer(Modifier.height(Space.s))
                Text(stringResource(R.string.reading_subtitle), style = Type.bodyL)
            }

            // The goal.
            GlassCard(Modifier.fillMaxWidth().entrance(0), radius = 24.dp) {
                Text(stringResource(R.string.reading_goal).uppercase(), style = Type.overline)
                Spacer(Modifier.height(6.dp))
                Text(goalTitle(goal), style = Type.titleL)
                Spacer(Modifier.height(4.dp))
                Text(
                    when {
                        status.startsIn != null -> pluralStringResource(R.plurals.goal_starts_in, status.startsIn, status.startsIn)
                        !daily && status.complete -> stringResource(R.string.goal_complete)
                        status.overdue -> stringResource(R.string.goal_overdue)
                        daily -> if (status.today == 0) stringResource(R.string.goal_none_today) else pluralStringResource(R.plurals.goal_read_today, status.today, status.today)
                        else -> stringResource(R.string.goal_progress, status.done, status.total) +
                            (status.daysLeft?.takeIf { it > 0 }?.let { " · " + pluralStringResource(R.plurals.goal_days_left, it, it) } ?: "")
                    },
                    style = Type.bodyM.copy(color = if (!daily && status.complete) accent else Nur.textSecondary),
                )
                if (!daily) {
                    Spacer(Modifier.height(Space.m))
                    Bar(if (status.total == 0) 0f else status.done.toFloat() / status.total, accent, delay = 300)
                }
                // Today's share, for a goal with an end (a daily goal's line above already says it).
                if (!daily && status.share > 0 && status.startsIn == null && !status.complete) {
                    Spacer(Modifier.height(Space.s))
                    Text(
                        if (status.todayLeft == 0) stringResource(R.string.goal_today_done)
                        else pluralStringResource(R.plurals.quran_today_of, status.share, status.today.coerceAtMost(status.share), status.share),
                        style = Type.label.copy(color = accent),
                    )
                }
                Spacer(Modifier.height(Space.l))
                if (!daily && (status.complete || status.overdue)) {
                    PrimaryButton(stringResource(R.string.reading_new_goal), Modifier.fillMaxWidth()) { editing = true }
                } else {
                    SecondaryButton(stringResource(R.string.reading_change_goal)) { editing = true }
                }
            }

            // The whole Qur'an: this pass, and when it ends at this pace.
            val finish = QuranPlan.finishDate(pass, store.passStarted(), today)
            GlassCard(Modifier.fillMaxWidth().entrance(1), radius = 24.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.quran_pass).uppercase(), style = Type.overline)
                        Spacer(Modifier.height(4.dp))
                        Text("${pass.size * 100 / Quran.PAGES}%", style = Type.displayM.copy(color = accent))
                        Text(stringResource(R.string.quran_pass_pages, pass.size, Quran.PAGES), style = Type.bodyM)
                    }
                    Text(
                        finish?.let { stringResource(R.string.quran_pass_finish, it.format(dates)) } ?: stringResource(R.string.quran_pass_start),
                        style = Type.caption, textAlign = TextAlign.End, modifier = Modifier.width(140.dp),
                    )
                }
                Spacer(Modifier.height(Space.m))
                JuzBar(pass, mushaf, accent)
                if (store.completedPasses() > 0) {
                    Spacer(Modifier.height(Space.s))
                    Text(stringResource(R.string.quran_passes_done, store.completedPasses()), style = Type.caption.copy(color = accent))
                }
            }

            // When to be reminded: the same settings as the main Settings' "Daily Qur'an".
            SectionTitle(stringResource(R.string.reading_reminders))
            GlassCard(Modifier.fillMaxWidth().entrance(2), radius = 24.dp, padding = PaddingValues(horizontal = Space.gutter, vertical = Space.s)) {
                QuranReminderSettings()
                Spacer(Modifier.height(Space.m))
            }

            // The goals before this one.
            if (history.isNotEmpty()) {
                SectionTitle(stringResource(R.string.reading_history))
                GlassCard(Modifier.fillMaxWidth().entrance(3), radius = 24.dp, padding = PaddingValues(horizontal = Space.gutter, vertical = Space.m)) {
                    history.take(8).forEachIndexed { i, record ->
                        if (i > 0) Spacer(Modifier.height(Space.m))
                        Text(goalTitle(record.goal), style = Type.label)
                        Text(
                            if (record.complete) stringResource(R.string.reading_history_done, record.closed.format(dates))
                            else stringResource(R.string.reading_history_ended, record.done, record.goal.total, record.closed.format(dates)),
                            style = Type.caption.copy(color = if (record.complete) accent else Nur.textTertiary),
                        )
                    }
                }
            }
        }
    }
}

/** A thin line filled to [fraction], drawn in as the page opens. */
@Composable
private fun Bar(fraction: Float, color: Color, delay: Int) {
    val fill = remember { Animatable(0f) }
    LaunchedEffect(fraction) { fill.animateTo(fraction.coerceIn(0f, 1f), tween(1100, delayMillis = delay, easing = Motion.emphasized)) }
    Canvas(Modifier.fillMaxWidth().height(6.dp)) {
        val r = CornerRadius(size.height / 2)
        drawRoundRect(Color.White.copy(alpha = 0.08f), cornerRadius = r)
        if (fill.value > 0f) drawRoundRect(color, size = Size(size.width * fill.value, size.height), cornerRadius = r)
    }
}
