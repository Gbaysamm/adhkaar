package org.adhkaar.app.ui.quran

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Adjust
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import org.adhkaar.app.R
import org.adhkaar.app.data.quran.Hifz
import org.adhkaar.app.data.quran.HifzStore
import org.adhkaar.app.data.quran.Mushaf
import org.adhkaar.app.data.quran.Quran
import org.adhkaar.app.data.quran.QuranSearch
import org.adhkaar.app.data.quran.RecitationCheck
import org.adhkaar.app.data.quran.Elongation
import org.adhkaar.app.data.quran.ReciteRail
import org.adhkaar.app.ui.components.GlassCard
import org.adhkaar.app.ui.components.GlassIconButton
import org.adhkaar.app.ui.components.Haptics
import org.adhkaar.app.ui.components.PrimaryButton
import org.adhkaar.app.ui.components.SecondaryButton
import org.adhkaar.app.ui.components.digits
import org.adhkaar.app.ui.components.pressable
import org.adhkaar.app.ui.theme.Motion
import org.adhkaar.app.ui.theme.Nur
import org.adhkaar.app.ui.theme.Space
import org.adhkaar.app.ui.theme.Type
import org.adhkaar.app.ui.theme.UthmanicHafs
import java.time.LocalDate

/** How a word of an ayah shows while it is learned or recalled. */
internal enum class WordShow {
    SHOWN, HINT, HIDDEN,
    /** Heard in a recitation: shown, lit. */
    RIGHT,
    /** Not heard when the recitation ended: shown, in red, to learn again. */
    MISSED,
}

/** The colour a recited word is lit in. */
internal val Heard = Color(0xFF8FD9A8)
private val Missed = Color(0xFFFF8A80)
/** The colour of a length out of place (stretched, or cut short). */
internal val Stretched = Color(0xFFFFC870)

/** Something over a word besides how it shows: the reciter on it now, or its length out of place. */
internal enum class WordMark { LIT, LENGTH }

