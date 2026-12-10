package org.adhkaar.app.session

import android.content.Context
import androidx.core.app.NotificationManagerCompat
import org.adhkaar.app.R
import org.adhkaar.app.data.Habit
import org.adhkaar.app.data.Milestones
import org.adhkaar.app.data.SettingsStore
import org.adhkaar.app.data.quran.GoalKind
import org.adhkaar.app.data.quran.GoalMath
import org.adhkaar.app.data.quran.GoalStatus
import org.adhkaar.app.data.quran.QuranStore
import org.adhkaar.app.data.quran.ReadingGoal
import java.time.LocalDate

/**
 * Quiet notes of progress, each told once: a milestone reached (the moment itself waits on Home),
 * and a Qur'an goal half read or done. They make no sound: good news can wait in the shade.
 * Off with Settings › Milestones and goals.
 */
object ProgressNotes {
    const val MILESTONE_ID = 1011
    const val GOAL_ID = 1012

    enum class GoalNote { HALF, DONE }

    /**
     * What a goal has to tell, if anything. A daily habit has none (each day's pages are their own
     * reward), nor a goal not begun or too small to have a half. Pure, for tests.
     */
    fun goalNote(goal: ReadingGoal, status: GoalStatus): GoalNote? = when {
        goal.kind == GoalKind.DAILY || status.startsIn != null -> null
        status.complete -> GoalNote.DONE
        status.total >= 4 && status.done * 2 >= status.total -> GoalNote.HALF
        else -> null
    }

    /**
     * A milestone reached and not yet seen: told once. Called when a session is finished (the
     * streak grows away from Home, in the session screen) and from the evening check, which also
     * catches pages of the Qur'an read without going back to Home.
     */
    fun milestones(context: Context) {
        if (!SettingsStore.get(context).current.progressNotes) return
        val moment = Milestones.pending(context, Habit.of(context).streak, QuranStore.get(context).log.value) ?: return
        if (!Milestones.markTold(context, moment)) return
        val res = context.resources
        val title = when {
            moment.khatm -> context.getString(R.string.milestone_khatm)
            moment.kind == Milestones.Kind.STREAK -> res.getQuantityString(R.plurals.progress_note_streak, moment.value, moment.value)
            else -> res.getQuantityString(R.plurals.progress_note_pages, moment.value, moment.value)
        }
        Notifications.showProgress(context, MILESTONE_ID, title, context.getString(org.adhkaar.app.ui.home.meaningRes(moment)))
    }

    /** The moment was seen on Home: its note has nothing left to say. */
    fun milestoneSeen(context: Context) = NotificationManagerCompat.from(context).cancel(MILESTONE_ID)

    /** A page was counted: the goal may now be half read, or done. */
    fun onPageRead(context: Context, today: LocalDate = LocalDate.now()) {
        if (!SettingsStore.get(context).current.progressNotes) return
        val store = QuranStore.get(context)
        if (!store.goalChosen) return
        val goal = store.goal.value
        val status = GoalMath.status(goal, store.log.value, today)
        val note = goalNote(goal, status) ?: return
        val prefs = context.getSharedPreferences("progress_notes", Context.MODE_PRIVATE)
        val key = "${goal.encode()}#${note.name}"
        val told = prefs.getStringSet("told", emptySet()).orEmpty()
        if (key in told) return
        // Done says all that half would have: half is never told after it.
        val add = if (note == GoalNote.DONE) setOf(key, "${goal.encode()}#${GoalNote.HALF.name}") else setOf(key)
        prefs.edit().putStringSet("told", (told + add).toList().takeLast(40).toSet()).apply()
        val (title, text) = when (note) {
            GoalNote.HALF -> context.getString(R.string.progress_note_goal_half_title) to
                context.getString(R.string.progress_note_goal_half_text, status.done, status.total)
            GoalNote.DONE -> context.getString(R.string.progress_note_goal_done_title) to
                context.resources.getQuantityString(R.plurals.progress_note_goal_done_text, status.total, status.total)
        }
        Notifications.showProgress(context, GOAL_ID, title, text)
    }
}
