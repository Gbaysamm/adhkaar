package org.adhkaar.app.ui.quran

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.adhkaar.app.R
import org.adhkaar.app.data.quran.GoalRecord
import org.adhkaar.app.ui.components.GlassCard
import org.adhkaar.app.ui.components.appLocale
import org.adhkaar.app.ui.components.digits
import org.adhkaar.app.ui.components.pressable
import org.adhkaar.app.ui.theme.Motion
import org.adhkaar.app.ui.theme.Nur
import org.adhkaar.app.ui.theme.Space
import org.adhkaar.app.ui.theme.Type
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DecimalStyle

/** How many past goals show before "Show all". */
private const val FIRST = 4

/** The node's centre, from the top of its row: level with the title's first line. */
private val NODE_Y = 11.dp

/**
 * The goals before this one, as a path walked: two tiles with what they add up to (like the ones
 * under Your sky), then a thread through every goal, newest first. A finished goal is a gold seal
 * on the thread; one ended early is an open ring, with a short bar of how far it got.
 */
@Composable
fun GoalHistory(history: List<GoalRecord>, modifier: Modifier = Modifier) {
    var all by rememberSaveable { mutableStateOf(false) }
    val finished = history.count { it.complete }
    val pages = history.sumOf { it.done }
    run {
        GlassCard(modifier.fillMaxWidth(), radius = 24.dp, padding = PaddingValues(start = Space.l, end = Space.gutter, top = Space.m, bottom = Space.s)) {
            // In sum, on one line.
            // Wraps onto a second line where the words run long.
            @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
            androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.l)) {
                Total(digits(finished), pluralStringResource(R.plurals.reading_history_finished, finished), Nur.gold)
                Total(digits(pages), pluralStringResource(R.plurals.reading_history_pages, pages), Nur.textPrimary)
            }
            Spacer(Modifier.height(Space.m))
            val shown = history.take(FIRST)
            val rest = history.drop(FIRST)
            shown.forEachIndexed { i, record ->
                Step(record, first = i == 0, last = i == shown.lastIndex && (rest.isEmpty() || !all), delay = 150 + i * 110)
            }
            AnimatedVisibility(all, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                Column {
                    rest.forEachIndexed { i, record -> Step(record, first = false, last = i == rest.lastIndex, delay = 0) }
                }
            }
            if (rest.isNotEmpty()) {
                Text(
                    if (all) stringResource(R.string.reading_history_fewer) else stringResource(R.string.reading_history_all, digits(history.size)),
                    style = Type.label.copy(color = Nur.gold),
                    modifier = Modifier
                        .padding(start = 36.dp)
                        .clip(RoundedCornerShape(50))
                        .pressable { all = !all }
                        .padding(vertical = Space.s),
                )
            }
        }
    }
}

/** A figure and what it counts, side by side. */
@Composable
private fun Total(value: String, label: String, color: Color) {
    Row {
        Text(value, style = Type.titleL.copy(color = color), modifier = Modifier.alignByBaseline())
        Spacer(Modifier.width(6.dp))
        Text(label, style = Type.caption.copy(color = Nur.textSecondary), maxLines = 1, modifier = Modifier.alignByBaseline())
    }
}

/** One goal on the thread: its name and when it ran, and on the right what came of it. */
@Composable
private fun Step(record: GoalRecord, first: Boolean, last: Boolean, @Suppress("UNUSED_PARAMETER") delay: Int) {
    val dates = range(record.goal.start, record.closed)
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        // The thread, and the goal's mark on it.
        Box(Modifier.width(24.dp).fillMaxHeight()) {
            Canvas(Modifier.fillMaxWidth().fillMaxHeight()) {
                val x = size.width / 2
                val y = NODE_Y.toPx()
                val thread = Color.White.copy(alpha = 0.16f)
                if (!first) drawLine(thread, Offset(x, 0f), Offset(x, y), 1.5.dp.toPx())
                if (!last) drawLine(thread, Offset(x, y), Offset(x, size.height), 1.5.dp.toPx())
            }
            Node(record.complete, Modifier.align(Alignment.TopCenter))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f).padding(bottom = if (last) Space.s else Space.m)) {
            Text(goalTitle(record.goal), style = Type.label, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            Text(dates, style = Type.caption.copy(color = Nur.textTertiary), maxLines = 1)
        }
        Spacer(Modifier.width(Space.s))
        // What came of it: the pages, in gold when finished; how far it got when not.
        Text(
            if (record.complete) pluralStringResource(R.plurals.goal_what_pages, record.done, record.done)
            else digits(record.done) + "/" + digits(record.goal.total),
            style = Type.caption.copy(color = if (record.complete) Nur.gold else Nur.textSecondary),
            maxLines = 1,
            modifier = Modifier.padding(top = 2.dp),
        )
    }
}

/** A gold seal with a tick for a goal finished; an open ring for one ended before it was. Centred on [NODE_Y]. */
@Composable
private fun Node(done: Boolean, modifier: Modifier) {
    Box(modifier.size(NODE_Y * 2), contentAlignment = Alignment.Center) {
        if (done) {
            Box(
                Modifier.size(22.dp).clip(CircleShape)
                    .background(Brush.radialGradient(listOf(Color(0xFFFFE3A8), Nur.gold, Color(0xFFC9923F)))),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Rounded.Check, null, tint = Nur.ink, modifier = Modifier.size(14.dp)) }
        } else {
            Canvas(Modifier.size(14.dp)) {
                drawCircle(Color(0xFF1A1F35), size.minDimension / 2)
                drawCircle(Nur.textTertiary, size.minDimension / 2 - 1.dp.toPx(), style = Stroke(1.5.dp.toPx()))
            }
        }
    }
}

/** "1 Jan – 9 Feb", in the app's language and digits; with the year when it isn't this one. */
@Composable
private fun range(from: LocalDate, to: LocalDate): String {
    val locale = appLocale()
    val thisYear = LocalDate.now().year
    val year = from.year != thisYear || to.year != thisYear
    val f = DateTimeFormatter.ofPattern(if (year) "d MMM yyyy" else "d MMM", locale).withDecimalStyle(DecimalStyle.of(locale))
    return "⁨" + (if (from == to) to.format(f) else from.format(f) + " – " + to.format(f)) + "⁩"
}
