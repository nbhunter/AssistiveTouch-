package com.assistivetouch.app.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.assistivetouch.app.util.KeepAlive
import com.assistivetouch.app.util.ScheduleManager

/**
 * Fired by the periodic keep-alive alarm and by schedule-boundary alarms.
 * Re-checks service liveness and re-arms the next schedule boundary.
 */
class KeepAliveReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        try {
            KeepAlive.ensureRunning(context)
        } catch (_: Throwable) {
            // ignore
        }
        try {
            ScheduleManager.scheduleNext(context)
        } catch (_: Throwable) {
            // ignore
        }
    }
}
