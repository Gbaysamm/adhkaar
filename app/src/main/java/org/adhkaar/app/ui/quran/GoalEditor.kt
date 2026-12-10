package org.adhkaar.app.ui.quran

import org.adhkaar.app.ui.components.digits
import org.adhkaar.app.ui.components.appLocale
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import org.adhkaar.app.R
import org.adhkaar.app.data.MoonSighting
import org.adhkaar.app.data.SettingsStore
import org.adhkaar.app.data.quran.GoalKind
import org.adhkaar.app.data.quran.GoalMath
import org.adhkaar.app.data.quran.GoalSpan
import org.adhkaar.app.data.quran.Mushaf
import org.adhkaar.app.data.quran.Quran
import org.adhkaar.app.data.quran.QuranStore
import org.adhkaar.app.data.quran.ReadingGoal
import org.adhkaar.app.ui.components.GlassIconButton
import org.adhkaar.app.ui.components.GlassSegmented
import org.adhkaar.app.ui.components.Haptics
import org.adhkaar.app.ui.components.PrimaryButton
import org.adhkaar.app.ui.components.glass
import org.adhkaar.app.ui.components.pressable
import org.adhkaar.app.ui.settings.GlassDialog
import org.adhkaar.app.ui.theme.LocalAura
import org.adhkaar.app.ui.theme.Motion
import org.adhkaar.app.ui.theme.Nur
import org.adhkaar.app.ui.theme.Space
import org.adhkaar.app.ui.theme.Type
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import java.util.Locale

/** What a goal is counted in, as the editor offers it. */
private enum class Measure { PAGES, JUZ, PORTIONS, QURAN }

/** When a goal is for; [DAILY] is the habit with no end. */
private enum class When { DAILY, WEEK, MONTH, BEFORE_RAMADAN, RAMADAN, DATE }

