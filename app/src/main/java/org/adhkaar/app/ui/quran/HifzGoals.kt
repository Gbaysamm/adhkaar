package org.adhkaar.app.ui.quran

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Flag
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.adhkaar.app.R
import org.adhkaar.app.data.quran.Hifz
import org.adhkaar.app.data.quran.HifzGoal
import org.adhkaar.app.data.quran.HifzReport
import org.adhkaar.app.data.quran.HifzSurah
import org.adhkaar.app.data.quran.Quran
import org.adhkaar.app.ui.components.GlassCard
import org.adhkaar.app.ui.components.Haptics
import org.adhkaar.app.ui.components.IconBadge
import org.adhkaar.app.ui.components.PrimaryButton
import org.adhkaar.app.ui.components.digits
import org.adhkaar.app.ui.components.pressable
import org.adhkaar.app.ui.settings.GlassDialog
import org.adhkaar.app.ui.theme.Motion
import org.adhkaar.app.ui.theme.Nur
import org.adhkaar.app.ui.theme.Space
import org.adhkaar.app.ui.theme.Type
import org.adhkaar.app.ui.theme.UthmanicHafs
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

internal fun Hifz.Target.title(): Int = when (this) {
    Hifz.Target.LAST_TEN -> R.string.hifz_target_last_ten
    Hifz.Target.JUZ_AMMA -> R.string.hifz_target_amma
    Hifz.Target.JUZ_TABARAK -> R.string.hifz_target_tabarak
}

private fun Hifz.Target.span(): Int = when (this) {
    Hifz.Target.LAST_TEN -> R.string.hifz_target_last_ten_span
    Hifz.Target.JUZ_AMMA -> R.string.hifz_target_amma_span
    Hifz.Target.JUZ_TABARAK -> R.string.hifz_target_tabarak_span
}

private val dates = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)

/** No goal yet: one line inviting one. */
@Composable
internal fun HifzGoalInvite(modifier: Modifier, onClick: () -> Unit) {
    GlassCard(modifier.fillMaxWidth(), radius = 24.dp, padding = PaddingValues(horizontal = Space.gutter, vertical = Space.m), onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(Icons.Rounded.Flag, Nur.gold)
            Spacer(Modifier.width(Space.m))
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.hifz_goal_set), style = Type.label)
                Text(stringResource(R.string.hifz_goal_set_hint), style = Type.caption)
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = Nur.textTertiary, modifier = Modifier.size(20.dp))
        }
    }
}

/**
 * The goal under way: how many of its ayahs are held, the pace to finish by its day, and the
 * surah to work on next, with a button straight into it.
 */
