package com.assistivetouch.app

import android.content.Context
import android.content.SharedPreferences
import com.assistivetouch.app.actions.ActionItem

/**
 * All user preferences, backed by a single [SharedPreferences] file.
 * The overlay service and the settings screen share this store.
 */
class SettingsStore(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /** Master switch: is the floating button supposed to be visible? */
    var enabled: Boolean
        get() = prefs.getBoolean(KEY_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_ENABLED, value).apply()

    /** Floating button diameter in dp (iOS-like range). */
    var buttonSizeDp: Int
        get() = prefs.getInt(KEY_SIZE, DEFAULT_SIZE_DP).coerceIn(MIN_SIZE_DP, MAX_SIZE_DP)
        set(value) = prefs.edit().putInt(KEY_SIZE, value.coerceIn(MIN_SIZE_DP, MAX_SIZE_DP)).apply()

    /** Glass opacity in percent (30–100). */
    var opacity: Int
        get() = prefs.getInt(KEY_OPACITY, DEFAULT_OPACITY).coerceIn(MIN_OPACITY, MAX_OPACITY)
        set(value) = prefs.edit().putInt(KEY_OPACITY, value.coerceIn(MIN_OPACITY, MAX_OPACITY)).apply()

    /** Vibrate on taps. */
    var haptics: Boolean
        get() = prefs.getBoolean(KEY_HAPTICS, true)
        set(value) = prefs.edit().putBoolean(KEY_HAPTICS, value).apply()

    /** Restart automatically after a reboot. */
    var autoStart: Boolean
        get() = prefs.getBoolean(KEY_AUTO_START, true)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_START, value).apply()

    /** Saved button position (physical pixels, top-left of the button). */
    var buttonXPx: Int
        get() = prefs.getInt(KEY_POS_X, Int.MIN_VALUE)
        set(value) = prefs.edit().putInt(KEY_POS_X, value).apply()

    var buttonYPx: Int
        get() = prefs.getInt(KEY_POS_Y, Int.MIN_VALUE)
        set(value) = prefs.edit().putInt(KEY_POS_Y, value).apply()

    val hasSavedPosition: Boolean
        get() = prefs.contains(KEY_POS_X) && prefs.contains(KEY_POS_Y)

    /**
     * Gesture performed on the orb while collapsed: an [ActionItem].id or
     * [GESTURE_NONE]. Double-tap delays the single-tap menu open slightly
     * only while it is configured.
     */
    var doubleTapAction: String
        get() = prefs.getString(KEY_DOUBLE_TAP, GESTURE_NONE) ?: GESTURE_NONE
        set(value) = prefs.edit().putString(KEY_DOUBLE_TAP, value).apply()

    var longPressAction: String
        get() = prefs.getString(KEY_LONG_PRESS, GESTURE_NONE) ?: GESTURE_NONE
        set(value) = prefs.edit().putString(KEY_LONG_PRESS, value).apply()

    /** Ordered package names of app shortcuts shown in the menu. */
    fun appShortcuts(): List<String> =
        prefs.getString(KEY_SHORTCUTS, "")
            ?.split(",")
            ?.filter { it.isNotBlank() }
            ?: emptyList()

    /** @return false when the cap ([MAX_APP_SHORTCUTS]) is reached. */
    fun addAppShortcut(packageName: String): Boolean {
        val list = appShortcuts().toMutableList()
        if (list.contains(packageName)) return true
        if (list.size >= MAX_APP_SHORTCUTS) return false
        list.add(packageName)
        prefs.edit().putString(KEY_SHORTCUTS, list.joinToString(",")).apply()
        return true
    }

    fun removeAppShortcut(packageName: String) {
        val list = appShortcuts().toMutableList()
        if (list.remove(packageName)) {
            prefs.edit().putString(KEY_SHORTCUTS, list.joinToString(",")).apply()
        }
    }

    /** Ids of the actions shown inside the menu, in display order. */
    fun enabledActionIds(): Set<String> {
        val saved = prefs.getStringSet(KEY_ACTIONS, null)
        return saved ?: DEFAULT_ACTIONS
    }

    fun setActionEnabled(id: String, on: Boolean) {
        val current = HashSet(enabledActionIds())
        if (on) current.add(id) else current.remove(id)
        prefs.edit().putStringSet(KEY_ACTIONS, current).apply()
    }

    fun isActionEnabled(id: String): Boolean = enabledActionIds().contains(id)

    /** Enabled actions in canonical (enum declaration) order. */
    fun enabledActions(): List<ActionItem> =
        ActionItem.all.filter { enabledActionIds().contains(it.id) }

    fun saveButtonPosition(x: Int, y: Int) {
        prefs.edit().putInt(KEY_POS_X, x).putInt(KEY_POS_Y, y).apply()
    }

    companion object {
        const val PREFS_NAME = "assistive_touch_prefs"

        private const val KEY_ENABLED = "enabled"
        private const val KEY_SIZE = "button_size_dp"
        private const val KEY_OPACITY = "opacity"
        private const val KEY_HAPTICS = "haptics"
        private const val KEY_AUTO_START = "auto_start"
        private const val KEY_POS_X = "button_x"
        private const val KEY_POS_Y = "button_y"
        private const val KEY_ACTIONS = "enabled_actions"
        private const val KEY_DOUBLE_TAP = "gesture_double_tap"
        private const val KEY_LONG_PRESS = "gesture_long_press"
        private const val KEY_SHORTCUTS = "app_shortcuts"

        /** Sentinel id meaning "gesture disabled". */
        const val GESTURE_NONE = "none"

        const val MAX_APP_SHORTCUTS = 4

        const val MIN_SIZE_DP = 44
        const val MAX_SIZE_DP = 80
        const val DEFAULT_SIZE_DP = 60

        const val MIN_OPACITY = 30
        const val MAX_OPACITY = 100
        const val DEFAULT_OPACITY = 85

        private val DEFAULT_ACTIONS: Set<String> = setOf(
            ActionItem.HOME.id,
            ActionItem.BACK.id,
            ActionItem.RECENTS.id,
            ActionItem.NOTIFICATIONS.id,
            ActionItem.QUICK_SETTINGS.id,
            ActionItem.LOCK.id,
            ActionItem.SCREENSHOT.id,
        )
    }
}