/** The words of one ayah as they wrap, right to left: hidden ones are blanks of their own width; a tap shows one for a moment. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AyahWords(words: List<String>, number: Int, show: (Int) -> WordShow, size: Int = 26, mark: (Int) -> WordMark? = { null }, center: Boolean = false) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = if (center) Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally) else Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            words.forEachIndexed { i, w -> Word(w, show(i), size, mark(i)) }
            AyahEnd(number, size)
        }
    }
}

@Composable
private fun Word(text: String, show: WordShow, size: Int, mark: WordMark? = null) {
    val view = LocalView.current
    var peek by remember(text, show) { mutableStateOf(false) }
    LaunchedEffect(peek) {
        if (peek) {
            delay(1_600)
            peek = false
        }
    }
    val state = if (peek) WordShow.SHOWN else show
    // Room above and below for the marks; less of it at the larger size, or the blanks grow into blocks.
    val style = Type.bodyL.copy(fontFamily = UthmanicHafs, fontSize = size.sp, lineHeight = (size * (if (size >= 30) 1.6f else 1.9f)).sp, textDirection = TextDirection.Rtl)
    val blank = state == WordShow.HINT || state == WordShow.HIDDEN
    val shown = buildAnnotatedString {
        when (state) {
            WordShow.SHOWN -> withStyle(SpanStyle(color = if (peek || mark == WordMark.LIT) Nur.gold else Nur.textPrimary)) { append(text) }
            WordShow.RIGHT -> withStyle(SpanStyle(color = Heard)) { append(text) }
            WordShow.MISSED -> withStyle(SpanStyle(color = Missed)) { append(text) }
            // The first letter with its marks, the rest kept (so the blank is the word's width) but unseen.
            WordShow.HINT -> {
                val n = firstLetter(text)
                withStyle(SpanStyle(color = Nur.gold.copy(alpha = 0.9f))) { append(text.take(n)) }
                withStyle(SpanStyle(color = Color.Transparent)) { append(text.drop(n)) }
            }
            WordShow.HIDDEN -> withStyle(SpanStyle(color = Color.Transparent)) { append(text) }
        }
    }
    val shape = RoundedCornerShape(10.dp)
    Text(
        shown, style = style,
        modifier = Modifier
            .clip(shape)
            .then(
                when {
                    // A blank is a key to press: raised, edged, and it gives under the finger.
                    // Drawn round the letters' body only, not the full line, so it stays a key, not a block.
                    blank -> Modifier
                        .pressable(haptic = false, scale = 0.92f) { Haptics.tick(view); peek = true }
                        .drawBehind {
                            // A first letter keeps its vowel marks inside; an empty blank can be slimmer.
                            val inset = this.size.height * (if (state == WordShow.HINT) 0.08f else 0.2f)
                            val top = androidx.compose.ui.geometry.Offset(2.dp.toPx(), inset)
                            val box = androidx.compose.ui.geometry.Size(this.size.width - 4.dp.toPx(), this.size.height - inset * 2)
                            val r = androidx.compose.ui.geometry.CornerRadius(12.dp.toPx())
                            drawRoundRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.13f), Color.White.copy(alpha = 0.06f)), startY = top.y, endY = top.y + box.height), top, box, r)
                            drawRoundRect(Color.White.copy(alpha = 0.14f), top, box, r, style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))
                        }
                    state == WordShow.MISSED -> Modifier.background(Missed.copy(alpha = 0.10f))
                    else -> Modifier
                },
            )
            // A length out of place: an amber line beneath, as a teacher would underline it.
            .then(
                if (mark == WordMark.LENGTH) Modifier.drawBehind {
                    val y = this.size.height - 3.dp.toPx()
                    drawLine(Stretched, androidx.compose.ui.geometry.Offset(4.dp.toPx(), y), androidx.compose.ui.geometry.Offset(this.size.width - 4.dp.toPx(), y), strokeWidth = 3.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round)
                } else Modifier,
            )
            .padding(horizontal = 4.dp),
    )
}

/**
 * How many characters make the hint: the first letter and the marks on it, or, for a word that
 * opens with the article (ٱل / ال), through the letter after it (the alif alone would say nothing).
 */
internal fun firstLetter(word: String): Int {
    if (word.isEmpty()) return 0
    fun isMark(c: Char) = Character.getType(c) == Character.NON_SPACING_MARK.toInt() || c in 'ۖ'..'ۭ' || c == 'ٰ'
    fun letterEnd(from: Int): Int {
        var n = from + 1
        while (n < word.length && isMark(word[n])) n++
        return n
    }
    val first = letterEnd(0)
    val article = (word[0] == 'ٱ' || word[0] == 'ا') && first < word.length && word[first] == 'ل'
    if (!article) return first
    val lam = letterEnd(first)
    return if (lam < word.length) letterEnd(lam) else lam
}

/** The ayah's number in its round mark, in Arabic digits. */
@Composable
private fun AyahEnd(number: Int, size: Int) {
    Box(Modifier.padding(top = (size * 0.35f).dp).size((size * 1.15f).dp).clip(CircleShape).background(Nur.gold.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
        Text(Quran.arabicDigits(number), style = Type.caption.copy(color = Nur.gold, fontSize = (size * 0.5f).sp))
    }
}

/** The bar across the top: close, the surah, and how far along. */
@Composable
private fun SessionTop(surah: Int, line: String, progress: Float, onClose: () -> Unit) {
    Column(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = Space.gutter, vertical = Space.xs)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            GlassIconButton(Icons.Rounded.Close, stringResource(R.string.hifz_close), onClick = onClose)
            Spacer(Modifier.width(Space.m))
            Column(Modifier.weight(1f)) {
                Text(Quran.latinNames[surah - 1], style = Type.titleM, maxLines = 1)
                Text(line, style = Type.caption, maxLines = 1)
            }
            Text(Quran.arabicNames[surah - 1], style = Type.bodyL.copy(fontFamily = UthmanicHafs, fontSize = 22.sp, color = Nur.gold))
        }
        Spacer(Modifier.height(Space.m))
        val shown by animateFloatAsState(progress.coerceIn(0f, 1f), Motion.move(), label = "progress")
        Box(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.08f))) {
            Box(Modifier.fillMaxWidth(shown).fillMaxHeight().clip(RoundedCornerShape(50)).background(Nur.gold))
        }
    }
}