@Composable
internal fun HifzGoalCard(goal: HifzGoal, all: List<HifzSurah>, today: LocalDate, modifier: Modifier, onEdit: () -> Unit, onLearn: (Int) -> Unit) {
    val (ayahs, surahs) = Hifz.progress(goal, all)
    val total = goal.target.ayahs
    val fill by animateFloatAsState(ayahs / total.toFloat(), Motion.enter(), label = "goal")
    val next = Hifz.nextFor(goal, all)
    val pace = Hifz.pace(goal, all, today)
    GlassCard(modifier.fillMaxWidth(), radius = 24.dp, padding = PaddingValues(horizontal = Space.gutter, vertical = Space.l)) {
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).pressable(onClick = onEdit), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.hifz_goal_label), style = Type.overline.copy(color = Nur.gold))
                Text(stringResource(goal.target.title()), style = Type.titleL)
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, stringResource(R.string.hifz_goal_edit), tint = Nur.textTertiary, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.height(Space.m))
        Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.08f))) {
            Box(Modifier.fillMaxWidth(fill.coerceIn(0.02f, 1f)).fillMaxHeight().clip(RoundedCornerShape(50)).background(Brush.horizontalGradient(listOf(Color(0xFFC98A3A), Nur.gold))))
        }
        Spacer(Modifier.height(Space.s))
        Row {
            Text(stringResource(R.string.hifz_goal_ayahs, digits(ayahs), digits(total)), style = Type.caption.copy(color = Nur.textPrimary), modifier = Modifier.weight(1f))
            Text(stringResource(R.string.hifz_goal_surahs, digits(surahs), digits(goal.target.surahs.count())), style = Type.caption)
        }
        Spacer(Modifier.height(Space.xs))
        Text(
            when {
                pace != null -> pluralStringResource(R.plurals.hifz_goal_pace, pace, digits(pace), goal.by!!.format(dates))
                goal.by != null -> stringResource(R.string.hifz_goal_past, goal.by.format(dates))
                else -> stringResource(R.string.hifz_goal_own_pace)
            },
            style = Type.caption.copy(color = Nur.textSecondary),
        )
        if (next != null) {
            val started = all.firstOrNull { it.surah == next }
            Spacer(Modifier.height(Space.m))
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = 0.05f)).padding(horizontal = Space.m, vertical = Space.s),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.hifz_goal_next), style = Type.caption)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(Quran.latinNames[next - 1], style = Type.label, maxLines = 1, modifier = Modifier.weight(1f, fill = false))
                        Spacer(Modifier.width(Space.s))
                        Text(Quran.arabicNames[next - 1], style = Type.bodyM.copy(fontFamily = UthmanicHafs, fontSize = 16.sp, color = Nur.textTertiary), maxLines = 1)
                    }
                }
                Spacer(Modifier.width(Space.s))
                HifzPill(stringResource(if (started != null) R.string.hifz_continue else R.string.hifz_learn_it), gold = true) { onLearn(next) }
            }
        }
    }
}

