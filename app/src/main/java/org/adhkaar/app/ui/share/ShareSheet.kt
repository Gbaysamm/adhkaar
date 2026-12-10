package org.adhkaar.app.ui.share

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import kotlinx.coroutines.launch
import org.adhkaar.app.R
import org.adhkaar.app.data.SessionDhikr
import org.adhkaar.app.ui.components.NurOrb
import org.adhkaar.app.ui.components.PrimaryButton
import org.adhkaar.app.ui.components.SecondaryButton
import org.adhkaar.app.ui.components.glass
import org.adhkaar.app.ui.components.pressable
import org.adhkaar.app.ui.components.withHonorifics
import org.adhkaar.app.ui.theme.Auras
import org.adhkaar.app.ui.theme.Nur
import org.adhkaar.app.ui.theme.Space
import org.adhkaar.app.ui.theme.Type
import java.io.File
import kotlin.math.cos
import kotlin.math.sin

/**
 * A preview of the card, then the system share sheet. The card is captured exactly as shown, so
 * what you see is what is sent.
 */
@Composable
fun ShareSheet(dhikr: SessionDhikr, quran: Boolean = false, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val layer = rememberGraphicsLayer()
    // Arabic and English, or either alone (when both are there to choose from).
    val canChoose = dhikr.arabic.isNotBlank() && dhikr.translation.isNotBlank()
    var text by rememberSaveable { mutableStateOf(ShareText.BOTH) }
    val shown = remember(dhikr, text) { dhikr.forShare(text) }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.7f))
                .clickable(remember { MutableInteractionSource() }, null, onClick = onDismiss),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                Modifier
                    .padding(horizontal = Space.gutter)
                    .navigationBarsPadding()
                    .clickable(remember { MutableInteractionSource() }, null) {},
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // What is sent is the card alone: a plain rectangle, its night edge to edge, like
                // the day card. No frame around it and no rounded corners to show as a box.
                ShareCard(
                    shown,
                    quran = quran,
                    // A tall card is shown a little narrower, so it and the buttons fit on the screen.
                    modifier = Modifier
                        .fillMaxWidth(if (isLong(shown)) 0.72f else 1f)
                        .drawWithContent {
                            layer.record { this@drawWithContent.drawContent() }
                            drawLayer(layer)
                        },
                )
                if (canChoose) {
                    Spacer(Modifier.height(Space.l))
                    TextChoice(text) { text = it }
                }
                Spacer(Modifier.height(Space.l))
                Row(horizontalArrangement = Arrangement.spacedBy(Space.m)) {
                    SecondaryButton(stringResource(R.string.share_cancel), Modifier.weight(1f), onClick = onDismiss)
                    PrimaryButton(stringResource(R.string.share_action), Modifier.weight(1f), icon = Icons.Rounded.IosShare) {
                        scope.launch {
                            val bitmap = layer.toImageBitmap().asAndroidBitmap()
                            share(context, shown, bitmap)
                            onDismiss()
                        }
                    }
                }
            }
        }
    }
}

/**
 * The card: a 4:5 poster in the look of Today's "Reminder for today". Night glass lit warm from
 * the top edge, everything on one centred axis: what it is in a small glass badge, its name and
 * (in gold) its count or that it is the Qur'an, the Arabic as the hero (sized to fit, never cut),
 * the meaning in the serif, a gold ornament, and the source in gold. The app's name, quietly, at
 * the foot.
 */
