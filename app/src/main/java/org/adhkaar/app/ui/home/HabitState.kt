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
    val log by quran.log.collectAsState()
    val goal by quran.goal.collectAsState()
    return remember(settings, history, log, goal, today) {
        val chosen = goal.takeIf { quran.goalChosen }
        Habit.status(state.firstSeen(), today) { Habit.kept(it, today, settings, history, log, chosen) }
    }
}