/**
 * The goal reached, told back like a page from a record: when it began and ended, how long, and
 * how it was kept along the way (reviews held, recited in salah).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HifzReportCard(report: HifzReport, modifier: Modifier, onNext: (() -> Unit)?) {
    GlassCard(modifier.fillMaxWidth(), radius = 24.dp, padding = PaddingValues(horizontal = Space.gutter, vertical = Space.l)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(52.dp).clip(CircleShape).background(Brush.radialGradient(listOf(Color(0xFFFFE3A8), Nur.gold, Color(0xFFC9923F)))),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Rounded.Check, null, tint = Nur.ink, modifier = Modifier.size(28.dp)) }
            Spacer(Modifier.width(Space.m))
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.hifz_report_label), style = Type.overline.copy(color = Nur.gold))
                Text(stringResource(R.string.hifz_report_title, stringResource(report.target.title())), style = Type.titleL)
                Text(stringResource(R.string.hifz_report_dates, report.started.format(dates), report.finished.format(dates)), style = Type.caption)
            }
        }
        Spacer(Modifier.height(Space.l))
        val held = if (report.reviews > 0) report.held * 100 / report.reviews else null
        val stats = listOfNotNull(
            digits(report.days) to pluralStringResource(R.plurals.hifz_report_days, report.days),
            digits(report.surahs) to pluralStringResource(R.plurals.hifz_report_surahs, report.surahs),
            digits(report.ayahs) to pluralStringResource(R.plurals.hifz_total_ayahs, report.ayahs),
            digits(report.reviews) to pluralStringResource(R.plurals.hifz_report_reviews, report.reviews),
            held?.let { stringResource(R.string.hifz_report_percent, digits(it)) to stringResource(R.string.hifz_report_held) },
            digits(report.prayers) to stringResource(R.string.hifz_report_salah),
        )
        stats.chunked(3).forEachIndexed { i, row ->
            if (i > 0) Spacer(Modifier.height(Space.m))
            Row {
                row.forEach { (value, label) ->
                    Column(Modifier.weight(1f)) {
                        Text(value, style = Type.displayM.copy(fontSize = 26.sp, color = if (label == stringResource(R.string.hifz_report_held)) Heard else Nur.textPrimary))
                        Text(label, style = Type.caption, maxLines = 1)
                    }
                }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        if (onNext != null) {
            Spacer(Modifier.height(Space.l))
            PrimaryButton(stringResource(R.string.hifz_goal_new), Modifier.fillMaxWidth(), onClick = onNext)
        }
    }
}

/** Choosing a goal: which surahs, and a day to finish by (or none). */
@Composable
internal fun HifzGoalDialog(current: HifzGoal?, today: LocalDate, onSet: (HifzGoal) -> Unit, onEnd: () -> Unit, onDismiss: () -> Unit) {
    val view = LocalView.current
    var target by remember { mutableStateOf(current?.target ?: Hifz.Target.LAST_TEN) }
    // Months to finish in, or none.
    val choices = listOf<Int?>(null, 3, 6, 12)
    var months by remember { mutableStateOf<Int?>(null) }
    var confirmEnd by remember { mutableStateOf(false) }
    GlassDialog(stringResource(if (current == null) R.string.hifz_goal_set else R.string.hifz_goal_edit), onDismiss) {
        Column(verticalArrangement = Arrangement.spacedBy(Space.s)) {
            Hifz.Target.entries.forEach { t ->
                val on = t == target
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                        .background(if (on) Nur.gold.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.05f))
                        .border(1.dp, if (on) Nur.gold.copy(alpha = 0.5f) else Color.Transparent, RoundedCornerShape(16.dp))
                        .pressable { Haptics.tap(view); target = t }
                        .padding(horizontal = Space.m, vertical = Space.m),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(t.title()), style = Type.label)
                        Text(stringResource(t.span()) + " · " + pluralStringResource(R.plurals.hifz_ayahs, t.ayahs, digits(t.ayahs)), style = Type.caption)
                    }
                    if (on) Icon(Icons.Rounded.Check, null, tint = Nur.gold, modifier = Modifier.size(20.dp))
                }
            }
        }
        Spacer(Modifier.height(Space.l))
        Text(stringResource(R.string.hifz_goal_by), style = Type.label)
        Spacer(Modifier.height(Space.s))
        Row(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
            choices.forEach { m ->
                val on = m == months
                Text(
                    if (m == null) stringResource(R.string.hifz_goal_no_date) else pluralStringResource(R.plurals.hifz_goal_months, m, digits(m)),
                    style = Type.caption.copy(color = if (on) Nur.ink else Nur.textPrimary),
                    textAlign = TextAlign.Center, maxLines = 1,
                    modifier = Modifier.weight(1f).clip(RoundedCornerShape(50))
                        .background(if (on) Nur.gold else Color.White.copy(alpha = 0.08f))
                        .pressable { Haptics.tap(view); months = m }
                        .padding(vertical = 8.dp),
                )
            }
        }
        Spacer(Modifier.height(Space.l))
        PrimaryButton(stringResource(R.string.hifz_goal_save), Modifier.fillMaxWidth()) {
            onSet(HifzGoal(target, current?.takeIf { it.target == target }?.started ?: today, months?.let { today.plusMonths(it.toLong()) }))
        }
        if (current != null) {
            Spacer(Modifier.height(Space.s))
            Text(
                stringResource(if (confirmEnd) R.string.hifz_remove_confirm else R.string.hifz_goal_end),
                style = Type.label.copy(color = if (confirmEnd) Color(0xFFFF8A80) else Nur.textTertiary),
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(50)).pressable { if (confirmEnd) onEnd() else confirmEnd = true }.padding(vertical = Space.s),
            )
        }
    }
}

/**
 * Today's surahs for the prayers. Reciting from memory in salah, after al-Fatihah, is how a
 * memorised surah has always been kept; a tap says it was done, and when its review has come,
 * that is the review.
 */
