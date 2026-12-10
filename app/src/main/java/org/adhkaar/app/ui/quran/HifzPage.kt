package org.adhkaar.app.ui.quran

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import org.adhkaar.app.R
import org.adhkaar.app.data.quran.Hifz
import org.adhkaar.app.data.quran.HifzReport
import org.adhkaar.app.data.quran.HifzStore
import org.adhkaar.app.data.quran.HifzSurah
import org.adhkaar.app.data.quran.Mushaf
import org.adhkaar.app.data.quran.Quran
import org.adhkaar.app.ui.components.AuraBackground
import org.adhkaar.app.ui.components.GlassCard
import org.adhkaar.app.ui.components.GlassIconButton
import org.adhkaar.app.ui.components.GlassSwitch
import org.adhkaar.app.ui.components.Haptics
import org.adhkaar.app.ui.components.PrimaryButton
import org.adhkaar.app.ui.components.SecondaryButton
import org.adhkaar.app.ui.components.digits
import org.adhkaar.app.ui.components.entrance
import org.adhkaar.app.ui.components.pressable
import org.adhkaar.app.ui.settings.GlassDialog
import org.adhkaar.app.ui.theme.Nur
import org.adhkaar.app.ui.theme.Space
import org.adhkaar.app.ui.theme.Type
import org.adhkaar.app.ui.theme.UthmanicHafs
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** The surahs suggested to begin with: the Opening, and the last three. */
private val STARTERS = listOf(1, 114, 113, 112)

/**
 * Memorisation, behind its card on the Qur'an tab: what is due for review today, what is being
 * learned, and the archive of every surah memorised, each with how firmly it is held and when it
 * comes back. Learning and reviewing open over the page.
 */
