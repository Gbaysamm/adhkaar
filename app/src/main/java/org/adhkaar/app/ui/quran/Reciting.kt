package org.adhkaar.app.ui.quran

import android.media.MediaPlayer
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.adhkaar.app.R
import org.adhkaar.app.data.quran.AyahRail
import org.adhkaar.app.data.quran.Elongation
import org.adhkaar.app.data.quran.ReciteRail
import org.adhkaar.app.data.quran.ReciterAudio
import org.adhkaar.app.ui.components.Haptics
import org.adhkaar.app.ui.components.pressable
import org.adhkaar.app.ui.theme.Nur
import org.adhkaar.app.ui.theme.Space
import org.adhkaar.app.ui.theme.Type

/**
 * Hearing the ayah from al-Husary before reciting it, at the foot of the ayah's card: a play
 * button, and a track of the ayah's words (each as long as he holds it) filling as he recites,
 * the word he is on lit in the ayah above ([onWord]). Fetched the first time (a connection is
 * needed once), then kept.
 */
@Composable
internal fun ReciterBar(surah: Int, ayah: Int, rail: AyahRail, onWord: (Int?) -> Unit) {
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    var player by remember(ayah) { mutableStateOf<MediaPlayer?>(null) }
    var loading by remember(ayah) { mutableStateOf(false) }
    var offline by remember(ayah) { mutableStateOf(false) }
    var at by remember(ayah) { mutableStateOf(HifzPreview.at ?: -1) }
    var job by remember(ayah) { mutableStateOf<Job?>(null) }
    fun stop() {
        job?.cancel(); job = null
        player?.let { runCatching { it.stop() }; it.release() }
        player = null
        at = -1
        onWord(null)
    }
    DisposableEffect(ayah) { onDispose { stop() } }
    val playing = player != null || HifzPreview.at != null
    fun toggle() {
        Haptics.tap(view)
        if (playing) { stop(); return }
        job = scope.launch {
            loading = true; offline = false
            val file = ReciterAudio.file(context, surah, ayah)
            loading = false
            if (file == null) { offline = true; return@launch }
            val mp = runCatching { MediaPlayer().apply { setDataSource(file.path); prepare() } }.getOrNull() ?: run { offline = true; return@launch }
            player = mp
            mp.setOnCompletionListener { stop() }
            mp.start()
            while (isActive && player === mp) {
                at = runCatching { mp.currentPosition }.getOrDefault(-1)
                onWord(rail.words.indexOfFirst { at in it }.takeIf { it >= 0 })
                delay(40)
            }
        }
    }
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).pressable(haptic = false, scale = 0.98f) { toggle() }, verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(44.dp).clip(CircleShape)
                .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color(0xFFE9BE6A), Color(0xFFC98A3A)))),
            contentAlignment = Alignment.Center,
        ) { Icon(if (playing) Icons.Rounded.Stop else Icons.Rounded.PlayArrow, stringResource(if (playing) R.string.hifz_reciter_stop else R.string.hifz_reciter_listen), tint = Nur.ink, modifier = Modifier.size(24.dp)) }
        Spacer(Modifier.width(Space.m))
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(if (loading) R.string.hifz_reciter_loading else R.string.hifz_reciter_listen),
                style = Type.label.copy(color = if (playing) Nur.gold else Nur.textPrimary),
            )
            Spacer(Modifier.height(8.dp))
            // The ayah's words as he holds them, right to left, filling as he goes.
            androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Rtl) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    rail.words.forEach { w ->
                        val span = (w.last - w.first).coerceAtLeast(1)
                        val fill = when {
                            at < 0 -> 0f
                            at >= w.last -> 1f
                            at <= w.first -> 0f
                            else -> (at - w.first).toFloat() / span
                        }
                        Box(Modifier.weight(span.toFloat()).height(4.dp).clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.12f))) {
                            Box(Modifier.fillMaxWidth(fill).fillMaxHeight().clip(RoundedCornerShape(50)).background(Nur.gold))
                        }
                    }
                }
            }
            if (offline) Text(stringResource(R.string.hifz_reciter_offline), style = Type.caption.copy(color = Nur.textTertiary), modifier = Modifier.padding(top = Space.xs))
        }
    }
}

/** A length check under way, or its outcome: one result per ayah checked. */
internal class Lengths {
    var results by mutableStateOf<List<Elongation.Result>>(emptyList())
    var checking by mutableStateOf(false)
    var offline by mutableStateOf(false)
    /** The single ayah's result, when one was checked. */
    val result: Elongation.Result? get() = results.singleOrNull()
}

/**
 * The lengths of [recording] checked against the reciters, once it comes. The reciter's ayah is
 * fetched ahead, as the step opens, so the check is quick.
 */