@Composable
internal fun HifzPrayers(picks: List<Int>, all: List<HifzSurah>, today: LocalDate, modifier: Modifier, onPrayed: (Int) -> Unit) {
    val view = LocalView.current
    GlassCard(modifier.fillMaxWidth().animateContentSize(), radius = 24.dp, padding = PaddingValues(horizontal = Space.gutter, vertical = Space.m)) {
        Text(stringResource(R.string.hifz_prayer_text), style = Type.bodyM)
        picks.forEach { surah ->
            val s = all.firstOrNull { it.surah == surah } ?: return@forEach
            val done = s.prayed == today
            val due = s.due != null && !s.due.isAfter(today)
            Row(Modifier.fillMaxWidth().padding(top = Space.m), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(Quran.latinNames[surah - 1], style = Type.label, maxLines = 1, modifier = Modifier.weight(1f, fill = false))
                        Spacer(Modifier.width(Space.s))
                        Text(Quran.arabicNames[surah - 1], style = Type.bodyM.copy(fontFamily = UthmanicHafs, fontSize = 16.sp, color = Nur.textTertiary), maxLines = 1)
                    }
                    Text(
                        when {
                            done -> stringResource(R.string.hifz_prayer_done)
                            due -> stringResource(R.string.hifz_prayer_counts)
                            s.prayers > 0 -> pluralStringResource(R.plurals.hifz_prayer_times, s.prayers, digits(s.prayers))
                            else -> stringResource(R.string.hifz_prayer_first)
                        },
                        style = Type.caption.copy(color = when { done -> Heard; due -> Nur.gold; else -> Nur.textTertiary }),
                        maxLines = 1,
                    )
                }
                Spacer(Modifier.width(Space.m))
                if (done) {
                    Box(Modifier.size(36.dp).clip(CircleShape).background(Heard.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Check, stringResource(R.string.hifz_prayer_done), tint = Heard, modifier = Modifier.size(20.dp))
                    }
                } else {
                    HifzPill(stringResource(R.string.hifz_prayer_recited), gold = due) { Haptics.confirm(view); onPrayed(surah) }
                }
            }
        }
        Spacer(Modifier.height(Space.m))
        Text(stringResource(R.string.hifz_prayer_hadith), style = Type.caption.copy(fontStyle = FontStyle.Italic, color = Nur.textTertiary))
    }
}

/** Goals reached before, one line each. */
@Composable
internal fun HifzReached(reached: List<HifzReport>, modifier: Modifier, onOpen: (HifzReport) -> Unit) {
    GlassCard(modifier.fillMaxWidth(), radius = 24.dp, padding = PaddingValues(horizontal = Space.gutter, vertical = Space.xs)) {
        reached.asReversed().forEach { r ->
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).pressable { onOpen(r) }.padding(vertical = Space.m),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(Nur.gold))
                Spacer(Modifier.width(Space.m))
                Column(Modifier.weight(1f)) {
                    Text(stringResource(r.target.title()), style = Type.label)
                    Text(stringResource(R.string.hifz_reached_line, r.finished.format(dates), pluralStringResource(R.plurals.hifz_days, r.days, digits(r.days))), style = Type.caption)
                }
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = Nur.textTertiary, modifier = Modifier.size(20.dp))
            }
        }
    }
}

@Composable
internal fun HifzPill(text: String, gold: Boolean, onClick: () -> Unit) {
    Text(
        text,
        style = Type.label.copy(color = if (gold) Nur.ink else Nur.textPrimary),
        maxLines = 1,
        modifier = Modifier
            .pressable(onClick = onClick)
            .clip(RoundedCornerShape(50))
            .background(if (gold) Brush.horizontalGradient(listOf(Color(0xFFE9BE6A), Color(0xFFD29A45))) else Brush.horizontalGradient(listOf(Color.White.copy(alpha = 0.12f), Color.White.copy(alpha = 0.08f))))
            .border(1.dp, if (gold) Color.Transparent else Color.White.copy(alpha = 0.14f), RoundedCornerShape(50))
            .padding(horizontal = 16.dp, vertical = 8.dp),
    )
}