@Composable
fun HifzPage(onBack: () -> Unit, onRead: (page: Int) -> Unit) {
    val context = LocalContext.current
    val store = remember { HifzStore.get(context) }
    val mushaf = remember { Mushaf.get(context) }
    val all by store.surahs.collectAsState()
    val reminder by store.reminder.collectAsState()
    val today = LocalDate.now()
    val due = Hifz.due(all, today)
    val learning = all.filter { !it.done }
    val memorised = all.filter { it.done }.sortedBy { it.surah }
    val goal by store.goal.collectAsState()
    val reached by store.reached.collectAsState()
    val report = goal?.let { Hifz.report(it, all) }
    // Chosen once a day; asked again as surahs are memorised or recited.
    val picks = remember(all) { store.forPrayer(today) }

    var learn by rememberSaveable { mutableStateOf<Int?>(null) }
    var review by rememberSaveable { mutableStateOf<Int?>(null) }
    var picking by rememberSaveable { mutableStateOf(false) }
    var adding by rememberSaveable { mutableStateOf<Int?>(null) }
    var details by rememberSaveable { mutableStateOf<Int?>(null) }
    var goalEditing by rememberSaveable { mutableStateOf(false) }
    var pastReport by remember { mutableStateOf<HifzReport?>(null) }
    BackHandler(learn == null && review == null && !picking, onBack = onBack)
    BackHandler(picking && learn == null) { picking = false }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(Modifier.padding(horizontal = Space.iconEdge, vertical = Space.xs)) {
            GlassIconButton(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.setup_back), onClick = onBack)
        }
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = Space.gutter).navigationBarsPadding().padding(bottom = Space.xl),
            verticalArrangement = Arrangement.spacedBy(Space.m),
        ) {
            Column(Modifier.padding(top = Space.s, bottom = Space.s)) {
                Text(stringResource(R.string.hifz_title), style = Type.displayL)
                Spacer(Modifier.height(Space.s))
                Text(stringResource(R.string.hifz_subtitle), style = Type.bodyL)
            }

            if (all.isEmpty()) {
                // Nothing yet: where to begin.
                GlassCard(Modifier.fillMaxWidth().entrance(0), radius = 24.dp) {
                    Text(stringResource(R.string.hifz_empty_title), style = Type.titleL)
                    Spacer(Modifier.height(Space.xs))
                    Text(stringResource(R.string.hifz_empty_text), style = Type.bodyM)
                    Spacer(Modifier.height(Space.m))
                    Row(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                        STARTERS.forEach { s -> Starter(s, Modifier.weight(1f)) { adding = s } }
                    }
                }
            } else {
                Totals(memorised, Modifier.entrance(0))
            }

            // The goal: under way, reached (its report), or an invitation to set one.
            val g = goal
            when {
                report != null -> HifzReportCard(report, Modifier.entrance(1)) { store.close(report); goalEditing = true }
                g != null -> HifzGoalCard(g, all, today, Modifier.entrance(1), onEdit = { goalEditing = true }) { s ->
                    if (store.of(s) == null) store.put(Hifz.start(s, false, LocalDate.now()))
                    learn = s
                }
                else -> HifzGoalInvite(Modifier.entrance(1)) { goalEditing = true }
            }

            // To review today.
            if (due.isNotEmpty()) {
                SectionTitle(stringResource(R.string.hifz_due))
                GlassCard(Modifier.fillMaxWidth().entrance(1), radius = 24.dp, padding = PaddingValues(horizontal = Space.gutter, vertical = Space.xs)) {
                    due.forEachIndexed { i, s ->
                        if (i > 0) Hairline()
                        val late = -(Hifz.daysUntil(s, today) ?: 0)
                        SurahLine(
                            s.surah,
                            if (late <= 0) stringResource(R.string.hifz_due_today) else pluralStringResource(R.plurals.hifz_due_late, late, digits(late)),
                            Nur.gold,
                            // Recited from memory in a prayer today: that is the review too.
                            link = stringResource(R.string.hifz_due_in_salah) to { store.of(s.surah)?.let { store.put(Hifz.prayed(it, LocalDate.now())) } },
                        ) { HifzPill(stringResource(R.string.hifz_review), gold = true) { review = s.surah } }
                    }
                }
            }

            // In today's prayers.
            if (picks.isNotEmpty()) {
                SectionTitle(stringResource(R.string.hifz_prayer_title))
                HifzPrayers(picks, all, today, Modifier.entrance(2)) { s -> store.of(s)?.let { store.put(Hifz.prayed(it, LocalDate.now())) } }
            }

            // Being learned.
            if (learning.isNotEmpty()) {
                SectionTitle(stringResource(R.string.hifz_learning))
                GlassCard(Modifier.fillMaxWidth().entrance(2), radius = 24.dp, padding = PaddingValues(horizontal = Space.gutter, vertical = Space.xs)) {
                    learning.forEachIndexed { i, s ->
                        if (i > 0) Hairline()
                        SurahLine(
                            s.surah,
                            stringResource(R.string.hifz_learned_of, digits(s.learned), digits(s.ayahs)),
                            Nur.textTertiary,
                            fraction = s.learned / s.ayahs.toFloat(),
                        ) { HifzPill(stringResource(R.string.hifz_continue), gold = false) { learn = s.surah } }
                    }
                }
            }

            // The archive.
            if (memorised.isNotEmpty()) {
                SectionTitle(stringResource(R.string.hifz_archive))
                Archive(memorised, today, Modifier.entrance(3)) { details = it }
            }

            if (reached.isNotEmpty()) {
                SectionTitle(stringResource(R.string.hifz_reached))
                HifzReached(reached, Modifier.entrance(4)) { pastReport = it }
            }

            SecondaryButton(stringResource(R.string.hifz_add), Modifier.fillMaxWidth()) { picking = true }

            // How it works, until the first surah is held.
            if (all.none { it.done }) {
                SectionTitle(stringResource(R.string.hifz_how_title))
                GlassCard(Modifier.fillMaxWidth().entrance(4), radius = 24.dp, padding = PaddingValues(horizontal = Space.gutter, vertical = Space.m)) {
                    listOf(R.string.hifz_how_1, R.string.hifz_how_2, R.string.hifz_how_3).forEachIndexed { i, res ->
                        if (i > 0) Spacer(Modifier.height(Space.m))
                        Row {
                            Box(Modifier.size(24.dp).clip(CircleShape).background(Nur.gold.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                                Text(digits(i + 1), style = Type.caption.copy(color = Nur.gold))
                            }
                            Spacer(Modifier.width(Space.m))
                            Text(stringResource(res), style = Type.bodyM, modifier = Modifier.weight(1f).padding(top = 2.dp))
                        }
                    }
                }
            }

            if (all.isNotEmpty()) {
                GlassCard(Modifier.fillMaxWidth(), radius = 24.dp, padding = PaddingValues(horizontal = Space.gutter, vertical = Space.m)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.hifz_reminder), style = Type.label)
                            Text(stringResource(R.string.hifz_reminder_hint), style = Type.caption)
                        }
                        Spacer(Modifier.width(Space.m))
                        GlassSwitch(reminder, { store.setReminder(it) })
                    }
                }
            }
        }
    }

    // Choosing a surah to add, over the page.
    AnimatedVisibility(picking, enter = slideInVertically { it / 4 } + fadeIn(), exit = slideOutVertically { it / 4 } + fadeOut()) {
        AuraBackground(Modifier.fillMaxSize()) {
            SurahPicker(all, onClose = { picking = false }) { adding = it }
        }
    }
    adding?.let { s ->
        GlassDialog(Quran.latinNames[s - 1], onDismiss = { adding = null }) {
            Text(Quran.arabicNames[s - 1], style = Type.bodyL.copy(fontFamily = UthmanicHafs, fontSize = 28.sp, color = Nur.gold), modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
            Spacer(Modifier.height(Space.xs))
            Text(pluralStringResource(R.plurals.hifz_ayahs, Quran.ayahCounts[s - 1], digits(Quran.ayahCounts[s - 1])), style = Type.bodyM, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
            Spacer(Modifier.height(Space.l))
            PrimaryButton(stringResource(R.string.hifz_learn_it), Modifier.fillMaxWidth()) {
                store.put(store.of(s)?.takeIf { !it.done } ?: Hifz.start(s, false, LocalDate.now()))
                adding = null
                picking = false
                learn = s
            }
            Spacer(Modifier.height(Space.s))
            SecondaryButton(stringResource(R.string.hifz_know_it), Modifier.fillMaxWidth()) {
                store.put(Hifz.start(s, true, LocalDate.now()))
                adding = null
                picking = false
            }
        }
    }
    details?.let { surah ->
        val s = all.firstOrNull { it.surah == surah }
        if (s == null) details = null else SurahDetails(s, today,
            onReview = { details = null; review = surah },
            onRead = { details = null; onRead(mushaf.pageOfSurah(surah)) },
            onRemove = { store.remove(surah); details = null },
            onDismiss = { details = null },
        )
    }

    if (goalEditing) HifzGoalDialog(
        goal, today,
        onSet = { store.setGoal(it); goalEditing = false },
        onEnd = { store.setGoal(null); goalEditing = false },
        onDismiss = { goalEditing = false },
    )
    pastReport?.let { r ->
        androidx.compose.ui.window.Dialog(onDismissRequest = { pastReport = null }) { HifzReportCard(r, Modifier, null) }
    }

    // Learning and reviewing rise over everything.
    AnimatedVisibility(learn != null, enter = slideInVertically { it / 3 } + fadeIn(), exit = slideOutVertically { it / 3 } + fadeOut()) {
        var last by remember { mutableStateOf(1) }
        learn?.let { last = it }
        AuraBackground(Modifier.fillMaxSize()) { androidx.compose.runtime.key(last) { HifzLearn(last) { learn = null } } }
    }
    AnimatedVisibility(review != null, enter = slideInVertically { it / 3 } + fadeIn(), exit = slideOutVertically { it / 3 } + fadeOut()) {
        var last by remember { mutableStateOf(1) }
        review?.let { last = it }
        AuraBackground(Modifier.fillMaxSize()) { androidx.compose.runtime.key(last) { HifzReview(last) { review = null } } }
    }
}

@Composable
private fun Hairline() = Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.07f)))

