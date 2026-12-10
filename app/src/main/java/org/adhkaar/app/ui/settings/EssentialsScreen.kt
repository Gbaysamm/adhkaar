package org.adhkaar.app.ui.settings

import org.adhkaar.app.ui.components.digits
import org.adhkaar.app.ui.components.appLocale
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import org.adhkaar.app.R
import org.adhkaar.app.data.AdhkaarRepository
import org.adhkaar.app.data.Pace
import org.adhkaar.app.data.PaceStore
import org.adhkaar.app.data.Pacing
import org.adhkaar.app.data.SessionDhikr
import org.adhkaar.app.data.SessionType
import org.adhkaar.app.ui.components.AuraBackground
import org.adhkaar.app.ui.components.GlassIconButton
import org.adhkaar.app.ui.components.GlassSurface
import org.adhkaar.app.ui.components.Haptics
import org.adhkaar.app.ui.components.PrimaryButton
import org.adhkaar.app.ui.components.pressable
import org.adhkaar.app.ui.theme.LocalAura
import org.adhkaar.app.ui.theme.Nur
import org.adhkaar.app.ui.theme.Space
import org.adhkaar.app.ui.theme.Type

/** Every adhkaar of the morning and evening once, in the order they're read (morning first). */
internal fun essentialsChoices(context: android.content.Context): List<SessionDhikr> {
    val morning = AdhkaarRepository.forSession(context, SessionType.MORNING)
    val evening = AdhkaarRepository.forSession(context, SessionType.EVENING)
    val seen = morning.map { it.id }.toSet()
    return morning + evening.filter { it.id !in seen }
}

/** The words that tell an adhkaar apart: after the basmala, which the surahs all open with. */
private fun firstWords(arabic: String): String {
    val text = arabic.trim()
    if (!text.startsWith("بِسْمِ")) return text
    val end = Regex("الرَّحِيمِ|الرَّحِيم").find(text)?.range?.last ?: return text
    return text.substring(end + 1).trim().ifEmpty { text }
}

/** Text without vowel marks or punctuation, to compare a title with the words it may quote. */
private fun bare(text: String): String =
    firstWords(text).filter { !(it in 'ً'..'ٟ' || it == 'ٰ' || it in 'ۖ'..'ۭ' || it in "«»\"'.,،") }.trim()

/** The first words, cut at a whole word with an ellipsis (never mid-letter), to fit one line. */
private fun opening(arabic: String, letters: Int = 34): String {
    val text = firstWords(arabic)
    // Count letters only: the vowel marks take no width of their own.
    fun isMark(c: Char) = c in 'ً'..'ٟ' || c == 'ٰ' || c in 'ۖ'..'ۭ'
    var seen = 0
    var end = text.length
    for (i in text.indices) {
        if (!isMark(text[i])) seen++
        if (seen > letters) { end = i; break }
    }
    if (end == text.length) return text
    val cut = text.lastIndexOf(' ', end).takeIf { it > end / 2 } ?: end
    return text.substring(0, cut).trimEnd('،', ',', ' ') + " …"
}

/** About how many minutes the morning's essentials take. */
private fun minutes(items: List<SessionDhikr>, chosen: Set<String>): Int {
    val millis = items.filter { it.id in chosen }.sumOf { Pacing.minMillisPerCount(it.arabic, it.translation) * it.count }
    return kotlin.math.ceil(millis * 1.3 / 60_000.0).toInt().coerceAtLeast(1)
}

/**
 * Your essentials: the adhkaar every set keeps, whatever the pace, so a short day still holds
 * what matters most to you. Starts from the recommended seven (the protection adhkaar), each
 * marked; tap to add or take away. The foot says how many and how long, and saves.
 */
