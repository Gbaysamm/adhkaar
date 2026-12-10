package org.adhkaar.app.ui.home

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import org.adhkaar.app.R
import org.adhkaar.app.data.AdhkaarRepository
import org.adhkaar.app.data.Behaviour
import org.adhkaar.app.data.BehaviourStore
import org.adhkaar.app.data.Pace
import org.adhkaar.app.data.PaceStore
import org.adhkaar.app.data.SessionState
import org.adhkaar.app.data.SessionType
import org.adhkaar.app.data.SettingsStore
import org.adhkaar.app.data.Streaks
import org.adhkaar.app.data.TimeMode
import org.adhkaar.app.schedule.AlarmScheduler
import org.adhkaar.app.ui.components.GlassSurface
import org.adhkaar.app.ui.components.Haptics
import org.adhkaar.app.ui.components.formatTime
import org.adhkaar.app.ui.components.pressable
import org.adhkaar.app.ui.settings.updateSettings
import org.adhkaar.app.ui.theme.Nur
import org.adhkaar.app.ui.theme.Radius
import org.adhkaar.app.ui.theme.Space
import org.adhkaar.app.ui.theme.Type
import java.time.LocalDate
import java.time.ZonedDateTime

/**
 * One suggestion at a time, made from what the person does (see [Behaviour]): only once enough
 * has been seen, always theirs to take or turn down, and quiet for a fortnight after.
 */
sealed interface Suggestion {
    val id: String
    val type: SessionType

    /** The reminder rings well before (or after) the time this session is really read. */
    data class MoveReminder(override val type: SessionType, val shift: Int, val at: ZonedDateTime) : Suggestion {
        override val id get() = "move_${type.key}"
    }

    /** Lighter for a while: [paused] for breaks taken, otherwise a week that felt like too much. */
    data class Lighter(override val type: SessionType, val from: Int, val to: Int, val paused: Boolean = false) : Suggestion {
        override val id get() = "lighter_${type.key}"
    }

    /** A week that felt easy: a few more. */
    data class More(override val type: SessionType, val from: Int, val to: Int) : Suggestion {
        override val id get() = "more_${type.key}"
    }
}

fun suggestion(context: Context, today: LocalDate = LocalDate.now()): Suggestion? {
    val behaviour = BehaviourStore.get(context)
    val records = behaviour.recent(today)
    val settings = SettingsStore.get(context).current
    val pace = PaceStore.get(context)
    val history = SessionState.get(context).historyFlow.value
    for (type in SessionType.entries) {
        val schedule = settings.schedule(type)
        if (!schedule.enabled) continue
        fun open(id: String) = !behaviour.suggestionQuiet(id, today)
        Behaviour.reminderShift(records, type)?.let { shift ->
            val fits = schedule.mode == TimeMode.FIXED || (schedule.offsetMinutes + shift) in 0..180
            val next = AlarmScheduler.nextTime(context, type)
            if (fits && next != null && open("move_${type.key}")) return Suggestion.MoveReminder(type, shift, next.plusMinutes(shift.toLong()))
        }
        if (pace.always) continue
        val (now, lighter, more) = pace.sizes(type)
        val floor = Pace.floor(AdhkaarRepository.forSession(context, type).map { it.id }, pace.essentials)
        when (Behaviour.verdict(records, type, today) { Streaks.isDone(history, it, type) }) {
            Behaviour.Verdict.LIGHTER -> if (now > floor && open("lighter_${type.key}")) return Suggestion.Lighter(type, now, lighter)
            Behaviour.Verdict.MORE -> if (more > now && open("more_${type.key}")) return Suggestion.More(type, now, more)
            null -> Unit
        }
        if (Behaviour.pausesOften(records, type) && now > floor && open("lighter_${type.key}")) {
            return Suggestion.Lighter(type, now, lighter, paused = true)
        }
    }
    return null
}

/** Takes [s]: moves the reminder, or changes the set. */
fun take(context: Context, s: Suggestion) {
    when (s) {
        is Suggestion.MoveReminder -> updateSettings(context) { settings ->
            val schedule = settings.schedule(s.type)
            val moved = if (schedule.mode == TimeMode.FIXED) {
                schedule.copy(fixedMinuteOfDay = Math.floorMod(schedule.fixedMinuteOfDay + s.shift, 24 * 60))
            } else {
                schedule.copy(offsetMinutes = (schedule.offsetMinutes + s.shift).coerceIn(0, 180))
            }
            if (s.type == SessionType.MORNING) settings.copy(morning = moved) else settings.copy(evening = moved)
        }
        is Suggestion.Lighter -> PaceStore.get(context).lighten(s.type)
        is Suggestion.More -> PaceStore.get(context).more(s.type)
    }
    BehaviourStore.get(context).quiet(s.id)
}

/**
 * A suggestion as a small story: what was noticed, what would change (now → then, side by
 * side), and one button to take it. The cross turns it down.
 */