@Composable
internal fun rememberLengths(surah: Int, ayah: Int, rail: AyahRail?, recording: FloatArray?): Lengths {
    val context = LocalContext.current
    val state = remember(surah, ayah) { Lengths().also { s -> HifzPreview.lengths?.let { s.results = listOf(it) } } }
    LaunchedEffect(surah, ayah) { if (Elongation.ENABLED && rail?.mean != null) ReciterAudio.file(context, surah, ayah) }
    LaunchedEffect(recording) {
        if (recording == null || rail?.mean == null) return@LaunchedEffect
        state.checking = true; state.offline = false; state.results = emptyList()
        val ref = ReciterAudio.file(context, surah, ayah)?.let { ReciterAudio.pcm(it) }
        if (ref == null) state.offline = true
        else state.results = listOf(withContext(Dispatchers.Default) { Elongation.check(rail, ref, recording) })
        state.checking = false
    }
    return state
}

/**
 * The rails of a whole surah for a review's length check, or null when any ayah lacks one (or its
 * words don't match the mushaf's), or the surah is too long to line up on the phone at once.
 */
internal fun surahRails(context: android.content.Context, surah: Int, words: List<List<String>>): List<AyahRail>? {
    val all = ReciteRail.get(context)
    val rails = words.indices.map { i -> all.of(surah, i + 1)?.takeIf { it.mean != null && it.words.size == words[i].size } ?: return null }
    val seconds = rails.sumOf { it.words.last().last - it.words.first().first } / 1000
    return rails.takeIf { seconds <= Elongation.SURAH_LIMIT_SECONDS }
}

/** As [rememberLengths], for a whole surah recited through in a review. */
@Composable
internal fun rememberSurahLengths(surah: Int, rails: List<AyahRail>?, recording: FloatArray?): Lengths {
    val context = LocalContext.current
    val state = remember(surah) { Lengths().also { s -> HifzPreview.surahLengths?.let { s.results = it } } }
    LaunchedEffect(surah) { if (Elongation.ENABLED) rails?.indices?.forEach { ReciterAudio.file(context, surah, it + 1) } }
    LaunchedEffect(recording) {
        if (recording == null || rails == null) return@LaunchedEffect
        state.checking = true; state.offline = false; state.results = emptyList()
        val refs = rails.indices.map { ReciterAudio.file(context, surah, it + 1)?.let { f -> ReciterAudio.pcm(f) } }
        if (refs.any { it == null }) state.offline = true
        else state.results = withContext(Dispatchers.Default) { Elongation.checkSurah(rails, refs.map { it!! }, recording) }.orEmpty()
        state.checking = false
    }
    return state
}

/** What the length check found, in a line: all as the reciters keep them, or which words stood out. */
@Composable
internal fun LengthLine(lengths: Lengths, words: List<List<String>>) {
    val results = lengths.results
    val checked = results.zip(words).mapNotNull { (r, w) -> (r as? Elongation.Result.Checked)?.let { it to w } }
    val anyChecked = checked.isNotEmpty()
    val fine = anyChecked && checked.all { it.first.flagged.isEmpty() }
    fun named(v: Elongation.Verdict) = checked.flatMap { (r, w) -> r.verdicts.indices.filter { r.verdicts[it] == v }.map { w[it] } }
        .joinToString("، ") { "⁨" + it + "⁩" }
    val lines = buildList {
        when {
            lengths.checking -> add(stringResource(R.string.hifz_len_checking))
            lengths.offline -> add(stringResource(R.string.hifz_len_offline))
            fine -> add(stringResource(R.string.hifz_len_fine))
            anyChecked -> {
                named(Elongation.Verdict.LONG).takeIf { it.isNotEmpty() }?.let { add(stringResource(R.string.hifz_len_long, it)) }
                named(Elongation.Verdict.SHORT).takeIf { it.isNotEmpty() }?.let { add(stringResource(R.string.hifz_len_short, it)) }
            }
            results.any { it == Elongation.Result.Noisy } -> add(stringResource(R.string.hifz_len_noisy))
        }
    }
    if (lines.isEmpty()) return
    val tint = when {
        fine -> Heard
        anyChecked -> Stretched
        else -> Nur.textSecondary
    }
    Row(
        Modifier.fillMaxWidth().animateContentSize().clip(RoundedCornerShape(18.dp)).background(tint.copy(alpha = 0.08f)).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(Icons.Rounded.GraphicEq, null, tint = tint, modifier = Modifier.size(20.dp).padding(top = 1.dp))
        Spacer(Modifier.width(10.dp))
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            lines.forEach { Text(it, style = Type.label.copy(color = tint)) }
            if (anyChecked) Text(stringResource(R.string.hifz_len_note), style = Type.caption)
        }
    }
}
