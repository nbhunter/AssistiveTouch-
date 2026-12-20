package com.assistivetouch.app.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.assistivetouch.app.util.KeepAlive

/** Fired by the periodic alarm; re-checks that the service is alive. */
class KeepAliveReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        try {
            KeepAlive.ensureRunning(context)
        } catch (_: Throwable) {
            // ignore
        }
    }
}