@Composable
fun ShareCard(dhikr: SessionDhikr, modifier: Modifier = Modifier, quran: Boolean = false) {
    // A long ayah or dua (Ayat al-Kursi, the end of al-Baqarah) gets a tall story-shaped card, so
    // its words stay a size that can be read instead of shrinking to fit the usual 4:5.
    val long = isLong(dhikr)
    val arabicShare = if (dhikr.arabic.isBlank()) 0f else if (dhikr.translation.isBlank()) 1f else
        (dhikr.arabic.length / (dhikr.arabic.length + dhikr.translation.length * 0.75f)).coerceIn(0.40f, 0.62f)
    Box(
        modifier
            .aspectRatio(if (long) 9f / 16f else 4f / 5f)
            .background(Brush.verticalGradient(listOf(Color(0xFF1A1726), Color(0xFF110F1B), Color(0xFF0B0A12)))),
    ) {
        // A warm light from the top edge, gone by the middle; a breath of the evening's colour
        // low in a corner.
        Canvas(Modifier.fillMaxSize()) {
            drawRect(
                Brush.radialGradient(
                    0f to Nur.gold.copy(alpha = 0.16f), 1f to Color.Transparent,
                    center = Offset(size.width / 2, 0f), radius = size.width * 0.85f,
                ),
            )
            drawRect(
                Brush.radialGradient(
                    0f to Auras.evening.glows[0].copy(alpha = 0.18f), 1f to Color.Transparent,
                    center = Offset(size.width, size.height), radius = size.width * 0.9f,
                ),
            )
        }

        Column(
            Modifier.fillMaxSize().padding(start = 30.dp, end = 30.dp, top = 26.dp, bottom = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            KindBadge(quran)
            Spacer(Modifier.height(12.dp))
            Text(
                dhikr.title,
                style = Type.caption.copy(color = Nur.textTertiary, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold),
                textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            val detail = when {
                quran -> stringResource(R.string.share_quran)
                dhikr.count > 1 -> pluralStringResource(R.plurals.counter_times, dhikr.count, dhikr.count)
                else -> null
            }
            if (detail != null) {
                Spacer(Modifier.height(2.dp))
                Text(detail, style = Type.caption.copy(color = Nur.gold), textAlign = TextAlign.Center, maxLines = 1)
            }
            Spacer(Modifier.height(18.dp))
            // The words stay together: the Arabic, one gap, the meaning, as one group centred in
            // the space. Each may grow to its share of the height (that bound sizes its text), but
            // takes only what its lines need, so no empty band opens between them.
            androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                val gap = 18.dp
                val room = maxHeight - gap
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    if (dhikr.arabic.isNotBlank()) {
                        Box(Modifier.fillMaxWidth().heightIn(max = if (dhikr.translation.isBlank()) room + gap else room * arabicShare), contentAlignment = Alignment.Center) {
                            BasicText(
                                dhikr.arabic,
                                // An ayah is set in the mushaf's own script.
                                style = Type.arabicReading.copy(
                                    color = Nur.textPrimary, textAlign = TextAlign.Center, lineHeight = 1.85.em,
                                    fontFamily = if (quran) org.adhkaar.app.ui.theme.UthmanicHafs else Type.arabicReading.fontFamily,
                                ),
                                // A short dhikr or ayah fills the card as print would; a long one steps down to fit.
                                // In proportion with the rest of the card (owner: 46 sp read as shouting): a
                                // short line a little above the meaning, never a poster headline.
                                autoSize = TextAutoSize.StepBased(minFontSize = 12.sp, maxFontSize = when {
                                    dhikr.translation.isBlank() && dhikr.arabic.length <= 45 -> 34.sp
                                    dhikr.arabic.length <= 45 -> 30.sp
                                    dhikr.translation.isBlank() -> 30.sp
                                    long -> 26.sp
                                    else -> 28.sp
                                    // The mushaf's face is drawn smaller for its size: a step up to sit level.
                                }.let { if (quran) (it.value + 3).sp else it }, stepSize = 1.sp),
                            )
                        }
                        if (dhikr.translation.isNotBlank()) Spacer(Modifier.height(gap))
                    }
                    if (dhikr.translation.isNotBlank()) Box(
                        Modifier.fillMaxWidth().heightIn(max = if (dhikr.arabic.isNotBlank()) room * (1f - arabicShare) else room + gap),
                        contentAlignment = Alignment.Center,
                    ) {
                        BasicText(
                            withHonorifics(dhikr.translation),
                            style = androidx.compose.ui.text.TextStyle(
                                fontFamily = org.adhkaar.app.ui.theme.InstrumentSerif,
                                lineHeight = 1.32.em,
                                // Lines evened out, so no word is left alone on the last one.
                                lineBreak = androidx.compose.ui.text.style.LineBreak.Heading,
                                color = if (dhikr.arabic.isBlank()) Nur.textPrimary else Nur.textPrimary.copy(alpha = 0.86f),
                                textAlign = TextAlign.Center,
                            ),
                            autoSize = TextAutoSize.StepBased(
                                minFontSize = if (long) 11.5.sp else 10.5.sp,
                                maxFontSize = when {
                                    dhikr.arabic.isBlank() -> 30.sp
                                    dhikr.translation.length <= 80 -> 24.sp
                                    else -> 20.sp
                                },
                                stepSize = 0.5.sp,
                            ),
                        )
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            GoldOrnament(rule = 52.dp, star = 12.dp)
            Spacer(Modifier.height(12.dp))
            // Where it's from in gold, then the site to credit, quieter, on its own line.
            val source = dhikr.reference.substringBeforeLast(" · ")
            val site = dhikr.reference.substringAfterLast(" · ", "")
            Text(
                source,
                style = Type.caption.copy(color = Nur.gold, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold, fontSize = 12.sp),
                textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            if (site.isNotEmpty()) {
                Spacer(Modifier.height(2.dp))
                Text(site, style = Type.caption.copy(color = Nur.textTertiary, fontSize = 11.sp), textAlign = TextAlign.Center, maxLines = 1)
            }
            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                NurOrb(10.dp, float = false)
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.app_name), style = Type.caption.copy(color = Nur.textTertiary, fontSize = 10.sp))
            }
        }
    }
}

/** What a card carries: the Arabic and its meaning, or either alone. */
enum class ShareText { BOTH, ARABIC, ENGLISH }

/** [this] with only what [text] keeps; Arabic alone drops the translation's credit with it. */
internal fun SessionDhikr.forShare(text: ShareText): SessionDhikr = when (text) {
    ShareText.BOTH -> this
    ShareText.ARABIC -> copy(translation = "", reference = reference.substringBeforeLast(" · "))
    ShareText.ENGLISH -> copy(arabic = "")
}

/** Arabic and English, Arabic, or English: three glass pills, the chosen one lit. */
@Composable
private fun TextChoice(selected: ShareText, onSelect: (ShareText) -> Unit) {
    val view = androidx.compose.ui.platform.LocalView.current
    Row(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
        ShareText.entries.forEach { option ->
            val on = option == selected
            val edge by animateColorAsState(if (on) Nur.gold.copy(alpha = 0.8f) else Color.Transparent, label = "textEdge")
            Box(
                Modifier
                    .height(40.dp)
                    .glass(RoundedCornerShape(50), level = if (on) 2 else 1)
                    .border(1.dp, edge, RoundedCornerShape(50))
                    .pressable(scale = 0.95f) {
                        org.adhkaar.app.ui.components.Haptics.tick(view)
                        onSelect(option)
                    }
                    .padding(horizontal = Space.l),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    stringResource(
                        when (option) {
                            ShareText.BOTH -> R.string.share_text_both
                            ShareText.ARABIC -> R.string.share_text_arabic
                            ShareText.ENGLISH -> R.string.share_text_english
                        },
                    ),
                    style = Type.label.copy(fontSize = 13.sp, color = if (on) Nur.textPrimary else Nur.textSecondary),
                )
            }
        }
    }
}

