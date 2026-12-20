package com.assistivetouch.app.actions

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.Build
import android.provider.Settings
import android.view.accessibility.AccessibilityNodeInfo
import com.assistivetouch.app.R
import com.assistivetouch.app.service.AssistiveAccessibilityService
import com.assistivetouch.app.util.Ui

/**
 * Executes one [ActionItem]. Global actions (Home, Back, …) require the
 * accessibility service; everything else works with normal permissions.
 */
object ActionExecutor {

    fun execute(context: Context, item: ActionItem): Boolean {
        if (Build.VERSION.SDK_INT < item.minApi) {
            Ui.toast(context, R.string.toast_action_unavailable)
            return false
        }

        return when (item) {
            ActionItem.HOME -> global(context, AccessibilityService.GLOBAL_ACTION_HOME)
            ActionItem.BACK -> global(context, AccessibilityService.GLOBAL_ACTION_BACK)
            ActionItem.RECENTS -> global(context, AccessibilityService.GLOBAL_ACTION_RECENTS)
            ActionItem.NOTIFICATIONS -> global(context, AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS)
            ActionItem.QUICK_SETTINGS -> global(context, AccessibilityService.GLOBAL_ACTION_QUICK_SETTINGS)
            ActionItem.LOCK -> global(context, AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN)
            ActionItem.SCREENSHOT -> global(context, AccessibilityService.GLOBAL_ACTION_TAKE_SCREENSHOT)
            ActionItem.VOLUME_UP -> volume(context, AudioManager.ADJUST_RAISE)
            ActionItem.VOLUME_DOWN -> volume(context, AudioManager.ADJUST_LOWER)
            ActionItem.MUTE -> toggleMute(context)
            ActionItem.COPY -> textAction(
                context, AccessibilityNodeInfo.ACTION_COPY,
                R.string.toast_copied, R.string.toast_no_selection,
            )
            ActionItem.CUT -> textAction(
                context, AccessibilityNodeInfo.ACTION_CUT,
                R.string.toast_cut, R.string.toast_no_selection,
            )
            ActionItem.PASTE -> textAction(
                context, AccessibilityNodeInfo.ACTION_PASTE,
                R.string.toast_pasted, R.string.toast_nothing_to_paste,
            )
        }
    }

    /**
     * Cut / copy / paste on the currently focused text field through the
     * accessibility service — the same editing the selection toolbar offers,
     * reachable from the orb without reaching for the tiny handles.
     *
     * Only node *actions* are used: no text or screen content is ever read
     * (findFocus falls back to the active window when the service does not
     * retrieve window content, which is exactly the field being edited).
     */
    private fun textAction(context: Context, action: Int, okRes: Int, failRes: Int): Boolean {
        val service = AssistiveAccessibilityService.instance
        if (service == null) {
            Ui.toast(context, R.string.toast_accessibility_needed)
            return false
        }
        return try {
            val node = service.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
            if (node == null || !node.isEditable) {
                Ui.toast(context, R.string.toast_no_text_field)
                false
            } else {
                val ok = node.performAction(action)
                Ui.toast(context, if (ok) okRes else failRes)
                ok
            }
        } catch (_: Throwable) {
            Ui.toast(context, R.string.toast_no_text_field)
            false
        }
    }

    /** Toggle the ringer between normal and vibrate (iOS-style mute). */
    private fun toggleMute(context: Context): Boolean {
        return try {
            val audio = context.getSystemService(AudioManager::class.java) ?: return false
            if (audio.ringerMode == AudioManager.RINGER_MODE_NORMAL) {
                audio.ringerMode = AudioManager.RINGER_MODE_VIBRATE
                Ui.toast(context, R.string.toast_muted)
            } else {
                audio.ringerMode = AudioManager.RINGER_MODE_NORMAL
                Ui.toast(context, R.string.toast_ringer_on)
            }
            true
        } catch (_: Throwable) {
            false
        }
    }

    private fun global(context: Context, action: Int): Boolean {
        val service = AssistiveAccessibilityService.instance
        if (service == null) {
            Ui.toast(context, R.string.toast_accessibility_needed)
            return false
        }
        return service.performGlobal(action)
    }

    private fun volume(context: Context, direction: Int): Boolean {
        return try {
            val audio = context.getSystemService(AudioManager::class.java) ?: return false
            audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, direction, AudioManager.FLAG_SHOW_UI)
            true
        } catch (_: Throwable) {
            false
        }
    }

    /** Open the system accessibility settings so the user can flip our switch. */
    fun openAccessibilitySettings(context: Context) {
        try {
            context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Throwable) {
            // Some OEMs block the deep link; ignore.
        }
    }
}
