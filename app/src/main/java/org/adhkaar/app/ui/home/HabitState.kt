package org.adhkaar.app.ui.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import org.adhkaar.app.data.Habit
import org.adhkaar.app.data.SessionState
import org.adhkaar.app.data.SettingsStore
import org.adhkaar.app.data.quran.QuranStore
import java.time.LocalDate

/** The habit as it stands, kept up to date as adhkaar are read, pages turned, or settings change. */
@Composable
fun rememberHabit(today: LocalDate = LocalDate.now()): Habit.Status {
    val context = LocalContext.current
    val state = remember { SessionState.get(context) }
    val quran = remember { QuranStore.get(context) }
    val settings by SettingsStore.get(context).flow.collectAsState()
    val history by state.historyFlow.collectAsState()
    val partial by state.partialFlow.collectAsState()
    val log by quran.log.collectAsState()
    val goal by quran.goal.collectAsState()
    return remember(settings, history, partial, log, goal, today) {
        val chosen = goal.takeIf { quran.goalChosen }
        val closed = org.adhkaar.app.data.SessionType.entries.associateWith { Habit.closedNow(settings, it) }
        val keptOn = { d: LocalDate -> Habit.kept(d, today, settings, history, log, chosen, partial) { closed.getValue(it) } }
        // As in Habit.of: the first day counts only if it was kept.
        val first = state.firstSeen()
        val since = if (keptOn(first) || !first.isBefore(today)) first else first.plusDays(1)
        Habit.withMends(context, today, { Habit.full(it, settings, history) }) { mended -> Habit.status(since, today, mended, keptOn) }
    }.first
}

/** A broken streak open to mending, if any (see [Habit.mend]); follows the same stores as [rememberHabit]. */
@Composable
fun rememberMend(today: LocalDate = LocalDate.now()): Habit.Mend? {
    val context = LocalContext.current
    val state = remember { SessionState.get(context) }
    val quran = remember { QuranStore.get(context) }
    val settings by SettingsStore.get(context).flow.collectAsState()
    val history by state.historyFlow.collectAsState()
    val partial by state.partialFlow.collectAsState()
    val log by quran.log.collectAsState()
    return remember(settings, history, partial, log, today) {
        val chosen = quran.goal.value.takeIf { quran.goalChosen }
        val closed = org.adhkaar.app.data.SessionType.entries.associateWith { Habit.closedNow(settings, it) }
        val keptOn = { d: LocalDate -> Habit.kept(d, today, settings, history, log, chosen, partial) { closed.getValue(it) } }
        val first = state.firstSeen()
        val since = if (keptOn(first) || !first.isBefore(today)) first else first.plusDays(1)
        Habit.withMends(context, today, { Habit.full(it, settings, history) }) { mended -> Habit.status(since, today, mended, keptOn) }.second
    }
}