/**
 * Sets the reading goal as one sentence: "Read | 5 juz | this month". Each underlined part is
 * tapped to change it, in one control below: a dial for how much, chips for when. The pace it
 * asks for reads under the sentence as it's shaped.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GoalEditor(onDismiss: () -> Unit, onStarted: () -> Unit = onDismiss) {
    val context = LocalContext.current
    val view = LocalView.current
    val store = remember { QuranStore.get(context) }
    val mushaf = remember { Mushaf.get(context) }
    val current by store.goal.collectAsState()
    val today = remember { LocalDate.now() }
    val ramadan = remember {
        val settings = SettingsStore.get(context).current
        GoalMath.ramadan(today) { MoonSighting.hijriFor(context, it, settings).month }
    }
    val inRamadan = ramadan != null && today >= ramadan.start

    // The draft, from the goal there is.
    var measure by rememberSaveable {
        mutableStateOf(
            when (current.kind) {
                GoalKind.DAILY -> if (current.amount % ReadingGoal.PAGES_PER_JUZ == 0) Measure.JUZ else Measure.PAGES
                GoalKind.PAGES -> Measure.PAGES
                GoalKind.JUZ -> Measure.JUZ
                GoalKind.PORTIONS -> Measure.PORTIONS
                GoalKind.KHATM -> Measure.QURAN
            },
        )
    }
    var pages by rememberSaveable { mutableIntStateOf(if (current.kind == GoalKind.DAILY || current.kind == GoalKind.PAGES) current.amount else 2) }
    var juz by rememberSaveable {
        mutableIntStateOf(
            when (current.kind) {
                GoalKind.JUZ -> current.amount
                GoalKind.DAILY -> (current.amount / ReadingGoal.PAGES_PER_JUZ).coerceAtLeast(1)
                else -> 1
            },
        )
    }
    var times by rememberSaveable { mutableIntStateOf(if (current.kind == GoalKind.KHATM) current.amount else 1) }
    var whenOf by rememberSaveable {
        mutableStateOf(
            when (current.span) {
                null -> When.DAILY
                GoalSpan.WEEK -> When.WEEK
                GoalSpan.MONTH -> When.MONTH
                GoalSpan.BEFORE_RAMADAN -> When.BEFORE_RAMADAN
                GoalSpan.RAMADAN -> When.RAMADAN
                GoalSpan.DATE -> When.DATE
            },
        )
    }
    var portions by remember { mutableStateOf(Portions(current.surahs, current.juz, current.hizb)) }
    var date by rememberSaveable { mutableStateOf(current.end?.takeIf { current.span == GoalSpan.DATE } ?: today.plusDays(29)) }
    // Which part of the sentence the control below is for: 0 what, 1 when.
    var part by rememberSaveable { mutableIntStateOf(0) }
    var picking by rememberSaveable { mutableStateOf(false) }
    var dating by rememberSaveable { mutableStateOf(false) }

    val options = buildList {
        if (measure == Measure.PAGES || measure == Measure.JUZ) add(When.DAILY)
        add(When.WEEK)
        add(When.MONTH)
        if (ramadan != null && !inRamadan) add(When.BEFORE_RAMADAN)
        if (ramadan != null) add(When.RAMADAN)
        add(When.DATE)
    }
    val chosenWhen = if (whenOf in options) whenOf else When.MONTH
    val daily = chosenWhen == When.DAILY
    val range = when (measure) {
        Measure.PAGES -> if (daily) 1..40 else 1..Quran.PAGES
        Measure.JUZ -> if (daily) 1..10 else 1..30
        else -> 1..10
    }
    val amount = when (measure) {
        Measure.PAGES -> pages
        Measure.JUZ -> juz
        Measure.QURAN -> times
        Measure.PORTIONS -> portions.count
    }.coerceIn(range)
    val (start, end) = when (chosenWhen) {
        When.DAILY -> today to today
        When.WEEK -> today to today.plusDays(6)
        When.MONTH -> today to today.plusMonths(1).minusDays(1)
        When.BEFORE_RAMADAN -> today to ramadan!!.start.minusDays(1)
        When.RAMADAN -> maxOf(today, ramadan!!.start) to ramadan.endInclusive
        When.DATE -> today to date
    }
    val span = when (chosenWhen) {
        When.DAILY -> null
        When.WEEK -> GoalSpan.WEEK
        When.MONTH -> GoalSpan.MONTH
        When.BEFORE_RAMADAN -> GoalSpan.BEFORE_RAMADAN
        When.RAMADAN -> GoalSpan.RAMADAN
        When.DATE -> GoalSpan.DATE
    }
    val draft = when {
        daily -> ReadingGoal.daily(if (measure == Measure.JUZ) amount * ReadingGoal.PAGES_PER_JUZ else amount, today)
        measure == Measure.PAGES -> ReadingGoal(GoalKind.PAGES, amount, start, end, span)
        measure == Measure.JUZ -> ReadingGoal(GoalKind.JUZ, amount, start, end, span)
        measure == Measure.QURAN -> ReadingGoal(GoalKind.KHATM, amount, start, end, span)
        else -> ReadingGoal(GoalKind.PORTIONS, portions.count, start, end, span, portions.surahs, portions.ranges(mushaf), portions.juz, portions.hizb)
    }
    val ready = measure != Measure.PORTIONS || !portions.isEmpty()

    if (picking) PortionPicker(portions, onDismiss = { picking = false }) { p ->
        portions = p
        picking = false
    }
    if (dating) DateDialog(date, today.plusDays(1), onDismiss = { dating = false }) { d ->
        date = d
        whenOf = When.DATE
        dating = false
    }

    GlassDialog(stringResource(R.string.goal_title), onDismiss) {
        Column(Modifier.animateContentSize(Motion.move())) {
            // The sentence.
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(stringResource(R.string.goal_read), style = Type.displayM.copy(color = Nur.textTertiary))
                Token(whatText(measure, amount, portions), part == 0) {
                    part = 0
                    if (measure == Measure.PORTIONS && portions.isEmpty()) picking = true
                }
                Token(whenText(chosenWhen, date), part == 1) { part = 1 }
            }
            Spacer(Modifier.height(Space.s))
            Pace(draft, start, end, today, ready)

            Spacer(Modifier.height(Space.l))
            // The control for the part being changed.
            AnimatedContent(
                part,
                transitionSpec = {
                    val forward = targetState > initialState
                    (slideInHorizontally(Motion.move()) { if (forward) it / 4 else -it / 4 } + fadeIn(tween(220)))
                        .togetherWith(slideOutHorizontally(Motion.move()) { if (forward) -it / 4 else it / 4 } + fadeOut(tween(120)))
                },
                label = "part",
            ) { p ->
                if (p == 0) {
                    Column {
                        val measures = Measure.entries
                        GlassSegmented(
                            listOf(R.string.goal_unit_pages, R.string.goal_unit_juz, R.string.goal_unit_portions, R.string.goal_unit_quran).map { stringResource(it) },
                            measures.indexOf(measure),
                        ) { i ->
                            measure = measures[i]
                            if (measure == Measure.PORTIONS && portions.isEmpty()) picking = true
                        }
                        Spacer(Modifier.height(Space.m))
                        if (measure == Measure.PORTIONS) {
                            PortionsRow(portions) { picking = true }
                        } else {
                            NumberDial("${measure.name}${range.last}", amount, range) { n ->
                                when (measure) {
                                    Measure.PAGES -> pages = n
                                    Measure.JUZ -> juz = n
                                    else -> times = n
                                }
                            }
                        }
                    }
                } else {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.s), verticalArrangement = Arrangement.spacedBy(Space.s)) {
                        options.forEach { w ->
                            Chip(if (w == When.DATE && chosenWhen != When.DATE) stringResource(R.string.goal_when_pick_date) else whenText(w, date), w == chosenWhen) {
                                if (w == When.DATE) dating = true else whenOf = w
                            }
                        }
                    }
                }
            }

            val same = current.kind == draft.kind && current.amount == draft.amount && current.end == draft.end &&
                current.surahs == draft.surahs && current.juz == draft.juz && current.hizb == draft.hizb
            if (current.kind != GoalKind.DAILY && !same) {
                Spacer(Modifier.height(Space.m))
                Text(stringResource(R.string.goal_replaces, goalTitle(current)), style = Type.caption)
            }
        }
        Spacer(Modifier.height(Space.l))
        PrimaryButton(stringResource(R.string.goal_start), Modifier.fillMaxWidth(), enabled = ready) {
            if (!ready) return@PrimaryButton
            store.setGoal(draft, today)
            Haptics.success(view)
            onStarted()
        }
        if (current.kind != GoalKind.DAILY) {
            Text(
                stringResource(R.string.goal_end),
                style = Type.label.copy(color = Nur.textSecondary),
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = Space.s)
                    .clip(RoundedCornerShape(50))
                    .pressable(haptic = false) {
                        store.endGoal(today)
                        Haptics.confirm(view)
                        onStarted()
                    }
                    .padding(vertical = 12.dp),
            )
        }
    }
}

/** A part of the sentence that can be changed: in the accent over a dotted line; lit when it's the one being changed. */
@Composable
private fun Token(text: String, active: Boolean, onClick: () -> Unit) {
    val view = LocalView.current
    val accent = LocalAura.current.accent
    val glow by animateFloatAsState(if (active) 1f else 0f, tween(220), label = "token")
    AnimatedContent(
        text,
        transitionSpec = {
            (slideInVertically(Motion.move()) { it / 3 } + fadeIn(tween(200))).togetherWith(slideOutVertically(Motion.move()) { -it / 3 } + fadeOut(tween(120)))
        },
        label = "tokenText",
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(accent.copy(alpha = 0.12f * glow))
            .pressable(haptic = false) {
                Haptics.tick(view)
                onClick()
            }
            .padding(horizontal = 4.dp)
            .drawBehind {
                val y = size.height - 3.dp.toPx()
                drawLine(
                    accent.copy(alpha = 0.35f + 0.65f * glow), Offset(0f, y), Offset(size.width, y), strokeWidth = 1.5.dp.toPx(),
                    pathEffect = if (active) null else PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx())),
                )
            },
    ) { t ->
        Text(t, style = Type.displayM.copy(color = accent))
    }
}

