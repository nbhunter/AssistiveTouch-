package com.assistivetouch.app.util

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.provider.Settings
import com.assistivetouch.app.SettingsStore
import com.assistivetouch.app.receiver.KeepAliveReceiver
import com.assistivetouch.app.service.AssistiveTouchService

/**
 * Belt-and-braces keep-alive:
 *  - START_STICKY brings the service back after a crash,
 *  - an inexact 15-minute alarm re-checks it while the phone is idle,
 *  - boot + app-update receivers restore it after reboot or upgrade.
 *
 * Every path funnels through [ensureRunning], which respects the user's
 * master switch and the overlay permission.
 */
object KeepAlive {

    private const val REQUEST_CODE = 7710
    private const val INTERVAL_MS = 15 * 60 * 1000L

    fun schedule(context: Context) {
        try {
            val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
            val pending = PendingIntent.getBroadcast(
                context,
                REQUEST_CODE,
                Intent(context, KeepAliveReceiver::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            alarmManager.setInexactRepeating(
                AlarmManager.ELAPSED_REALTIME_WAKEUP,
                SystemClock.elapsedRealtime() + INTERVAL_MS,
                INTERVAL_MS,
                pending,
            )
        } catch (_: Throwable) {
            // Never crash over keep-alive; START_STICKY still covers us.
        }
    }

    fun cancel(context: Context) {
        try {
            val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
            val pending = PendingIntent.getBroadcast(
                context,
                REQUEST_CODE,
                Intent(context, KeepAliveReceiver::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            alarmManager.cancel(pending)
        } catch (_: Throwable) {
            // ignore
        }
    }

    /** Restart the overlay if the user wants it and the system allows it. */
    fun ensureRunning(context: Context) {
        val store = SettingsStore(context)
        if (!store.enabled) return
        if (!Settings.canDrawOverlays(context)) return
        AssistiveTouchService.start(context)
        ScheduleManager.scheduleNext(context)
    }
}