@Composable
fun EssentialsScreen(onDone: () -> Unit) {
    val context = LocalContext.current
    val view = LocalView.current
    val pace = remember { PaceStore.get(context) }
    val items = remember { essentialsChoices(context) }
    var chosen by remember { mutableStateOf(pace.essentials.filter { id -> items.any { it.id == id } }.toSet()) }
    val recommended = chosen == Pace.ESSENTIALS
    Dialog(onDismissRequest = onDone, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        AuraBackground(Modifier.fillMaxSize().testTag("essentials")) {
            LazyColumn(
                Modifier.fillMaxSize().statusBarsPadding(),
                contentPadding = PaddingValues(start = Space.gutter, end = Space.gutter, bottom = 150.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item {
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = Space.xs).offset(x = Space.iconEdge - Space.gutter),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        GlassIconButton(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.library_back), onClick = onDone)
                        Spacer(Modifier.weight(1f))
                        if (!recommended) {
                            Text(
                                stringResource(R.string.essentials_recommended_use),
                                style = Type.label.copy(color = LocalAura.current.accent),
                                modifier = Modifier
                                    .offset(x = Space.gutter - Space.iconEdge)
                                    .clip(RoundedCornerShape(50))
                                    .pressable { chosen = Pace.ESSENTIALS }
                                    .padding(horizontal = Space.m, vertical = Space.s),
                            )
                        }
                    }
                    Spacer(Modifier.height(Space.s))
                    Text(stringResource(R.string.essentials_title), style = Type.displayL)
                    Spacer(Modifier.height(Space.s))
                    Text(stringResource(R.string.essentials_text), style = Type.bodyM)
                    Spacer(Modifier.height(Space.l))
                }
                items(items, key = { it.id }) { d ->
                    EssentialRow(d, d.id in chosen, d.id in Pace.ESSENTIALS) {
                        Haptics.tick(view)
                        chosen = if (d.id in chosen) chosen - d.id else chosen + d.id
                    }
                }
            }
            // The foot: how many and how long, and save. A short fade, then solid, so the list
            // never shows through the words.
            Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth()) {
                Box(Modifier.fillMaxWidth().height(40.dp).background(Brush.verticalGradient(listOf(Color.Transparent, Nur.ink))))
                Column(
                    Modifier
                        .fillMaxWidth()
                        .background(Nur.ink)
                        .navigationBarsPadding()
                        .padding(start = Space.gutter, end = Space.gutter, bottom = Space.l),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                Text(
                    if (chosen.isEmpty()) stringResource(R.string.essentials_none)
                    else pluralStringResource(R.plurals.essentials_summary, chosen.size, chosen.size, minutes(items, chosen)),
                    style = Type.caption.copy(color = Nur.textSecondary),
                )
                Spacer(Modifier.height(Space.m))
                PrimaryButton(stringResource(R.string.essentials_save), icon = null, enabled = chosen.isNotEmpty()) {
                    if (chosen == Pace.ESSENTIALS) pace.resetEssentials() else pace.essentials = chosen
                    onDone()
                }
                }
            }
        }
    }
}

/** One adhkaar: a check, its name and first words, how many times; the recommended ones marked. */
@Composable
private fun EssentialRow(d: SessionDhikr, chosen: Boolean, recommended: Boolean, onToggle: () -> Unit) {
    val accent = LocalAura.current.accent
    val edge by animateColorAsState(if (chosen) accent.copy(alpha = 0.55f) else Color.Transparent, tween(200), label = "edge")
    val check by animateFloatAsState(if (chosen) 1f else 0f, spring(dampingRatio = 0.55f, stiffness = 600f), label = "check")
    // A list of many rows: a tighter corner than a single card, so they stack as a list.
    val shape = RoundedCornerShape(20.dp)
    GlassSurface(
        Modifier.fillMaxWidth().border(1.5.dp, edge, shape),
        shape,
        level = if (chosen) 2 else 1,
        onClick = onToggle,
        haptic = false,
    ) {
        Row(Modifier.padding(horizontal = Space.l, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = check))
                    .border(1.5.dp, if (chosen) accent else Color.White.copy(alpha = 0.25f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Rounded.Check, null, tint = Color.White,
                    modifier = Modifier.size(16.dp).graphicsLayer { scaleX = check; scaleY = check; alpha = check },
                )
            }
            Spacer(Modifier.width(Space.m))
            Column(Modifier.weight(1f)) {
                // A fixed height, chip or not, so every row's title sits at the same place.
                Row(Modifier.height(22.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(d.title, style = Type.label, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    if (d.count > 1) {
                        Spacer(Modifier.width(Space.s))
                        Text("×" + digits(d.count), style = Type.caption.copy(color = Nur.textTertiary))
                    }
                    if (recommended) {
                        Spacer(Modifier.width(Space.s))
                        Text(
                            stringResource(R.string.essentials_recommended),
                            style = Type.caption.copy(color = Nur.gold, fontSize = 10.sp),
                            maxLines = 1,
                            modifier = Modifier
                                .background(Nur.gold.copy(alpha = 0.12f), RoundedCornerShape(50))
                                .padding(horizontal = 7.dp, vertical = 2.dp),
                        )
                    }
                }
                // In Arabic a title is often the opening words themselves: then they aren't repeated.
                if (!bare(d.arabic).startsWith(bare(d.title))) {
                    Spacer(Modifier.height(2.dp))
                    // One line of the same height in every row, its words centred in it: the marks
                    // above some letters no longer push one row's Arabic closer to its title.
                    Text(
                        opening(d.arabic),
                        style = Type.arabicAccent.copy(
                            fontSize = 16.sp, lineHeight = 30.sp, color = Nur.textSecondary,
                            lineHeightStyle = androidx.compose.ui.text.style.LineHeightStyle(
                                androidx.compose.ui.text.style.LineHeightStyle.Alignment.Center,
                                androidx.compose.ui.text.style.LineHeightStyle.Trim.None,
                            ),
                        ),
                        maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Right,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}