/**
 * Learning a surah, an ayah at a time, from where it was left: read it, then every other word
 * goes, then only first letters stay, then nothing, and it's recited from memory (a blank shows
 * its word for a moment when tapped). Once held, the last few learned are recited together, then
 * the next ayah. The last one makes the surah memorised.
 */
@Composable
fun HifzLearn(surah: Int, onClose: () -> Unit) {
    val context = LocalContext.current
    val view = LocalView.current
    val store = remember { HifzStore.get(context) }
    val mushaf = remember { Mushaf.get(context) }
    val total = Quran.ayahCounts[surah - 1]
    var learned by rememberSaveable { mutableIntStateOf(store.of(surah)?.learned ?: 0) }
    var step by rememberSaveable { mutableStateOf(HifzPreview.step ?: Hifz.Step.READ) }
    // After an ayah is held: recite the last few together before the next.
    var joining by rememberSaveable { mutableStateOf(false) }
    val finished = learned >= total
    BackHandler(onBack = onClose)

    Column(Modifier.fillMaxSize()) {
        SessionTop(
            surah,
            if (finished) stringResource(R.string.hifz_memorised) else stringResource(R.string.hifz_ayah_of, digits(learned + 1), digits(total)),
            learned / total.toFloat(), onClose,
        )
        AnimatedContent(
            Triple(learned, step, joining), Modifier.weight(1f),
            transitionSpec = { fadeIn(Motion.enter()) togetherWith fadeOut(Motion.exit()) }, label = "learn",
        ) { (n, st, join) ->
            // From the top, under the bar (the seal alone sits in the middle); a long ayah scrolls.
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Space.gutter, vertical = Space.l),
                verticalArrangement = Arrangement.spacedBy(Space.m, if (n >= total) Alignment.CenterVertically else Alignment.Top),
            ) {
                when {
                    n >= total -> Memorised(surah)
                    join -> {
                        Text(stringResource(R.string.hifz_join_title), style = Type.titleL)
                        Text(stringResource(R.string.hifz_join_text), style = Type.bodyM)
                        ((n - 2).coerceAtLeast(1)..n).forEach { a ->
                            val words = mushaf.ayahs[Quran.index(surah, a)]
                            GlassCard(Modifier.fillMaxWidth(), radius = 20.dp, padding = PaddingValues(16.dp)) {
                                AyahWords(words, a, { WordShow.HIDDEN })
                            }
                        }
                    }
                    else -> {
                        val a = n + 1
                        val words = mushaf.ayahs[Quran.index(surah, a)]
                        val hidden = Hifz.hidden(words.size, st)
                        // From memory, the phone can listen and follow.
                        val listening = rememberListening()
                        val heard = remember(listening.heard) { RecitationCheck.matched(words, listening.heard) }
                        listening.done = { RecitationCheck.matched(words, listening.heard).size == words.size }
                        val ended = !listening.active && listening.heard.isNotEmpty()
                        // The reciter's timing for this ayah (when its words match the mushaf's): for
                        // listening word by word, and for checking the lengths of a recitation.
                        val rail = remember(surah, a) { ReciteRail.get(context).of(surah, a)?.takeIf { it.words.size == words.size } }
                        listening.keepSound = Elongation.ENABLED && st == Hifz.Step.BLANK && rail?.mean != null
                        val lengths = rememberLengths(surah, a, rail, listening.recording)
                        var lit by remember(a) { mutableStateOf<Int?>(HifzPreview.lit) }
                        StepHeader(st)
                        Text(stringResource(stepText(st)), style = Type.bodyM)
                        // The ayah is the page: large, centred, with its meaning and its reciter in the same card.
                        GlassCard(Modifier.fillMaxWidth(), radius = 28.dp, padding = PaddingValues(horizontal = 20.dp, vertical = 24.dp)) {
                            val checked = lengths.result as? Elongation.Result.Checked
                            AyahWords(words, a, { i ->
                                when {
                                    i !in hidden -> WordShow.SHOWN
                                    st == Hifz.Step.BLANK && i in heard -> WordShow.RIGHT
                                    st == Hifz.Step.BLANK && ended -> WordShow.MISSED
                                    st == Hifz.Step.HINTS -> WordShow.HINT
                                    else -> WordShow.HIDDEN
                                }
                            }, size = 32, center = true, mark = { i ->
                                when {
                                    i == lit -> WordMark.LIT
                                    st == Hifz.Step.BLANK && checked != null && checked.verdicts[i] != Elongation.Verdict.FINE -> WordMark.LENGTH
                                    else -> null
                                }
                            })
                            if (st == Hifz.Step.READ) {
                                val meaning = remember(surah, a) { QuranSearch.meaning(context, Quran.index(surah, a)) }
                                CardRule()
                                Text(meaning, style = Type.bodyM.copy(color = Nur.textSecondary), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                            }
                            if (st != Hifz.Step.BLANK && rail != null) {
                                CardRule()
                                ReciterBar(surah, a, rail) { lit = it }
                            }
                        }
                        if (st == Hifz.Step.BLANK) {
                            ReciteMic(listening, heard.size, words.size)
                            LengthLine(lengths, listOf(words))
                        }
                    }
                }
            }
        }
        // What to do next.
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(Space.gutter), verticalArrangement = Arrangement.spacedBy(Space.s)) {
            when {
                finished -> PrimaryButton(stringResource(R.string.hifz_done), Modifier.fillMaxWidth(), icon = null, colors = GOLD) { onClose() }
                joining -> PrimaryButton(stringResource(R.string.hifz_next_ayah), Modifier.fillMaxWidth()) {
                    joining = false
                    step = Hifz.Step.READ
                }
                step != Hifz.Step.BLANK -> PrimaryButton(stringResource(nextStep(step)), Modifier.fillMaxWidth()) {
                    step = Hifz.Step.entries[step.ordinal + 1]
                }
                else -> Row(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                    SecondaryButton(stringResource(R.string.hifz_not_yet), Modifier.weight(1f)) { step = Hifz.Step.HINTS }
                    PrimaryButton(stringResource(R.string.hifz_had_it), Modifier.weight(1f), icon = Icons.Rounded.Check) {
                        Haptics.confirm(view)
                        val today = LocalDate.now()
                        val now = Hifz.learned(store.of(surah) ?: Hifz.start(surah, false, today), today)
                        store.put(now)
                        if (now.done) Haptics.success(view)
                        learned = now.learned
                        step = Hifz.Step.READ
                        joining = !now.done && now.learned >= 2
                    }
                }
            }
        }
    }
}

