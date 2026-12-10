package org.adhkaar.app.session

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import org.adhkaar.app.R
import org.adhkaar.app.data.quran.Hifz
import org.adhkaar.app.data.quran.HifzStore
import org.adhkaar.app.data.quran.Quran
import org.adhkaar.app.ui.MainActivity
import java.time.LocalDate

/**
 * The memorisation review note: in the evening check, when a memorised surah's review has come
 * and hasn't been done today, one quiet note naming it. Tapping it opens memorisation.
 */
object HifzNotes {
    /** Sent as [Notifications.EXTRA_OPEN_COLLECTION]: MainActivity opens memorisation for it. */
    const val OPEN = "hifz"
    private const val ID = 1014

    fun onEvening(context: Context, today: LocalDate = LocalDate.now()) {
        val store = HifzStore.get(context)
        if (!store.reminder.value) return
        val due = Hifz.due(store.surahs.value, today).filter { it.reviewed != today }
        if (due.isEmpty()) return
        val names = due.take(3).joinToString(", ") { Quran.latinNames[it.surah - 1] } + if (due.size > 3) "…" else ""
        val text = context.getString(R.string.hifz_note_text, names)
        val manager = NotificationManagerCompat.from(context)
        if (!manager.areNotificationsEnabled()) return
        try {
            manager.notify(
                ID,
                NotificationCompat.Builder(context, Notifications.CHANNEL_GENTLE)
                    .setSmallIcon(R.drawable.ic_notification)
                    .setContentTitle(context.resources.getQuantityString(R.plurals.hifz_note_title, due.size, due.size))
                    .setContentText(text)
                    .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                    .setAutoCancel(true)
                    .setContentIntent(
                        PendingIntent.getActivity(
                            context, 322,
                            Intent(context, MainActivity::class.java)
                                .putExtra(Notifications.EXTRA_OPEN_COLLECTION, OPEN)
                                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                        ),
                    )
                    .build(),
            )
        } catch (_: SecurityException) {
        }
    }
}
