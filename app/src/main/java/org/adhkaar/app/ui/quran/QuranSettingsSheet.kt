package org.adhkaar.app.ui.quran

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.adhkaar.app.R
import org.adhkaar.app.data.quran.PageTheme
import org.adhkaar.app.data.quran.QuranStore
import org.adhkaar.app.data.quran.ReadingOrder
import org.adhkaar.app.ui.components.GlassSegmented
import org.adhkaar.app.ui.components.GlassSwitch
import org.adhkaar.app.ui.components.PrimaryButton
import org.adhkaar.app.ui.components.glass
import org.adhkaar.app.ui.components.pressable
import org.adhkaar.app.ui.settings.GlassDialog
import org.adhkaar.app.ui.theme.Space
import org.adhkaar.app.ui.theme.Type

/** How reading works: how long a page takes, how pages look, what each day opens on. The goal and the reminders are on the goal page. */
@Composable
fun QuranSettingsSheet(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val store = remember { QuranStore.get(context) }
    val s by store.settings.collectAsState()
    GlassDialog(stringResource(R.string.quran_settings), onDismiss) {
        Column(Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState())) {
            Label(stringResource(R.string.quran_set_time), stringResource(R.string.quran_set_time_hint))
            // From a quick silent reading to a slow recitation.
            val times = listOf(30, 60, 90, 120, 180)
            GlassSegmented(times.map { "${it / 60}:${"%02d".format(it % 60)}" }, times.indexOf(s.secondsPerPage).coerceAtLeast(0)) { i ->
                store.update { it.copy(secondsPerPage = times[i]) }
            }
            Label(stringResource(R.string.quran_set_theme), null)
            val themes = PageTheme.entries
            GlassSegmented(
                listOf(R.string.quran_theme_auto, R.string.quran_theme_sepia, R.string.quran_theme_night, R.string.quran_theme_white).map { stringResource(it) },
                themes.indexOf(s.theme),
            ) { i -> store.update { it.copy(theme = themes[i]) } }
            Label(stringResource(R.string.quran_set_order), stringResource(R.string.quran_set_order_hint))
            // Chosen surahs are a goal now; the order is where you stopped, or a page at random.
            val orders = listOf(ReadingOrder.CONTINUE, ReadingOrder.RANDOM)
            GlassSegmented(
                listOf(R.string.quran_order_continue, R.string.quran_order_random).map { stringResource(it) },
                orders.indexOf(s.order).coerceAtLeast(0),
            ) { i -> store.update { it.copy(order = orders[i]) } }
            Spacer(Modifier.height(Space.l))
            Field(stringResource(R.string.quran_set_sunnah), stringResource(R.string.quran_set_sunnah_hint)) {
                GlassSwitch(s.sunnahSurahs, { on -> store.update { it.copy(sunnahSurahs = on) } })
            }
        }
        Spacer(Modifier.height(Space.l))
        PrimaryButton(stringResource(R.string.quran_done), Modifier.fillMaxWidth(), icon = null, onClick = onDismiss)
    }
}

