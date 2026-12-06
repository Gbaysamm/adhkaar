package org.adhkaar.app.session

import android.content.Context
import org.adhkaar.app.data.quran.Mushaf
import org.adhkaar.app.data.quran.QuranPlan
import org.adhkaar.app.data.quran.QuranReminder
import org.adhkaar.app.data.quran.QuranStore
import org.adhkaar.app.schedule.AlarmScheduler
import org.adhkaar.app.schedule.QuranReminderTimes
import java.time.LocalDate

/** The daily Qur'an reminder and al-Mulk at night, when their alarms fire (see AlarmScheduler.scheduleQuran). */
object QuranReminders {
    /** The day's Qur'an, as a reminder that can be held like the adhkaar collections. */
    const val QURAN = "quran"

    /** Today's share is read: let a held reminder go. Safe to call any time. */
    fun releaseIfDone(context: Context, day: LocalDate = LocalDate.now()) {
        val store = QuranStore.get(context)
        val status = org.adhkaar.app.data.quran.GoalMath.status(store.goal.value, store.log.value, day)
        if (status.share > 0 && status.todayLeft == 0) SessionLauncher.endCollection(context, QURAN)
    }

    /** "Time for today's Qur'an": quiet when the reminder is off or [day]'s target is already met. */
    fun onDaily(context: Context, day: LocalDate) {
        val store = QuranStore.get(context)
        // Recorded before arming the next, so the next is tomorrow's even if today's time is still to come.
        store.setReminderShown(QuranReminder.DAILY, day)
        AlarmScheduler.scheduleQuran(context)
        if (!store.settings.value.reminderOn) return
        showDaily(context, day)
    }

    /** al-Mulk at night: quiet when it's off or its pages were already read on [day]. */
    fun onMulk(context: Context, day: LocalDate) {
        val store = QuranStore.get(context)
        store.setReminderShown(QuranReminder.MULK, day)
        AlarmScheduler.scheduleQuran(context)
        if (!store.settings.value.mulkReminder) return
        if (QuranReminderTimes.allRead(store.log.value, day, QuranReminderTimes.MULK_PAGES)) return
        Notifications.showMulk(context)
    }

    /**
     * Posts the daily reminder unless [day]'s target is met (or [always], for the Test kit). The
     * target is the one the Qur'an tab shows: the goal's share for the day.
     */
    fun showDaily(context: Context, day: LocalDate = LocalDate.now(), always: Boolean = false) {
        val store = QuranStore.get(context)
        val status = org.adhkaar.app.data.quran.GoalMath.status(store.goal.value, store.log.value, day)
        val target = status.share
        val left = QuranReminderTimes.pagesLeft(target, status.today)
        if (left == 0 && !always) return
        // Its level, as the adhkaar have: a notification (the default), a page that comes up and
        // can be closed, or Lockdown until the share is read or paused. The last two go the way
        // the held adhkaar collections go, so they share one engine, one break and one release.
        val mode = org.adhkaar.app.data.SettingsStore.get(context).current.collectionMode(QURAN)
        if (mode != org.adhkaar.app.data.Strictness.GENTLE && left > 0) {
            SessionLauncher.onCollectionTime(context, QURAN)
            return
        }
        val behind = org.adhkaar.app.data.quran.GoalMath.behind(store.goal.value, store.log.value, day)
        Notifications.showQuranDaily(context, if (left == 0) target else left, startPage(context, day), behind)
    }

    /**
     * The next page to read, as the Qur'an tab picks it. The mushaf is only loaded for the chosen
     * surahs' pages, which no other order needs.
     */
    fun startPage(context: Context, day: LocalDate): Int {
        val store = QuranStore.get(context)
        return QuranPlan.startPage(store.settings.value, store.lastPage.value, store.pass.value, day, store.goal.value, store.log.value) { s ->
            Mushaf.get(context).pagesOfSurah(s)
        }
    }
}