/** What is held, on one line: surahs memorised and the ayahs in them. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Totals(memorised: List<HifzSurah>, modifier: Modifier) {
    val ayahs = memorised.sumOf { it.ayahs }
    FlowRow(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.l)) {
        Row {
            Text(digits(memorised.size), style = Type.displayM.copy(color = Nur.gold), modifier = Modifier.alignByBaseline())
            Spacer(Modifier.width(6.dp))
            Text(pluralStringResource(R.plurals.hifz_total_surahs, memorised.size), style = Type.bodyM, modifier = Modifier.alignByBaseline())
        }
        Row {
            Text(digits(ayahs), style = Type.displayM, modifier = Modifier.alignByBaseline())
            Spacer(Modifier.width(6.dp))
            Text(pluralStringResource(R.plurals.hifz_total_ayahs, ayahs), style = Type.bodyM, modifier = Modifier.alignByBaseline())
        }
    }
}

/** A surah on a list: its name in both scripts, a line beneath, an action at the end. */
@Composable
private fun SurahLine(surah: Int, line: String, lineColor: Color, fraction: Float? = null, link: Pair<String, () -> Unit>? = null, action: @Composable () -> Unit) {
    val view = LocalView.current
    Row(Modifier.fillMaxWidth().padding(vertical = Space.m), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(Quran.latinNames[surah - 1], style = Type.label, maxLines = 1, modifier = Modifier.weight(1f, fill = false))
                Spacer(Modifier.width(Space.s))
                Text(Quran.arabicNames[surah - 1], style = Type.bodyM.copy(fontFamily = UthmanicHafs, fontSize = 16.sp, color = Nur.textTertiary), maxLines = 1)
            }
            Text(line, style = Type.caption.copy(color = lineColor), maxLines = 1)
            if (link != null) {
                Text(
                    link.first,
                    style = Type.caption.copy(color = Nur.textSecondary, textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline),
                    maxLines = 1,
                    modifier = Modifier.padding(top = 2.dp).clip(RoundedCornerShape(6.dp)).pressable { Haptics.confirm(view); link.second() }.padding(vertical = 2.dp),
                )
            }
            if (fraction != null) {
                Spacer(Modifier.height(6.dp))
                Box(Modifier.width(120.dp).height(4.dp).clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.08f))) {
                    Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).fillMaxHeight().clip(RoundedCornerShape(50)).background(Nur.gold))
                }
            }
        }
        Spacer(Modifier.width(Space.m))
        action()
    }
}