@Composable
internal fun SuggestionCard(s: Suggestion, modifier: Modifier = Modifier, onAnswered: () -> Unit) {
    val context = LocalContext.current
    val view = LocalView.current
    val pace = remember { PaceStore.get(context) }
    val morning = s.type == SessionType.MORNING
    val session = stringResource(if (morning) R.string.suggest_session_morning else R.string.suggest_session_evening)

    val title: String
    val text: String
    val yes: String
    val change: Change
    when (s) {
        is Suggestion.MoveReminder -> {
            val minutes = kotlin.math.abs(s.shift)
            title = stringResource(if (s.shift > 0) R.string.suggest_move_title_later else R.string.suggest_move_title_earlier, session)
            text = stringResource(if (s.shift > 0) R.string.suggest_move_text_later else R.string.suggest_move_text_earlier, minutes)
            yes = stringResource(R.string.suggest_move_yes, formatTime(context, s.at))
            change = Change(
                formatTime(context, s.at.minusMinutes(s.shift.toLong())), formatTime(context, s.at),
                stringResource(if (morning) R.string.suggest_every_morning else R.string.suggest_every_evening),
            )
        }
        is Suggestion.Lighter -> {
            title = stringResource(R.string.suggest_lighter_title, session)
            text = stringResource(if (s.paused) R.string.suggest_lighter_text_paused else R.string.suggest_lighter_text_heavy)
            yes = stringResource(R.string.suggest_lighter_yes)
            change = sizeChange(s.type, s.from, s.to, pace)
        }
        is Suggestion.More -> {
            title = stringResource(R.string.suggest_more_title, session)
            text = stringResource(R.string.suggest_more_text)
            yes = stringResource(R.string.suggest_more_yes)
            change = sizeChange(s.type, s.from, s.to, pace)
        }
    }

    GlassSurface(modifier.fillMaxWidth(), RoundedCornerShape(Radius.card)) {
        // A warm light from the top corner: a word from the app, not a warning.
        Box(Modifier.matchParentSize().background(Brush.radialGradient(listOf(Nur.gold.copy(alpha = 0.16f), Color.Transparent), radius = 900f, center = androidx.compose.ui.geometry.Offset(0f, 0f))))
        Column(Modifier.padding(Space.gutter)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.AutoAwesome, null, tint = Nur.gold, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.suggest_overline), style = Type.overline.copy(color = Nur.gold), modifier = Modifier.weight(1f))
                Box(
                    Modifier.size(32.dp).pressable {
                        Haptics.tick(view)
                        BehaviourStore.get(context).quiet(s.id)
                        onAnswered()
                    },
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.Close, stringResource(R.string.suggest_no), tint = Nur.textTertiary, modifier = Modifier.size(18.dp)) }
            }
            // In order of weight: the question, what would change, why, and the one action.
            Text(title, style = Type.displayM.copy(fontSize = androidx.compose.ui.unit.TextUnit(26f, androidx.compose.ui.unit.TextUnitType.Sp)))
            Spacer(Modifier.height(Space.m))
            ChangeLine(change)
            Spacer(Modifier.height(Space.m))
            Text(text, style = Type.caption.copy(color = Nur.textTertiary))
            Spacer(Modifier.height(Space.l))
            // A quieter button than the session's own: gold-edged glass.
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .background(Nur.gold.copy(alpha = 0.12f), RoundedCornerShape(50))
                    .border(1.dp, Nur.gold.copy(alpha = 0.5f), RoundedCornerShape(50))
                    .pressable {
                        Haptics.confirm(view)
                        take(context, s)
                        onAnswered()
                    },
                contentAlignment = Alignment.Center,
            ) { Text(yes, style = Type.label.copy(color = Nur.gold)) }
        }
    }
}

/** What a suggestion changes: [from] → [to], a caption, and for sizes how far into the complete set. */
private class Change(val from: String, val to: String, val caption: String, val unit: String = "", val of: Int = 0, val fromSize: Int = 0, val toSize: Int = 0)

@Composable
private fun sizeChange(type: SessionType, from: Int, to: Int, pace: PaceStore): Change {
    val total = pace.progress(type).second
    return Change(
        "$from", "$to",
        stringResource(R.string.suggest_size_caption, pace.minutesFor(type, to), pace.minutesFor(type, from), to, total),
        unit = pluralStringResource(R.plurals.suggest_unit, to),
        of = total, fromSize = from, toSize = to,
    )
}

@Composable
private fun ChangeLine(c: Change) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            c.from,
            style = Type.displayM.copy(
                fontSize = androidx.compose.ui.unit.TextUnit(24f, androidx.compose.ui.unit.TextUnitType.Sp),
                color = Nur.textTertiary,
                textDecoration = androidx.compose.ui.text.style.TextDecoration.LineThrough,
            ),
        )
        Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, tint = Nur.gold.copy(alpha = 0.7f), modifier = Modifier.padding(horizontal = Space.s).size(18.dp))
        Text(c.to, style = Type.displayM.copy(fontSize = androidx.compose.ui.unit.TextUnit(34f, androidx.compose.ui.unit.TextUnitType.Sp), color = Nur.gold))
        if (c.unit.isNotEmpty()) {
            Spacer(Modifier.width(6.dp))
            Text(c.unit, style = Type.label.copy(color = Nur.gold.copy(alpha = 0.85f)), modifier = Modifier.padding(top = 8.dp))
        }
    }
    Text(c.caption, style = Type.caption.copy(color = Nur.textSecondary))
    if (c.of > 0) {
        // The complete set as a track: what it was (faint), what it would be (gold).
        Spacer(Modifier.height(Space.s))
        Box(Modifier.fillMaxWidth().height(6.dp).background(Color.White.copy(alpha = 0.08f), RoundedCornerShape(50))) {
            Box(Modifier.fillMaxWidth(c.fromSize.toFloat() / c.of).height(6.dp).background(Color.White.copy(alpha = 0.16f), RoundedCornerShape(50)))
            Box(Modifier.fillMaxWidth(c.toSize.toFloat() / c.of).height(6.dp).background(Nur.gold, RoundedCornerShape(50)))
        }
    }
}