private val GOLD = listOf(Color(0xFFD9A441), Color(0xFFB8742C))

/** The four steps of learning an ayah, as dots with the current one lit. */
@Composable
private fun StepHeader(step: Hifz.Step) {
    // Which of the four steps this is, named, over four bars: the ones done and this one in gold.
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(stringResource(stepTitle(step)), style = Type.titleL, modifier = Modifier.weight(1f))
            Text(digits(step.ordinal + 1) + " / " + digits(Hifz.Step.entries.size), style = Type.caption.copy(color = Nur.textTertiary))
        }
        Spacer(Modifier.height(Space.s))
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Hifz.Step.entries.forEach {
                val fill by animateFloatAsState(if (it.ordinal <= step.ordinal) 1f else 0f, Motion.move(), label = "step")
                Box(Modifier.weight(1f).height(4.dp).clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.10f))) {
                    Box(Modifier.fillMaxWidth(fill).fillMaxHeight().clip(RoundedCornerShape(50)).background(if (it == step) Nur.gold else Nur.gold.copy(alpha = 0.55f)))
                }
            }
        }
    }
}

/** A quiet line across a card, between its parts. */
@Composable
internal fun CardRule() {
    Box(Modifier.padding(vertical = Space.m).fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.08f)))
}

private fun stepTitle(step: Hifz.Step) = when (step) {
    Hifz.Step.READ -> R.string.hifz_step_read
    Hifz.Step.HALF -> R.string.hifz_step_half
    Hifz.Step.HINTS -> R.string.hifz_step_hints
    Hifz.Step.BLANK -> R.string.hifz_step_blank
}