/** A short surah to begin with: its name in its script over its Latin name. */
@Composable
private fun Starter(surah: Int, modifier: Modifier, onClick: () -> Unit) {
    // Raised and edged like a key, with "Learn it" so it says what a tap does.
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier
            .pressable(onClick = onClick)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.12f), Color.White.copy(alpha = 0.05f))))
            .border(1.dp, Brush.verticalGradient(listOf(Nur.gold.copy(alpha = 0.45f), Nur.gold.copy(alpha = 0.12f))), shape)
            .padding(top = 10.dp, bottom = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(Quran.arabicNames[surah - 1], style = Type.bodyL.copy(fontFamily = UthmanicHafs, fontSize = 18.sp, color = Nur.gold), maxLines = 1)
        Text(Quran.latinNames[surah - 1], style = Type.caption, maxLines = 1)
        Text(
            stringResource(R.string.hifz_learn_it),
            style = Type.caption.copy(color = Nur.gold, fontWeight = FontWeight.SemiBold),
            maxLines = 1,
            modifier = Modifier.padding(top = 6.dp).clip(RoundedCornerShape(50)).background(Nur.gold.copy(alpha = 0.16f)).padding(horizontal = 10.dp, vertical = 3.dp),
        )
    }
}

/**
 * Every surah memorised, as tiles in the order of the mushaf: its name in its script, a gold line
 * for how firmly it is held (fading when a review is left), and when it next comes back.
 */
