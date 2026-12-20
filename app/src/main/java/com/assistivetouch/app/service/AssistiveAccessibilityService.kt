package com.assistivetouch.app.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent

/**
 * Thin wrapper around [AccessibilityService] that exposes the few global
 * actions AssistiveTouch needs (Home, Back, Recents, Lock, Screenshot, …).
 *
 * The user must enable this service once in system settings; everything after
 * that (including boot auto-start) works without any further interaction.
 */
class AssistiveAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        instance = this
        serviceInfo = serviceInfo.apply {
            feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC
        }
        super.onServiceConnected()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Foreground tracking powers the "hide in selected apps" rule.
        // Only the package name is read — never screen content or text.
        if (event?.eventType == android.view.accessibility.AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            AssistiveTouchService.instance?.onForegroundApp(event.packageName?.toString())
        }
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        if (instance === this) instance = null
        super.onDestroy()
    }

    /** @return true when the global action was dispatched. */
    fun performGlobal(action: Int): Boolean = performGlobalAction(action)

    companion object {
        @Volatile
        var instance: AssistiveAccessibilityService? = null
            private set

        /** Is the user-facing accessibility service switched on? */
        fun isEnabled(context: Context): Boolean {
            val expected = ComponentName(context, AssistiveAccessibilityService::class.java)
            val flat = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
            ) ?: return false
            return flat.split(':').any { ComponentName.unflattenFromString(it) == expected }
        }

        /** True when the device can perform a system screenshot (Android 11+). */
        fun canTakeScreenshot(): Boolean =
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
    }
}