/** The pace the draft asks for, or what's still missing. */
@Composable
private fun Pace(draft: ReadingGoal, start: LocalDate, end: LocalDate, today: LocalDate, ready: Boolean) {
    val text = when {
        !ready -> stringResource(R.string.goal_pace_pick)
        draft.kind == GoalKind.DAILY -> stringResource(R.string.goal_pace_daily)
        else -> {
            val pace = GoalMath.pace(draft.total, start, end)
            pluralStringResource(R.plurals.goal_pace, pace, pace, longDate(end)) +
                if (start > today) "\n" + stringResource(R.string.goal_starts_on, longDate(start)) else ""
        }
    }
    AnimatedContent(text, transitionSpec = { fadeIn(tween(220)).togetherWith(fadeOut(tween(120))) }, label = "pace") { t ->
        Text(t, style = Type.bodyM)
    }
}

/** The portions chosen, and a way to change them. */
@Composable
private fun PortionsRow(portions: Portions, onChoose: () -> Unit) {
    val accent = LocalAura.current.accent
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            if (portions.isEmpty()) stringResource(R.string.goal_portions_hint) else portionNames(portions),
            style = Type.bodyM, maxLines = 2, modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(Space.m))
        Box(
            Modifier
                .height(36.dp)
                .pressable(haptic = true, shape = RoundedCornerShape(50), onClick = onChoose)
                .glass(RoundedCornerShape(50), level = 2)
                .padding(horizontal = 16.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(stringResource(R.string.goal_portions_choose), style = Type.label.copy(color = accent))
        }
    }
}