/** Past this many letters (Arabic and meaning together) the card is tall: Ayat al-Kursi is about 900. */
private const val LONG_TEXT = 480

internal fun isLong(dhikr: SessionDhikr) = dhikr.arabic.length + dhikr.translation.length > LONG_TEXT

/** What it is (an ayah or a dhikr), in the small glass circle Today's card has in its corner. */
@Composable
private fun KindBadge(quran: Boolean) {
    Box(
        Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.06f))
            .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.22f), Color.White.copy(alpha = 0.06f))), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.material3.Icon(
            if (quran) Icons.AutoMirrored.Rounded.MenuBook else Icons.Rounded.FormatQuote,
            null, tint = Nur.gold, modifier = Modifier.size(18.dp),
        )
    }
}

private fun share(context: Context, dhikr: SessionDhikr, bitmap: Bitmap) {
    val text = listOf(dhikr.arabic, dhikr.translation, "— ${dhikr.reference}").filter { it.isNotBlank() }.joinToString("\n\n")
    shareImage(context, bitmap, "adhkaar-${dhikr.id}", text, context.getString(R.string.share_chooser_title))
}

/**
 * Hands [bitmap] to the system share sheet, with [text] for apps that take words rather than
 * images. The PNG goes in the cache's shared/ folder, which the FileProvider exposes.
 */
internal fun shareImage(context: Context, bitmap: Bitmap, name: String, text: String, chooserTitle: String) {
    val dir = File(context.cacheDir, "shared").apply { mkdirs() }
    val file = File(dir, "$name.png")
    file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
    val send = Intent(Intent.ACTION_SEND)
        .setType("image/png")
        .putExtra(Intent.EXTRA_STREAM, uri)
        .putExtra(Intent.EXTRA_TEXT, text)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    context.startActivity(Intent.createChooser(send, chooserTitle).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}
