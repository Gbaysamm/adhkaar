package org.adhkaar.app.ui.share

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.Screenshot
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import org.adhkaar.app.R
import org.adhkaar.app.ui.components.Haptics
import org.adhkaar.app.ui.components.glass
import org.adhkaar.app.ui.components.pressable
import org.adhkaar.app.ui.theme.Nur
import org.adhkaar.app.ui.theme.Space
import org.adhkaar.app.ui.theme.Type

/**
 * Calls [onCapture] each time the person takes a screenshot of this screen (Android 14 and up;
 * older phones don't say, so nothing happens there). The system only reports captures of a
 * visible activity, so a screenshot taken elsewhere never reaches us.
 */
@Composable
fun OnScreenshot(onCapture: () -> Unit) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return
    val activity = LocalContext.current.findActivity() ?: return
    val latest by rememberUpdatedState(onCapture)
    DisposableEffect(activity) {
        val callback = Activity.ScreenCaptureCallback { latest() }
        runCatching { activity.registerScreenCaptureCallback(activity.mainExecutor, callback) }
        onDispose { runCatching { activity.unregisterScreenCaptureCallback(callback) } }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/** For renders: screens act as though a screenshot had just been taken, or the pick had begun. */
object ScreenshotPreview {
    @androidx.annotation.VisibleForTesting var shot = false
    @androidx.annotation.VisibleForTesting var picking = false
}

/** Counts screenshots of this screen; each new one shows the nudge again. */
@Composable
fun rememberScreenshots(): Int {
    var shots by remember { mutableIntStateOf(if (ScreenshotPreview.shot) 1 else 0) }
    OnScreenshot { shots++ }
    return shots
}

/**
 * "Screenshot taken — share a clean card instead?" A glass bar that drops in from the top after
 * a screenshot, holds for a few seconds and goes. Share opens the card for what's on screen.
 * [shots] is the screenshot count from [rememberScreenshots]; each change shows it again.
 */
@Composable
fun ScreenshotNudge(
    shots: Int,
    subject: String,
    modifier: Modifier = Modifier,
    onShare: () -> Unit,
) {
    val view = LocalView.current
    val still = ScreenshotPreview.shot
    var shown by remember { mutableIntStateOf(if (still) shots else 0) }
    LaunchedEffect(shots) {
        if (shots == 0 || still) return@LaunchedEffect
        // A beat after the system's own flash and thumbnail, so the two don't land together.
        delay(700)
        shown = shots
        Haptics.tick(view)
        delay(6500)
        shown = 0
    }
    AnimatedVisibility(
        visible = shown != 0 && shown == shots,
        modifier = modifier,
        enter = slideInVertically(spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessLow)) { -it / 2 } +
            fadeIn(tween(260)) + scaleIn(spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessLow), initialScale = 0.92f),
        exit = slideOutVertically(tween(260)) { -it / 3 } + fadeOut(tween(220)),
    ) {
        val shape = RoundedCornerShape(26.dp)
        Row(
            Modifier
                .padding(horizontal = Space.gutter)
                // Dark under the glass so the bar reads on the reader's pale paper as well as the sky.
                .background(Nur.ink.copy(alpha = 0.9f), shape)
                .glass(shape, level = 2)
                .padding(start = Space.m, end = 6.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(36.dp).clip(CircleShape).background(Nur.gold.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Screenshot, null, tint = Nur.gold, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(Space.m))
            Column(Modifier.weight(1f, fill = false), verticalArrangement = Arrangement.Center) {
                Text(stringResource(R.string.shot_title), style = Type.label.copy(color = Nur.textPrimary), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(stringResource(R.string.shot_body, subject), style = Type.caption.copy(color = Nur.textSecondary), maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.width(Space.m))
            Row(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Brush.horizontalGradient(listOf(Nur.gold, Color(0xFFE4B565))))
                    .pressable(haptic = true, shape = RoundedCornerShape(50)) {
                        shown = 0
                        onShare()
                    }
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.IosShare, null, tint = Nur.ink, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.shot_share), style = Type.label.copy(color = Nur.ink))
            }
        }
    }
}