/**
 * A row of numbers that scrolls under a fixed centre, like a dial: the one in the middle is the
 * value, and each number passing the centre ticks. Tapping a number brings it to the middle.
 */
@Composable
private fun NumberDial(key: String, value: Int, range: IntRange, onChange: (Int) -> Unit) {
    val view = LocalView.current
    val accent = LocalAura.current.accent
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val itemWidth = 52.dp
    val state = remember(key) { LazyListState(firstVisibleItemIndex = value - range.first) }
    val centred = remember(key) { mutableIntStateOf(value) }
    LaunchedEffect(state) {
        val itemPx = with(density) { itemWidth.toPx() }
        snapshotFlow { state.firstVisibleItemIndex + if (state.firstVisibleItemScrollOffset > itemPx / 2) 1 else 0 }
            .distinctUntilChanged()
            .collect { i ->
                val n = (range.first + i).coerceIn(range)
                if (n != centred.intValue) {
                    centred.intValue = n
                    Haptics.tick(view)
                    onChange(n)
                }
            }
    }
    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .height(64.dp)
            .glass(RoundedCornerShape(20.dp))
            // The numbers fade toward the edges.
            .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
            .drawWithContent {
                drawContent()
                drawRect(
                    Brush.horizontalGradient(0f to Color.Transparent, 0.3f to Color.Black, 0.7f to Color.Black, 1f to Color.Transparent),
                    blendMode = BlendMode.DstIn,
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        val side = (maxWidth - itemWidth) / 2
        // The centre, marked by a soft lens.
        Box(Modifier.size(itemWidth, 48.dp).clip(RoundedCornerShape(14.dp)).background(accent.copy(alpha = 0.14f)))
        LazyRow(
            state = state,
            flingBehavior = rememberSnapFlingBehavior(state),
            contentPadding = PaddingValues(horizontal = side),
            modifier = Modifier.fillMaxWidth(),
        ) {
            items(range.count()) { i ->
                val n = range.first + i
                val on = n == centred.intValue
                val color by animateColorAsState(if (on) accent else Nur.textTertiary, tween(150), label = "dialNum")
                val size by animateFloatAsState(if (on) 26f else 18f, tween(150), label = "dialSize")
                Box(
                    Modifier
                        .width(itemWidth)
                        .height(64.dp)
                        .pressable(haptic = false, ripple = false) { scope.launch { state.animateScrollToItem(i) } },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(digits(n), style = Type.stat.copy(fontSize = size.sp, color = color))
                }
            }
        }
    }
}

/** A choice among several, as a glass chip that lights up in the accent when chosen. */
@Composable
private fun Chip(label: String, selected: Boolean, onClick: () -> Unit) {
    val view = LocalView.current
    val accent = LocalAura.current.accent
    val fill by animateColorAsState(if (selected) accent.copy(alpha = 0.22f) else Color.Transparent, tween(220), label = "chipFill")
    val ink by animateColorAsState(if (selected) Nur.textPrimary else Nur.textSecondary, tween(220), label = "chipInk")
    Box(
        Modifier
            .height(36.dp)
            .pressable(haptic = false, shape = RoundedCornerShape(50)) {
                Haptics.tick(view)
                onClick()
            }
            .glass(RoundedCornerShape(50), level = if (selected) 2 else 1)
            .background(fill)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = Type.label, color = ink, maxLines = 1)
    }
}

