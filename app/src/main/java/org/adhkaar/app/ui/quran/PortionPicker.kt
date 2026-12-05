package org.adhkaar.app.ui.quran

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.adhkaar.app.R
import org.adhkaar.app.data.quran.Mushaf
import org.adhkaar.app.data.quran.Quran
import org.adhkaar.app.ui.components.GlassSegmented
import org.adhkaar.app.ui.components.Haptics
import org.adhkaar.app.ui.components.PrimaryButton
import org.adhkaar.app.ui.components.pressable
import org.adhkaar.app.ui.library.GlassTextField
import org.adhkaar.app.ui.settings.GlassDialog
import org.adhkaar.app.ui.theme.LocalAura
import org.adhkaar.app.ui.theme.Nur
import org.adhkaar.app.ui.theme.Space
import org.adhkaar.app.ui.theme.Type
import org.adhkaar.app.ui.theme.UthmanicHafs

/** Portions of the Qur'an to read through: any mix of surahs, juz and hizb. */
data class Portions(val surahs: List<Int> = emptyList(), val juz: List<Int> = emptyList(), val hizb: List<Int> = emptyList()) {
    val count get() = surahs.size + juz.size + hizb.size
    fun isEmpty() = count == 0

    /** The pages they take, as ranges in the mushaf's order. */
    fun ranges(mushaf: Mushaf): List<IntRange> =
        (surahs.map(mushaf::pagesOfSurah) + juz.map(mushaf::pagesOfJuz) + hizb.map(mushaf::pagesOfHizb)).sortedBy { it.first }

    fun pages(mushaf: Mushaf): Set<Int> = ranges(mushaf).flatMap { it.toList() }.toSet()
}

/**
 * Chooses portions, on three tabs: the 114 surahs (found by name in either script, or by number),
 * the 30 juz and the 60 hizb. Works on a draft, so nothing changes until Done.
 */
@Composable
fun PortionPicker(initial: Portions, onDismiss: () -> Unit, onDone: (Portions) -> Unit) {
    val context = LocalContext.current
    val mushaf = remember { Mushaf.get(context) }
    var chosen by remember { mutableStateOf(initial) }
    var tab by remember { mutableIntStateOf(if (initial.surahs.isEmpty() && initial.juz.isNotEmpty()) 1 else if (initial.surahs.isEmpty() && initial.hizb.isNotEmpty()) 2 else 0) }
    var query by remember { mutableStateOf("") }
    GlassDialog(stringResource(R.string.portion_title), onDismiss) {
        GlassSegmented(listOf(R.string.portion_surahs, R.string.portion_juz, R.string.portion_hizb).map { stringResource(it) }, tab) { tab = it }
        Spacer(Modifier.height(Space.s))
        Text(
            if (chosen.isEmpty()) stringResource(R.string.portion_none)
            else pluralStringResource(R.plurals.portion_count, chosen.count, chosen.count, chosen.pages(mushaf).size),
            style = Type.caption,
        )
        Spacer(Modifier.height(Space.s))
        AnimatedContent(tab, transitionSpec = { fadeIn(tween(200)).togetherWith(fadeOut(tween(120))) }, label = "portionTab") { t ->
            Column {
                if (t == 0) {
                    GlassTextField("", query, { query = it }, stringResource(R.string.quran_pick_search), singleLine = true)
                    Spacer(Modifier.height(Space.s))
                }
                LazyColumn(Modifier.fillMaxWidth().height(if (t == 0) 330.dp else 392.dp)) {
                    when (t) {
                        0 -> items((1..114).filter { org.adhkaar.app.data.quran.QuranSearch.surahMatches(it, query) }, key = { "s$it" }) { s ->
                            PortionRow(
                                "$s", Quran.latinNames[s - 1], null, Quran.arabicNames[s - 1], s in chosen.surahs,
                            ) { on -> chosen = chosen.copy(surahs = toggle(chosen.surahs, s, on)) }
                        }
                        1 -> items((1..30).toList(), key = { "j$it" }) { j ->
                            val (s, a) = Quran.juzStarts[j - 1]
                            PortionRow(
                                "$j", stringResource(R.string.quran_juz_n, j),
                                pluralStringResource(R.plurals.portion_meta, mushaf.pagesOfJuz(j).count(), "${Quran.latinNames[s - 1]} $a", mushaf.pagesOfJuz(j).count()),
                                null, j in chosen.juz,
                            ) { on -> chosen = chosen.copy(juz = toggle(chosen.juz, j, on)) }
                        }
                        else -> items((1..60).toList(), key = { "h$it" }) { h ->
                            val (s, a) = Quran.hizbStarts[h - 1]
                            PortionRow(
                                "$h", stringResource(R.string.portion_hizb_n, h),
                                pluralStringResource(R.plurals.portion_meta, mushaf.pagesOfHizb(h).count(), "${Quran.latinNames[s - 1]} $a", mushaf.pagesOfHizb(h).count()),
                                null, h in chosen.hizb,
                            ) { on -> chosen = chosen.copy(hizb = toggle(chosen.hizb, h, on)) }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(Space.m))
        PrimaryButton(stringResource(R.string.quran_done), Modifier.fillMaxWidth(), icon = null) { onDone(chosen) }
    }
}

private fun toggle(list: List<Int>, n: Int, on: Boolean) = (if (on) list + n else list - n).distinct().sorted()

@Composable
private fun PortionRow(number: String, title: String, meta: String?, arabic: String?, on: Boolean, onChange: (Boolean) -> Unit) {
    val view = LocalView.current
    val accent = LocalAura.current.accent
    val fill by animateColorAsState(if (on) accent else Color.White.copy(alpha = 0.08f), tween(180), label = "tick")
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .pressable(haptic = false) {
                Haptics.tick(view)
                onChange(!on)
            }
            .padding(horizontal = Space.s, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.m),
    ) {
        Text(number, style = Type.caption, modifier = Modifier.width(22.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = Type.bodyL.copy(color = Nur.textPrimary), maxLines = 1)
            if (meta != null) Text(meta, style = Type.caption, maxLines = 1)
        }
        if (arabic != null) Text(arabic, style = Type.bodyL.copy(fontFamily = UthmanicHafs, fontSize = 17.sp, color = Nur.textSecondary))
        Box(Modifier.size(22.dp).clip(CircleShape).background(fill), contentAlignment = Alignment.Center) {
            if (on) Icon(Icons.Rounded.Check, null, tint = Color.Black.copy(alpha = 0.8f), modifier = Modifier.size(15.dp))
        }
    }
}
