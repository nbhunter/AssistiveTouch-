package com.assistivetouch.app.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Settings
import com.assistivetouch.app.SettingsStore
import com.assistivetouch.app.util.KeepAlive

/**
 * Starts the floating button automatically after a reboot or an app update —
 * no user interaction needed once permissions were granted once.
 */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) {
            return
        }
        try {
            val store = SettingsStore(context)
            KeepAlive.schedule(context)

            val wanted = store.enabled &&
                (action == Intent.ACTION_MY_PACKAGE_REPLACED || store.autoStart)
            if (wanted && Settings.canDrawOverlays(context)) {
                KeepAlive.ensureRunning(context)
            }
        } catch (_: Throwable) {
            // A failed boot start must never crash the device's boot sequence.
        }
    }
}