/**
 * A day to finish by: a month of days, moved through with the arrows. Days before [min] can't be
 * chosen. Drawn in glass, at the width of the app's dialogs.
 */
@Composable
private fun DateDialog(initial: LocalDate, min: LocalDate, onDismiss: () -> Unit, onConfirm: (LocalDate) -> Unit) {
    val view = LocalView.current
    val accent = LocalAura.current.accent
    val locale = Locale.getDefault()
    val firstDay = WeekFields.of(locale).firstDayOfWeek
    var picked by remember { mutableStateOf(maxOf(initial, min)) }
    var month by remember { mutableStateOf(YearMonth.from(picked)) }
    val earliest = YearMonth.from(min)
    GlassDialog(stringResource(R.string.goal_choose_date), onDismiss) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            GlassIconButton(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, "", tint = if (month > earliest) Nur.textPrimary else Nur.textDisabled) {
                if (month > earliest) {
                    Haptics.tick(view)
                    month = month.minusMonths(1)
                } else {
                    Haptics.reject(view)
                }
            }
            Text(
                month.format(DateTimeFormatter.ofPattern("LLLL yyyy", locale)),
                style = Type.titleM, textAlign = TextAlign.Center, modifier = Modifier.weight(1f),
            )
            GlassIconButton(Icons.AutoMirrored.Rounded.KeyboardArrowRight, "") {
                Haptics.tick(view)
                month = month.plusMonths(1)
            }
        }
        Spacer(Modifier.height(Space.s))
        Row {
            (0 until 7).forEach { i ->
                Text(
                    firstDay.plus(i.toLong()).getDisplayName(TextStyle.NARROW, locale),
                    style = Type.caption, textAlign = TextAlign.Center, modifier = Modifier.weight(1f),
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        AnimatedContent(
            month,
            transitionSpec = {
                val forward = targetState > initialState
                (slideInHorizontally(Motion.move()) { if (forward) it / 3 else -it / 3 } + fadeIn(tween(200)))
                    .togetherWith(slideOutHorizontally(Motion.move()) { if (forward) -it / 3 else it / 3 } + fadeOut(tween(120)))
            },
            label = "month",
        ) { m ->
            val lead = (m.atDay(1).dayOfWeek.value - firstDay.value + 7) % 7
            val cells = lead + m.lengthOfMonth()
            Column {
                (0 until (cells + 6) / 7).forEach { row ->
                    Row {
                        (0 until 7).forEach { col ->
                            val n = row * 7 + col - lead + 1
                            val day = if (n in 1..m.lengthOfMonth()) m.atDay(n) else null
                            DayCell(day, day == picked, day != null && day >= min, accent, Modifier.weight(1f)) {
                                if (day != null) {
                                    Haptics.tick(view)
                                    picked = day
                                }
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(Space.l))
        PrimaryButton(stringResource(R.string.goal_set_date), Modifier.fillMaxWidth(), icon = null) { onConfirm(picked) }
    }
}

@Composable
private fun DayCell(day: LocalDate?, selected: Boolean, enabled: Boolean, accent: Color, modifier: Modifier, onClick: () -> Unit) {
    val fill by animateColorAsState(if (selected) accent else Color.Transparent, tween(180), label = "dayFill")
    Box(modifier.aspectRatio(1f).padding(2.dp), contentAlignment = Alignment.Center) {
        if (day != null) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(CircleShape)
                    .background(fill)
                    .then(if (enabled) Modifier.pressable(haptic = false, shape = CircleShape, onClick = onClick) else Modifier),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "${day.dayOfMonth}",
                    style = Type.label.copy(fontFeatureSettings = "tnum"),
                    color = when {
                        selected -> Nur.ink
                        enabled -> Nur.textPrimary
                        else -> Nur.textDisabled
                    },
                )
            }
        }
    }
}

@Composable
private fun whatText(measure: Measure, amount: Int, portions: Portions): String = when (measure) {
    Measure.PAGES -> pluralStringResource(R.plurals.goal_what_pages, amount, amount)
    Measure.JUZ -> pluralStringResource(R.plurals.goal_what_juz, amount, amount)
    Measure.QURAN -> if (amount == 1) stringResource(R.string.goal_what_quran_once) else stringResource(R.string.goal_what_quran, amount)
    Measure.PORTIONS -> when {
        portions.isEmpty() -> stringResource(R.string.goal_what_portions_none)
        portions.count <= 2 -> portionNames(portions)
        else -> pluralStringResource(R.plurals.goal_what_portions, portions.count, portions.count)
    }
}

@Composable
private fun whenText(w: When, date: LocalDate): String = when (w) {
    When.DAILY -> stringResource(R.string.goal_when_daily)
    When.WEEK -> stringResource(R.string.goal_when_week)
    When.MONTH -> stringResource(R.string.goal_when_month)
    When.BEFORE_RAMADAN -> stringResource(R.string.goal_when_before_ramadan)
    When.RAMADAN -> stringResource(R.string.goal_when_ramadan)
    When.DATE -> stringResource(R.string.goal_when_date, shortDate(date))
}

/** "Al-Kahf, Juz 30, Hizb 59". */
@Composable
fun portionNames(p: Portions): String =
    (p.surahs.map { Quran.latinNames[it - 1] } + p.juz.map { stringResource(R.string.quran_juz_n, it) } + p.hizb.map { stringResource(R.string.portion_hizb_n, it) })
        .joinToString(", ")

/** A goal's name: "5 pages a day", "3 juz", "The whole Qur'an 2×". */
@Composable
fun goalName(goal: ReadingGoal): String = when (goal.kind) {
    GoalKind.DAILY ->
        if (goal.amount % ReadingGoal.PAGES_PER_JUZ == 0) {
            val n = goal.amount / ReadingGoal.PAGES_PER_JUZ
            pluralStringResource(R.plurals.goal_name_juz_daily, n, n)
        } else {
            pluralStringResource(R.plurals.goal_name_daily, goal.amount, goal.amount)
        }
    GoalKind.PAGES -> pluralStringResource(R.plurals.goal_what_pages, goal.amount, goal.amount)
    GoalKind.JUZ -> pluralStringResource(R.plurals.goal_what_juz, goal.amount, goal.amount)
    GoalKind.KHATM -> (if (goal.amount == 1) stringResource(R.string.goal_what_quran_once) else stringResource(R.string.goal_what_quran, goal.amount))
        .replaceFirstChar { it.uppercase() }
    GoalKind.PORTIONS -> Portions(goal.surahs, goal.juz, goal.hizb).let {
        if (it.count <= 2) portionNames(it) else pluralStringResource(R.plurals.goal_what_portions, it.count, it.count)
    }
}

/** A goal's name and when it's for: "3 juz · in Ramadan". */
@Composable
fun goalTitle(goal: ReadingGoal): String {
    val name = goalName(goal)
    val w = when (goal.span) {
        null -> return name
        GoalSpan.WEEK -> When.WEEK
        GoalSpan.MONTH -> When.MONTH
        GoalSpan.BEFORE_RAMADAN -> When.BEFORE_RAMADAN
        GoalSpan.RAMADAN -> When.RAMADAN
        GoalSpan.DATE -> When.DATE
    }
    return stringResource(R.string.goal_named, name, whenText(w, goal.end ?: goal.start))
}

private fun shortDate(d: LocalDate): String = d.format(DateTimeFormatter.ofPattern("d MMM", Locale.getDefault()))

private fun longDate(d: LocalDate): String = d.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))