@Composable
private fun Archive(memorised: List<HifzSurah>, today: LocalDate, modifier: Modifier, onOpen: (Int) -> Unit) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Space.s)) {
        memorised.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                row.forEach { s -> ArchiveTile(s, today, Modifier.weight(1f)) { onOpen(s.surah) } }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun ArchiveTile(s: HifzSurah, today: LocalDate, modifier: Modifier, onClick: () -> Unit) {
    val strength = Hifz.strength(s, today)
    val days = Hifz.daysUntil(s, today) ?: 0
    GlassCard(modifier, radius = 18.dp, padding = PaddingValues(horizontal = 14.dp, vertical = 12.dp), onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(Quran.arabicNames[s.surah - 1], style = Type.bodyL.copy(fontFamily = UthmanicHafs, fontSize = 20.sp, color = Nur.gold), maxLines = 1, modifier = Modifier.weight(1f))
            Text(digits(s.surah), style = Type.caption.copy(color = Nur.textTertiary))
        }
        Text(Quran.latinNames[s.surah - 1], style = Type.label, maxLines = 1)
        Spacer(Modifier.height(Space.s))
        // How firmly: five marks, lit to the strength.
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            repeat(5) { i ->
                val lit = strength * 5 > i + 0.25f
                Box(Modifier.weight(1f).height(4.dp).clip(RoundedCornerShape(50)).background(if (lit) Nur.gold else Color.White.copy(alpha = 0.10f)))
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            when {
                days <= 0 -> stringResource(R.string.hifz_due_today)
                else -> pluralStringResource(R.plurals.hifz_back_in, days, digits(days))
            },
            style = Type.caption.copy(color = if (days <= 0) Nur.gold else Nur.textTertiary, fontSize = 12.sp), maxLines = 1,
        )
    }
}

/** One memorised surah: when it was memorised, how its reviews went, and what to do with it. */
@Composable
private fun SurahDetails(s: HifzSurah, today: LocalDate, onReview: () -> Unit, onRead: () -> Unit, onRemove: () -> Unit, onDismiss: () -> Unit) {
    val dates = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
    var confirm by remember { mutableStateOf(false) }
    GlassDialog(Quran.latinNames[s.surah - 1], onDismiss) {
        Text(Quran.arabicNames[s.surah - 1], style = Type.bodyL.copy(fontFamily = UthmanicHafs, fontSize = 28.sp, color = Nur.gold), modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
        Spacer(Modifier.height(Space.m))
        s.memorised?.let { Fact(stringResource(R.string.hifz_fact_memorised), it.format(dates)) }
        // Learned here (not added as already known): how long it took.
        if (s.memorised != null && s.memorised != s.added) {
            val days = java.time.temporal.ChronoUnit.DAYS.between(s.added, s.memorised).toInt() + 1
            Fact(stringResource(R.string.hifz_fact_learned_in), pluralStringResource(R.plurals.hifz_days, days, digits(days)))
        }
        Fact(stringResource(R.string.hifz_fact_reviews), digits(s.reviews))
        Fact(stringResource(R.string.hifz_fact_salah), digits(s.prayers))
        Fact(stringResource(R.string.hifz_fact_next), s.due?.let { if (!it.isAfter(today)) stringResource(R.string.hifz_due_today) else it.format(dates) } ?: "—")
        Spacer(Modifier.height(Space.l))
        PrimaryButton(stringResource(R.string.hifz_review_now), Modifier.fillMaxWidth(), onClick = onReview)
        Spacer(Modifier.height(Space.s))
        SecondaryButton(stringResource(R.string.hifz_read_mushaf), Modifier.fillMaxWidth(), onClick = onRead)
        Spacer(Modifier.height(Space.s))
        Text(
            stringResource(if (confirm) R.string.hifz_remove_confirm else R.string.hifz_remove),
            style = Type.label.copy(color = if (confirm) Color(0xFFFF8A80) else Nur.textTertiary),
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(50)).pressable { if (confirm) onRemove() else confirm = true }.padding(vertical = Space.s),
        )
    }
}

@Composable
private fun Fact(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(label, style = Type.bodyM, modifier = Modifier.weight(1f))
        Text(value, style = Type.label)
    }
}