private fun stepText(step: Hifz.Step) = when (step) {
    Hifz.Step.READ -> R.string.hifz_step_read_text
    Hifz.Step.HALF -> R.string.hifz_step_half_text
    Hifz.Step.HINTS -> R.string.hifz_step_hints_text
    Hifz.Step.BLANK -> R.string.hifz_step_blank_text
}

private fun nextStep(step: Hifz.Step) = when (step) {
    Hifz.Step.READ -> R.string.hifz_go_half
    Hifz.Step.HALF -> R.string.hifz_go_hints
    else -> R.string.hifz_go_blank
}

/** The surah is memorised: a gold seal, and what happens now. */
@Composable
private fun Memorised(surah: Int) {
    val grow by animateFloatAsState(1f, Motion.enter(), label = "seal")
    Column(Modifier.fillMaxWidth().padding(top = Space.xl), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(96.dp * grow).clip(CircleShape)
                .background(Brush.radialGradient(listOf(Color(0xFFFFE3A8), Nur.gold, Color(0xFFC9923F)))),
            contentAlignment = Alignment.Center,
        ) { Text(Quran.arabicNames[surah - 1], style = Type.bodyL.copy(fontFamily = UthmanicHafs, fontSize = 22.sp, color = Nur.ink)) }
        Spacer(Modifier.height(Space.l))
        Text(stringResource(R.string.hifz_memorised_title, Quran.latinNames[surah - 1]), style = Type.displayM, textAlign = TextAlign.Center)
        Spacer(Modifier.height(Space.s))
        Text(stringResource(R.string.hifz_memorised_text), style = Type.bodyL, textAlign = TextAlign.Center)
        // How long it took, from the day it was begun.
        val context = LocalContext.current
        val s = remember(surah) { HifzStore.get(context).of(surah) }
        val learnedOn = s?.memorised
        if (s != null && learnedOn != null) {
            val days = java.time.temporal.ChronoUnit.DAYS.between(s.added, learnedOn).toInt() + 1
            Spacer(Modifier.height(Space.m))
            Text(
                stringResource(R.string.hifz_memorised_took, pluralStringResource(R.plurals.hifz_days, days, digits(days)), pluralStringResource(R.plurals.hifz_ayahs, s.ayahs, digits(s.ayahs))),
                style = Type.label.copy(color = Nur.gold), textAlign = TextAlign.Center,
            )
        }
    }
}

/**
 * Reviewing a memorised surah: every ayah with only its first letters, recited from memory; a
 * tap on an ayah shows it whole to check. Then how it went, and the next review is set by it.
 */
