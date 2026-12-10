package org.adhkaar.app.ui.components

import android.content.Context
import androidx.annotation.VisibleForTesting
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import org.adhkaar.app.ui.theme.Nur
import org.adhkaar.app.ui.theme.Type

/**
 * One-time tips: a small word the first time someone meets a feature, said once and never again.
 * Each has an id; once shown it's remembered on the phone.
 */
object Tips {
    const val SHARE_CARD = "share_card"
    const val HOLD_TO_SKIP = "hold_to_skip"
    const val AYAH_TAP = "ayah_tap"

    /** For renders: every tip shows, and stays. */
    @VisibleForTesting var preview = false

    private fun prefs(context: Context) = context.getSharedPreferences("tips", Context.MODE_PRIVATE)

    fun seen(context: Context, id: String): Boolean = !preview && prefs(context).getBoolean(id, false)

    fun markSeen(context: Context, id: String) {
        if (!preview) prefs(context).edit().putBoolean(id, true).apply()
    }
}

/**
 * Whether tip [id] shows now: once [ready] (the moment it's about has come), if it was never
 * shown, after a short beat; it stays for a few seconds and is then remembered as seen.
 */
@Composable
fun rememberTip(id: String, ready: Boolean, after: String? = null): Pair<Boolean, () -> Unit> {
    val context = LocalContext.current
    var shown by remember { mutableStateOf(Tips.preview) }
    LaunchedEffect(ready) {
        if (!ready || Tips.preview || Tips.seen(context, id)) return@LaunchedEffect
        // One tip at a time: one that comes [after] another waits until that one has been and gone.
        if (after != null && !Tips.seen(context, after)) return@LaunchedEffect
        delay(if (after != null) 7_000 else 700)
        Tips.markSeen(context, id)
        shown = true
        delay(5_500)
        shown = false
    }
    return shown to { shown = false }
}

/** Where a tip's arrow points from: above the bubble (UP), below it (DOWN), or none. */
enum class TipArrow { UP, DOWN, NONE }

/**
 * The tip itself: a dark bubble with a gold edge and a small spark, its arrow toward what it's
 * about. [arrowAt] places the arrow along the bubble's edge (start, centre or end) and [arrowInset]
 * how far in from that side. A tap puts it away.
 */
@Composable
fun TipBubble(
    text: String,
    visible: Boolean,
    modifier: Modifier = Modifier,
    arrow: TipArrow = TipArrow.UP,
    arrowAt: Alignment.Horizontal = Alignment.End,
    arrowInset: Dp = 30.dp,
    onDismiss: () -> Unit = {},
) {
    val fill = Color(0xFF2A2638)
    val origin = when (arrow) {
        TipArrow.UP -> TransformOrigin(if (arrowAt == Alignment.Start) 0.15f else if (arrowAt == Alignment.End) 0.85f else 0.5f, 0f)
        TipArrow.DOWN -> TransformOrigin(0.5f, 1f)
        TipArrow.NONE -> TransformOrigin(0.5f, 1f)
    }
    AnimatedVisibility(
        visible,
        modifier,
        enter = fadeIn(tween(300)) + scaleIn(tween(420, easing = org.adhkaar.app.ui.theme.Motion.emphasized), initialScale = 0.85f, transformOrigin = origin),
        exit = fadeOut(tween(250)) + scaleOut(tween(250), targetScale = 0.92f, transformOrigin = origin),
    ) {
        @Composable
        fun Pointer(up: Boolean) {
            val pad = when (arrowAt) {
                Alignment.Start -> Modifier.padding(start = arrowInset - 7.dp)
                Alignment.End -> Modifier.padding(end = arrowInset - 7.dp)
                else -> Modifier
            }
            Canvas(pad.size(14.dp, 7.dp)) {
                val p = Path().apply {
                    if (up) {
                        moveTo(0f, size.height); lineTo(size.width / 2, 0f); lineTo(size.width, size.height)
                    } else {
                        moveTo(0f, 0f); lineTo(size.width / 2, size.height); lineTo(size.width, 0f)
                    }
                    close()
                }
                drawPath(p, fill)
            }
        }
        Column(
            horizontalAlignment = arrowAt,
            modifier = Modifier.clickable(remember { MutableInteractionSource() }, indication = null, onClick = onDismiss),
        ) {
            if (arrow == TipArrow.UP) Pointer(up = true)
            Row(
                Modifier
                    .widthIn(max = 340.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(fill)
                    .border(1.dp, Nur.gold.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.AutoAwesome, null, tint = Nur.gold, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(8.dp))
                Text(text, style = Type.label.copy(fontSize = 13.sp, lineHeight = 18.sp))
            }
            if (arrow == TipArrow.DOWN) Pointer(up = false)
        }
    }
}

/**
 * A tip floating just above the element it's placed in (the counter), centred on it, its arrow
 * pointing down at it. Composed while the tip may show; empty and untouchable otherwise.
 */
@Composable
fun TipAbove(text: String, visible: Boolean, onDismiss: () -> Unit) {
    val gap = with(androidx.compose.ui.platform.LocalDensity.current) { 6.dp.roundToPx() }
    androidx.compose.ui.window.Popup(
        popupPositionProvider = object : androidx.compose.ui.window.PopupPositionProvider {
            override fun calculatePosition(
                anchorBounds: androidx.compose.ui.unit.IntRect,
                windowSize: androidx.compose.ui.unit.IntSize,
                layoutDirection: androidx.compose.ui.unit.LayoutDirection,
                popupContentSize: androidx.compose.ui.unit.IntSize,
            ) = androidx.compose.ui.unit.IntOffset(
                (anchorBounds.center.x - popupContentSize.width / 2).coerceIn(0, (windowSize.width - popupContentSize.width).coerceAtLeast(0)),
                anchorBounds.top - popupContentSize.height - gap,
            )
        },
    ) {
        TipBubble(text, visible, arrow = TipArrow.DOWN, arrowAt = Alignment.CenterHorizontally, onDismiss = onDismiss)
    }
}