/**
 * Choosing a surah: the short ones first (from an-Nas back), as most begin there, each with its
 * ayahs; those already started are marked.
 */
@Composable
private fun SurahPicker(started: List<HifzSurah>, onClose: () -> Unit, onPick: (Int) -> Unit) {
    val view = LocalView.current
    val have = started.associateBy { it.surah }
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = Space.gutter, vertical = Space.xs), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.hifz_pick_title), style = Type.displayM, modifier = Modifier.weight(1f))
            GlassIconButton(Icons.Rounded.Close, stringResource(R.string.hifz_close), onClick = onClose)
        }
        LazyColumn(
            contentPadding = PaddingValues(start = Space.gutter, end = Space.gutter, top = Space.s, bottom = Space.xl),
            modifier = Modifier.navigationBarsPadding(),
        ) {
            items((114 downTo 1).toList(), key = { it }) { s ->
                val h = have[s]
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).pressable(enabled = h?.done != true) { Haptics.tap(view); onPick(s) }.padding(vertical = 12.dp, horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(digits(s), style = Type.caption.copy(color = Nur.textTertiary), modifier = Modifier.width(36.dp))
                    Column(Modifier.weight(1f)) {
                        Text(Quran.latinNames[s - 1], style = Type.label)
                        Text(pluralStringResource(R.plurals.hifz_ayahs, Quran.ayahCounts[s - 1], digits(Quran.ayahCounts[s - 1])), style = Type.caption)
                    }
                    when {
                        h?.done == true -> Box(Modifier.size(22.dp).clip(CircleShape).background(Nur.gold), contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Check, null, tint = Nur.ink, modifier = Modifier.size(14.dp))
                        }
                        h != null -> Text(stringResource(R.string.hifz_learned_of, digits(h.learned), digits(h.ayahs)), style = Type.caption.copy(color = Nur.gold))
                        else -> Text(Quran.arabicNames[s - 1], style = Type.bodyM.copy(fontFamily = UthmanicHafs, fontSize = 18.sp, color = Nur.textSecondary))
                    }
                }
            }
        }
    }
}

/**
 * The way in, on the Qur'an tab: what memorisation asks of today (reviews due, the surah being
 * learned), or an invitation to begin.
 */
@Composable
fun HifzEntry(modifier: Modifier = Modifier, onOpen: () -> Unit) {
    val context = LocalContext.current
    val store = remember { HifzStore.get(context) }
    val all by store.surahs.collectAsState()
    val today = LocalDate.now()
    val due = Hifz.due(all, today)
    val learning = all.firstOrNull { !it.done }
    val memorised = all.count { it.done }
    GlassCard(modifier.fillMaxWidth(), radius = 24.dp, padding = PaddingValues(horizontal = Space.gutter, vertical = Space.m), onClick = onOpen) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            org.adhkaar.app.ui.components.IconBadge(Icons.Rounded.AutoStories, Nur.gold)
            Spacer(Modifier.width(Space.m))
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.hifz_title), style = Type.label)
                Text(
                    when {
                        due.isNotEmpty() -> pluralStringResource(R.plurals.hifz_entry_due, due.size, digits(due.size))
                        learning != null -> stringResource(R.string.hifz_entry_learning, Quran.latinNames[learning.surah - 1], digits(learning.learned), digits(learning.ayahs))
                        memorised > 0 -> pluralStringResource(R.plurals.hifz_entry_held, memorised, digits(memorised))
                        else -> stringResource(R.string.hifz_entry_start)
                    },
                    style = Type.caption.copy(color = if (due.isNotEmpty()) Nur.gold else Nur.textSecondary), maxLines = 1,
                )
            }
            if (due.isNotEmpty()) Box(Modifier.size(8.dp).clip(CircleShape).background(Nur.gold))
            Spacer(Modifier.width(Space.s))
            Icon(if (all.isEmpty()) Icons.Rounded.Add else Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = Nur.textTertiary, modifier = Modifier.size(20.dp))
        }
    }
}