@Composable
fun HifzReview(surah: Int, onClose: () -> Unit) {
    val context = LocalContext.current
    val view = LocalView.current
    val store = remember { HifzStore.get(context) }
    val mushaf = remember { Mushaf.get(context) }
    val total = Quran.ayahCounts[surah - 1]
    var open by remember { mutableStateOf(setOf<Int>()) }
    var result by rememberSaveable { mutableStateOf<Int?>(null) }
    BackHandler(onBack = onClose)
    // The whole surah as one run of words, for listening to it recited through.
    val ayahWords = remember(surah) { (1..total).map { mushaf.ayahs[Quran.index(surah, it)] } }
    val offsets = remember(surah) { ayahWords.runningFold(0) { acc, w -> acc + w.size } }
    val all = remember(surah) { ayahWords.flatten() }
    val listening = rememberListening()
    val heard = remember(listening.heard) { RecitationCheck.matched(all, listening.heard) }
    listening.done = { RecitationCheck.matched(all, listening.heard).size == all.size }
    val ended = !listening.active && listening.heard.isNotEmpty()
    // Lengths, for a surah short enough to line up whole on the phone.
    val rails = remember(surah) { surahRails(context, surah, ayahWords) }
    listening.keepSound = Elongation.ENABLED && rails != null
    val lengths = rememberSurahLengths(surah, rails, listening.recording)

    Column(Modifier.fillMaxSize()) {
        SessionTop(surah, stringResource(R.string.hifz_review_line, digits(total)), open.size / total.toFloat(), onClose)
        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = Space.gutter, vertical = Space.l),
            verticalArrangement = Arrangement.spacedBy(Space.s, Alignment.CenterVertically),
        ) {
            item {
                Text(stringResource(R.string.hifz_review_text), style = Type.bodyM, modifier = Modifier.padding(bottom = Space.s))
            }
            itemsIndexed(List(total) { it + 1 }) { _, a ->
                val words = mushaf.ayahs[Quran.index(surah, a)]
                val shown = a in open
                GlassCard(
                    Modifier.fillMaxWidth(), radius = 20.dp, padding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    onClick = { Haptics.tap(view); open = if (shown) open - a else open + a },
                ) {
                    val checked = lengths.results.getOrNull(a - 1) as? Elongation.Result.Checked
                    AyahWords(words, a, { i ->
                        val g = offsets[a - 1] + i
                        when {
                            g in heard -> WordShow.RIGHT
                            ended -> WordShow.MISSED
                            shown -> WordShow.SHOWN
                            else -> WordShow.HINT
                        }
                    }, size = 24, mark = { i -> if (checked != null && checked.verdicts[i] != Elongation.Verdict.FINE) WordMark.LENGTH else null })
                }
            }
        }
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(Space.gutter), verticalArrangement = Arrangement.spacedBy(Space.s)) {
            val done = result
            if (done != null) {
                Text(
                    if (done == 0) stringResource(R.string.hifz_next_tomorrow) else androidx.compose.ui.res.pluralStringResource(R.plurals.hifz_next_in, done, digits(done)),
                    style = Type.label.copy(color = Nur.gold), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
                )
                Text(stringResource(R.string.hifz_after_review_prayer), style = Type.caption, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                PrimaryButton(stringResource(R.string.hifz_done), Modifier.fillMaxWidth(), icon = null, colors = GOLD) { onClose() }
            } else {
                ReciteMic(listening, heard.size, all.size)
                LengthLine(lengths, ayahWords)
                Text(stringResource(R.string.hifz_how), style = Type.label.copy(color = Nur.textSecondary), modifier = Modifier.padding(top = Space.s, start = 4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                    listOf(
                        Hifz.Recall.FORGOT to R.string.hifz_recall_forgot,
                        Hifz.Recall.SLIPS to R.string.hifz_recall_slips,
                        Hifz.Recall.STRONG to R.string.hifz_recall_strong,
                    ).forEach { (recall, label) ->
                        RecallTile(recall, stringResource(label), Modifier.weight(1f)) {
                            Haptics.confirm(view)
                            val today = LocalDate.now()
                            val s = store.of(surah) ?: return@RecallTile
                            val next = Hifz.reviewed(s, recall, today)
                            store.put(next)
                            result = (Hifz.daysUntil(next, today) ?: 1).let { if (it <= 1) 0 else it }
                        }
                    }
                }
            }
        }
    }
}

/** One answer to "how did it go?": a tinted key with its mark over its word. */
@Composable
private fun RecallTile(recall: Hifz.Recall, label: String, modifier: Modifier, onClick: () -> Unit) {
    val (tint, icon) = when (recall) {
        Hifz.Recall.FORGOT -> Missed to Icons.Rounded.Replay
        Hifz.Recall.SLIPS -> Color(0xFFFFC870) to Icons.Rounded.Adjust
        Hifz.Recall.STRONG -> Heard to Icons.Rounded.Check
    }
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier
            .pressable(haptic = false, scale = 0.94f, onClick = onClick)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(tint.copy(alpha = 0.16f), tint.copy(alpha = 0.06f))))
            .border(1.dp, tint.copy(alpha = 0.35f), shape)
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(22.dp))
        Text(label, style = Type.label.copy(color = Nur.textPrimary), textAlign = TextAlign.Center, maxLines = 1)
    }
}

