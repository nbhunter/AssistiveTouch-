package com.assistivetouch.app.util

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.assistivetouch.app.SettingsStore
import com.assistivetouch.app.receiver.KeepAliveReceiver
import java.util.Calendar

/**
 * Scheduled hours: show the orb only inside a time window (e.g. 08:00 – 22:00).
 *
 * Precision strategy — no special permissions needed:
 *  - a best-effort alarm at the next window boundary (exact when the user
 *    granted exact alarms, otherwise inexact),
 *  - an instant re-check every time the screen turns on (the service's
 *    screen receiver), which is when users actually pick the phone up.
 */
object ScheduleManager {

    private const val BOUNDARY_REQUEST = 7810

    /** Is the current time inside the configured window? */
    fun inWindow(store: SettingsStore, now: Calendar = Calendar.getInstance()): Boolean {
        val current = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
        val start = store.scheduleStart
        val end = store.scheduleEnd
        if (start == end) return true
        return if (start < end) {
            current >= start && current < end
        } else {
            // Overnight window (e.g. 22:00 – 08:00)
            current >= start || current < end
        }
    }

    /** Should the orb be hidden right now because of the schedule? */
    fun suppressed(store: SettingsStore): Boolean = store.scheduleEnabled && !inWindow(store)

    /** Format minutes-since-midnight as a short time label (e.g. "08:00"). */
    fun formatTime(minutes: Int): String {
        val m = ((minutes % 1440) + 1440) % 1440
        return String.format("%02d:%02d", m / 60, m % 60)
    }

    /** (Re)arm the boundary alarm; call whenever the schedule changes. */
    fun scheduleNext(context: Context) {
        val store = SettingsStore(context)
        if (!store.scheduleEnabled) return
        val at = nextBoundaryMillis(store) ?: return
        try {
            val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
            val pending = PendingIntent.getBroadcast(
                context,
                BOUNDARY_REQUEST,
                Intent(context, KeepAliveReceiver::class.java).setAction(ACTION_BOUNDARY),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            alarmManager.cancel(pending)
            val canExact = android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S &&
                alarmManager.canScheduleExactAlarms()
            if (canExact) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
            }
        } catch (_: Throwable) {
            // Inexact fallback already failed — screen-on checks still apply.
        }
    }

    fun cancel(context: Context) {
        try {
            val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
            val pending = PendingIntent.getBroadcast(
                context,
                BOUNDARY_REQUEST,
                Intent(context, KeepAliveReceiver::class.java).setAction(ACTION_BOUNDARY),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            alarmManager.cancel(pending)
        } catch (_: Throwable) {
            // ignore
        }
    }

    /** Epoch millis of the next window boundary after now, or null. */
    private fun nextBoundaryMillis(store: SettingsStore): Long? {
        val now = Calendar.getInstance()
        val candidates = ArrayList<Int>(2)
        candidates.add(store.scheduleStart)
        candidates.add(store.scheduleEnd)

        for (dayOffset in 0..2) {
            val day = (now.clone() as Calendar).apply {
                add(Calendar.DAY_OF_YEAR, dayOffset)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            for (minutes in candidates) {
                val at = (day.clone() as Calendar).apply {
                    set(Calendar.HOUR_OF_DAY, minutes / 60)
                    set(Calendar.MINUTE, minutes % 60)
                }.timeInMillis
                if (at > now.timeInMillis) return at
            }
        }
        return null
    }

    const val ACTION_BOUNDARY = "com.assistivetouch.app.action.SCHEDULE_BOUNDARY"
}