/** The day's reading at a set or a random time, how firmly, and al-Mulk at night. */
@Composable
internal fun QuranReminderSettings() {
    val context = LocalContext.current
    val store = remember { QuranStore.get(context) }
    val s by store.settings.collectAsState()
    // Which time is being picked: the set time, the window's start or end, or al-Mulk's.
    var picking by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf<String?>(null) }
    Spacer(Modifier.height(Space.l))
    Field(stringResource(R.string.quran_set_reminder), stringResource(R.string.quran_set_reminder_hint)) {
        GlassSwitch(s.reminderOn, { on -> store.update { it.copy(reminderOn = on) } })
    }
    if (s.reminderOn) {
        Spacer(Modifier.height(Space.s))
        GlassSegmented(
            listOf(stringResource(R.string.quran_rem_fixed), stringResource(R.string.quran_rem_random)),
            if (s.reminderRandom) 1 else 0,
        ) { i -> store.update { it.copy(reminderRandom = i == 1) } }
        Spacer(Modifier.height(Space.s))
        if (!s.reminderRandom) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.quran_rem_time), style = Type.label, modifier = Modifier.weight(1f))
                TimeChip(clock(context, s.reminderMinute)) { picking = "fixed" }
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.quran_rem_between), style = Type.label)
                    Text(stringResource(R.string.quran_rem_between_hint), style = Type.caption)
                }
                TimeChip(clock(context, s.reminderWindowStart)) { picking = "start" }
                Text("–", style = Type.label, modifier = Modifier.padding(horizontal = 6.dp))
                TimeChip(clock(context, s.reminderWindowEnd)) { picking = "end" }
            }
        }
    }
    if (s.reminderOn) {
        // How firmly it reminds: the same setting as the main Settings' "Daily Qur'an".
        val app by org.adhkaar.app.data.SettingsStore.get(context).flow.collectAsState()
        val levels = listOf(org.adhkaar.app.data.Strictness.GENTLE, org.adhkaar.app.data.Strictness.FULL_SCREEN, org.adhkaar.app.data.Strictness.LOCKDOWN)
        Label(stringResource(R.string.quran_set_level), stringResource(R.string.collection_mode_hint_quran))
        GlassSegmented(
            listOf(R.string.mode_gentle, R.string.mode_full_screen, R.string.mode_lockdown).map { stringResource(it) },
            levels.indexOf(app.collectionMode("quran")).coerceAtLeast(0),
        ) { i ->
            org.adhkaar.app.ui.settings.updateSettings(context) { a -> a.copy(collectionModes = a.collectionModes + ("quran" to levels[i])) }
        }
        // Lockdown without what it needs would quietly act as Full screen: say so, and a tap fixes it.
        val resume = org.adhkaar.app.ui.components.rememberResumeTick()
        val missing = remember(app.collectionMode("quran"), resume) {
            if (app.collectionMode("quran") == org.adhkaar.app.data.Strictness.LOCKDOWN)
                org.adhkaar.app.setup.Requirement.missingRequired(context, org.adhkaar.app.data.Strictness.LOCKDOWN) else emptyList()
        }
        if (missing.isNotEmpty()) {
            Spacer(Modifier.height(Space.s))
            Text(
                stringResource(R.string.quran_lockdown_needs, missing.joinToString(", ") { context.getString(it.title) }),
                style = Type.caption.copy(color = org.adhkaar.app.ui.theme.LocalAura.current.accent),
                modifier = Modifier.clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
                    .pressable(onClick = { org.adhkaar.app.setup.Requirement.open(context, missing.first()) })
                    .padding(vertical = 6.dp),
            )
        }
    }
    Spacer(Modifier.height(Space.l))
    Field(stringResource(R.string.quran_set_mulk), stringResource(R.string.quran_set_mulk_hint)) {
        GlassSwitch(s.mulkReminder, { on -> store.update { it.copy(mulkReminder = on) } })
    }
    if (s.mulkReminder) {
        Spacer(Modifier.height(Space.s))
        val afterIsha = s.mulkMinute == org.adhkaar.app.data.quran.QuranSettings.MULK_AFTER_ISHA
        GlassSegmented(
            listOf(stringResource(R.string.quran_mulk_after_isha), if (afterIsha) stringResource(R.string.quran_mulk_set) else clock(context, s.mulkMinute)),
            if (afterIsha) 0 else 1,
        ) { i ->
            if (i == 0) store.update { it.copy(mulkMinute = org.adhkaar.app.data.quran.QuranSettings.MULK_AFTER_ISHA) } else picking = "mulk"
        }
    }
    picking?.let { which ->
        val initial = when (which) {
            "start" -> s.reminderWindowStart
            "end" -> s.reminderWindowEnd
            "mulk" -> if (s.mulkMinute >= 0) s.mulkMinute else 21 * 60
            else -> s.reminderMinute
        }
        org.adhkaar.app.ui.settings.TimeDialog(initial, onDismiss = { picking = null }) { m ->
            store.update {
                when (which) {
                    "start" -> it.copy(reminderWindowStart = m)
                    "end" -> it.copy(reminderWindowEnd = m)
                    "mulk" -> it.copy(mulkMinute = m)
                    else -> it.copy(reminderMinute = m)
                }
            }
            picking = null
        }
    }
}

/** A time to tap and change: a small glass chip, as wide as the time. */
@Composable
private fun TimeChip(time: String, onClick: () -> Unit) {
    androidx.compose.foundation.layout.Box(
        Modifier
            .height(36.dp)
            .pressable(haptic = true, shape = androidx.compose.foundation.shape.RoundedCornerShape(50), onClick = onClick)
            .then(Modifier.glass(androidx.compose.foundation.shape.RoundedCornerShape(50), level = 2))
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(time, style = Type.label.copy(fontFeatureSettings = "tnum", color = org.adhkaar.app.ui.theme.LocalAura.current.accent), maxLines = 1)
    }
}

/** A minute of the day as the phone writes times (12- or 24-hour). */
private fun clock(context: android.content.Context, minute: Int): String =
    android.text.format.DateFormat.getTimeFormat(context).format(
        java.util.Calendar.getInstance().apply { set(java.util.Calendar.HOUR_OF_DAY, minute / 60); set(java.util.Calendar.MINUTE, minute % 60) }.time,
    )

@Composable
private fun Label(title: String, hint: String?) {
    Spacer(Modifier.height(Space.l))
    Text(title, style = Type.label)
    if (hint != null) Text(hint, style = Type.caption)
    Spacer(Modifier.height(Space.s))
}

@Composable
private fun Field(title: String, hint: String, trailing: @Composable () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = Type.label)
            Text(hint, style = Type.caption)
        }
        trailing()
    }
}