/** Shown, for renders, at a given step. */
@androidx.annotation.VisibleForTesting
internal object HifzPreview {
    var step: Hifz.Step? = null
    /** The word the reciter is on, for renders. */
    var lit: Int? = null
    /** Where in the reciter's ayah playback is (ms), for renders. */
    var at: Int? = null
    /** A length check's result, for renders. */
    var lengths: Elongation.Result? = null
    /** A review's length check, for renders. */
    var surahLengths: List<Elongation.Result>? = null
    /** What the microphone has "heard", for renders. */
    var heard: String? = null
}

/**
 * The microphone: tap to recite aloud and the words light up as they are heard; tap again to stop.
 * Says how many words were heard, or why it can't listen. Asks for the microphone the first time.
 */
@Composable
internal fun ReciteMic(listening: Listening, heard: Int, total: Int) {
    val context = LocalContext.current
    val view = LocalView.current
    val ask = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) listening.start()
    }
    val all = heard == total && total > 0
    LaunchedEffect(all) { if (all) Haptics.success(view) }
    val pulse by androidx.compose.animation.core.rememberInfiniteTransition(label = "mic").animateFloat(
        1f, 1.35f, androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(900), androidx.compose.animation.core.RepeatMode.Reverse), label = "pulse",
    )
    // No recogniser on this phone: nothing to press. The step already says "or to yourself".
    val available = remember { HifzPreview.heard != null || listening.available }
    if (!available) return
    val problem = listening.problem
    val tint = if (listening.active) Color(0xFFFF8A65) else Nur.gold
    val shape = RoundedCornerShape(22.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .pressable(haptic = false, scale = 0.97f) {
                Haptics.tap(view)
                when {
                    listening.active -> listening.stop()
                    androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED -> listening.start()
                    else -> ask.launch(android.Manifest.permission.RECORD_AUDIO)
                }
            }
            .clip(shape)
            .background(Brush.verticalGradient(listOf(tint.copy(alpha = 0.16f), tint.copy(alpha = 0.06f))))
            .border(1.dp, tint.copy(alpha = 0.35f), shape)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(48.dp)) {
            if (listening.active) Box(Modifier.size(40.dp * pulse).clip(CircleShape).background(tint.copy(alpha = 0.25f)))
            Box(
                Modifier.size(40.dp).clip(CircleShape)
                    .background(Brush.verticalGradient(if (listening.active) listOf(Color(0xFFFF9E80), Color(0xFFE0604A)) else listOf(Color(0xFFE9BE6A), Color(0xFFC98A3A)))),
                contentAlignment = Alignment.Center,
            ) { Icon(if (listening.active) Icons.Rounded.Stop else Icons.Rounded.Mic, null, tint = Nur.ink, modifier = Modifier.size(22.dp)) }
        }
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(if (listening.active) R.string.hifz_listen_stop else R.string.hifz_listen_start),
                style = Type.label.copy(color = Nur.textPrimary),
            )
            Text(
                when {
                    problem != null -> stringResource(problem)
                    all -> stringResource(R.string.hifz_listen_all)
                    listening.active -> stringResource(R.string.hifz_listen_active, digits(heard), digits(total))
                    listening.heard.isNotEmpty() -> stringResource(R.string.hifz_listen_result, digits(heard), digits(total))
                    else -> stringResource(R.string.hifz_listen_idle)
                },
                style = Type.caption.copy(color = when {
                    problem != null -> Missed
                    all -> Heard
                    listening.active -> tint
                    else -> Nur.textSecondary
                }),
            )
        }
    }
}
