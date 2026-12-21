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

    /** Timing of the orb gestures (iOS exposes both). */
    var longPressMs: Int
        get() = prefs.getInt(KEY_LONG_PRESS_MS, DEFAULT_LONG_PRESS_MS).coerceIn(200, 2000)
        set(value) = prefs.edit().putInt(KEY_LONG_PRESS_MS, value).apply()

    var doubleTapMs: Int
        get() = prefs.getInt(KEY_DOUBLE_TAP_MS, DEFAULT_DOUBLE_TAP_MS).coerceIn(150, 800)
        set(value) = prefs.edit().putInt(KEY_DOUBLE_TAP_MS, value).apply()

    // ------------------------------------------------------------ appearance

    /** 0 = Classic Glass, 1 = Neon Glow, 2 = Minimal. */
    var orbStyle: Int
        get() = prefs.getInt(KEY_ORB_STYLE, 0).coerceIn(0, 2)
        set(value) = prefs.edit().putInt(KEY_ORB_STYLE, value).apply()

    /** Index into the accent palette (see [ACCENT_COLORS]). */
    var accentIndex: Int
        get() = prefs.getInt(KEY_ACCENT, 0).coerceIn(0, ACCENT_COLORS.size - 1)
        set(value) = prefs.edit().putInt(KEY_ACCENT, value).apply()

    /** Rotating specular highlight (iOS 26 dynamic light). */
    var shineEnabled: Boolean
        get() = prefs.getBoolean(KEY_SHINE, true)
        set(value) = prefs.edit().putBoolean(KEY_SHINE, value).apply()

    /** iOS "Idle Opacity": fade the orb after a moment of inactivity. */
    var idleFadeEnabled: Boolean
        get() = prefs.getBoolean(KEY_IDLE_FADE, true)
        set(value) = prefs.edit().putBoolean(KEY_IDLE_FADE, value).apply()

    /** How far the orb dims while idle, in percent (lower = dimmer). */
    var idleDim: Int
        get() = prefs.getInt(KEY_IDLE_DIM, DEFAULT_IDLE_DIM).coerceIn(20, 90)
        set(value) = prefs.edit().putInt(KEY_IDLE_DIM, value).apply()

    /** 0 = full-screen menu page (default), 1 = compact floating panel. */
    var menuStyle: Int
        get() = prefs.getInt(KEY_MENU_STYLE, STYLE_MENU_FULL).coerceIn(0, 1)
        set(value) = prefs.edit().putInt(KEY_MENU_STYLE, value).apply()

    // ------------------------------------------------------------ schedule

    var scheduleEnabled: Boolean
        get() = prefs.getBoolean(KEY_SCHEDULE_ENABLED, false)
        set(value) = prefs.edit().putBoolean(KEY_SCHEDULE_ENABLED, value).apply()

    /** Minutes since midnight. */
    var scheduleStart: Int
        get() = prefs.getInt(KEY_SCHEDULE_START, DEFAULT_SCHEDULE_START).coerceIn(0, 1439)
        set(value) = prefs.edit().putInt(KEY_SCHEDULE_START, value).apply()

    var scheduleEnd: Int
        get() = prefs.getInt(KEY_SCHEDULE_END, DEFAULT_SCHEDULE_END).coerceIn(0, 1439)
        set(value) = prefs.edit().putInt(KEY_SCHEDULE_END, value).apply()

    // ------------------------------------------------------------ visibility

    var hideLandscape: Boolean
        get() = prefs.getBoolean(KEY_HIDE_LANDSCAPE, false)
        set(value) = prefs.edit().putBoolean(KEY_HIDE_LANDSCAPE, value).apply()

    /** Packages where the orb must stay hidden (games, players, …). */
    fun hiddenApps(): List<String> =
        prefs.getString(KEY_HIDDEN_APPS, "")
            ?.split(",")
            ?.filter { it.isNotBlank() }
            ?: emptyList()

    fun setHiddenApps(packages: List<String>) {
        prefs.edit().putString(KEY_HIDDEN_APPS, packages.joinToString(",")).apply()
    }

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

    /**
     * User-defined display order of the menu actions (iOS "Customize Top
     * Level Menu" drag-reorder). Unknown ids from older backups are dropped,
     * new action ids are appended at the end.
     */
    fun menuOrder(): List<String> {
        val saved = prefs.getString(KEY_MENU_ORDER, null)
            ?: return ActionItem.all.map { it.id }
        val ids = saved.split(",").filter { s -> s.isNotBlank() }.toMutableList()
        ActionItem.all.forEach { item -> if (!ids.contains(item.id)) ids.add(item.id) }
        return ids.filter { id -> ActionItem.all.any { it.id == id } }
    }

    fun setMenuOrder(order: List<String>) {
        prefs.edit().putString(KEY_MENU_ORDER, order.joinToString(",")).apply()
    }

    // ------------------------------------------------------------ AI smart order

    /** When on, the menu lists the actions you use most first (learned per tap). */
    fun smartOrderEnabled(): Boolean = prefs.getBoolean(KEY_SMART_ORDER, true)

    fun setSmartOrderEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SMART_ORDER, enabled).apply()
    }

    /** JSON object of action-id → tap count (drives AI smart order). */
    fun usageJson(): String = prefs.getString(KEY_USAGE, "{}") ?: "{}"

    private fun setUsageJson(json: String) {
        prefs.edit().putString(KEY_USAGE, json).apply()
    }

    /** Record one menu tap so smart order learns what you actually use. */
    fun recordUsage(id: String) {
        try {
            val obj = org.json.JSONObject(usageJson())
            obj.put(id, obj.optInt(id, 0) + 1)
            setUsageJson(obj.toString())
        } catch (_: Throwable) {
            // malformed cache — restart learning silently
        }
    }

    /** JSON object of tool-id → open count (sorts the toolbox by usage). */
    fun toolUsageJson(): String = prefs.getString(KEY_TOOL_USAGE, "{}") ?: "{}"

    /** Record one toolbox open so the Tools tab learns what you use most. */
    fun recordToolUsage(id: String) {
        try {
            val obj = org.json.JSONObject(toolUsageJson())
            obj.put(id, obj.optInt(id, 0) + 1)
            prefs.edit().putString(KEY_TOOL_USAGE, obj.toString()).apply()
        } catch (_: Throwable) {
            // malformed cache — restart learning silently
        }
    }

    /** tool-id → open count, for most-used sorting. */
    fun toolUsage(): Map<String, Int> {
        val out = mutableMapOf<String, Int>()
        try {
            val obj = org.json.JSONObject(toolUsageJson())
            for (key in obj.keys()) out[key] = obj.optInt(key, 0)
        } catch (_: Throwable) {
            // empty map → keep default order
        }
        return out
    }

    /**
     * Enabled actions, in the user's menu order. With AI smart order on
     * (default), the most-used actions float to the top; ties keep the
     * manual order.
     */
    fun enabledActions(): List<ActionItem> {
        val order = menuOrder()
        val manual = ActionItem.all
            .filter { enabledActionIds().contains(it.id) }
            .sortedBy { item -> order.indexOf(item.id).let { if (it < 0) Int.MAX_VALUE else it } }
        if (!smartOrderEnabled()) return manual
        val scores = parseUsage()
        return manual.sortedWith(
            compareByDescending<ActionItem> { scores[it.id] ?: 0 }
                .thenBy { manual.indexOf(it) },
        )
    }

    private fun parseUsage(): Map<String, Int> {
        val out = mutableMapOf<String, Int>()
        try {
            val obj = org.json.JSONObject(usageJson())
            for (key in obj.keys()) out[key] = obj.optInt(key, 0)
        } catch (_: Throwable) {
            // empty map → manual order
        }
        return out
    }

    // ------------------------------------------------------------ backup

    /** Serialize every preference to JSON for the export feature. */
    fun toJson(): org.json.JSONObject = org.json.JSONObject().apply {
        put("version", 1)
        put(KEY_ENABLED, enabled)
        put(KEY_SIZE, buttonSizeDp)
        put(KEY_OPACITY, opacity)
        put(KEY_HAPTICS, haptics)
        put(KEY_AUTO_START, autoStart)
        put(KEY_DOUBLE_TAP, doubleTapAction)
        put(KEY_LONG_PRESS, longPressAction)
        put(KEY_LONG_PRESS_MS, longPressMs)
        put(KEY_DOUBLE_TAP_MS, doubleTapMs)
        put(KEY_ORB_STYLE, orbStyle)
        put(KEY_ACCENT, accentIndex)
        put(KEY_SHINE, shineEnabled)
        put(KEY_IDLE_FADE, idleFadeEnabled)
        put(KEY_IDLE_DIM, idleDim)
        put(KEY_MENU_STYLE, menuStyle)
        put(KEY_MENU_ORDER, org.json.JSONArray(menuOrder()))
        put(KEY_SMART_ORDER, smartOrderEnabled())
        put(KEY_USAGE, org.json.JSONObject(usageJson()))
        put(KEY_TOOL_USAGE, org.json.JSONObject(toolUsageJson()))
        put(KEY_SCHEDULE_ENABLED, scheduleEnabled)
        put(KEY_SCHEDULE_START, scheduleStart)
        put(KEY_SCHEDULE_END, scheduleEnd)
        put(KEY_HIDE_LANDSCAPE, hideLandscape)
        put(KEY_ACTIONS, org.json.JSONArray(enabledActionIds()))
        put(KEY_SHORTCUTS, org.json.JSONArray(appShortcuts()))
        put(KEY_HIDDEN_APPS, org.json.JSONArray(hiddenApps()))
    }

    /**
     * Apply a previously exported JSON blob. Unknown/missing keys keep their
     * current values, so older backups still import cleanly.
     */
    fun applyJson(json: org.json.JSONObject): Boolean = try {
        val editor = prefs.edit()
        if (json.has(KEY_ENABLED)) editor.putBoolean(KEY_ENABLED, json.getBoolean(KEY_ENABLED))
        if (json.has(KEY_SIZE)) editor.putInt(KEY_SIZE, json.getInt(KEY_SIZE).coerceIn(MIN_SIZE_DP, MAX_SIZE_DP))
        if (json.has(KEY_OPACITY)) editor.putInt(KEY_OPACITY, json.getInt(KEY_OPACITY).coerceIn(MIN_OPACITY, MAX_OPACITY))
        if (json.has(KEY_HAPTICS)) editor.putBoolean(KEY_HAPTICS, json.getBoolean(KEY_HAPTICS))
        if (json.has(KEY_AUTO_START)) editor.putBoolean(KEY_AUTO_START, json.getBoolean(KEY_AUTO_START))
        if (json.has(KEY_DOUBLE_TAP)) editor.putString(KEY_DOUBLE_TAP, json.getString(KEY_DOUBLE_TAP))
        if (json.has(KEY_LONG_PRESS)) editor.putString(KEY_LONG_PRESS, json.getString(KEY_LONG_PRESS))
        if (json.has(KEY_LONG_PRESS_MS)) editor.putInt(KEY_LONG_PRESS_MS, json.getInt(KEY_LONG_PRESS_MS))
        if (json.has(KEY_DOUBLE_TAP_MS)) editor.putInt(KEY_DOUBLE_TAP_MS, json.getInt(KEY_DOUBLE_TAP_MS))
        if (json.has(KEY_ORB_STYLE)) editor.putInt(KEY_ORB_STYLE, json.getInt(KEY_ORB_STYLE).coerceIn(0, 2))
        if (json.has(KEY_ACCENT)) editor.putInt(KEY_ACCENT, json.getInt(KEY_ACCENT).coerceIn(0, ACCENT_COLORS.size - 1))
        if (json.has(KEY_SHINE)) editor.putBoolean(KEY_SHINE, json.getBoolean(KEY_SHINE))
        if (json.has(KEY_IDLE_FADE)) editor.putBoolean(KEY_IDLE_FADE, json.getBoolean(KEY_IDLE_FADE))
        if (json.has(KEY_IDLE_DIM)) editor.putInt(KEY_IDLE_DIM, json.getInt(KEY_IDLE_DIM))
        if (json.has(KEY_MENU_STYLE)) editor.putInt(KEY_MENU_STYLE, json.getInt(KEY_MENU_STYLE).coerceIn(0, 1))
        if (json.has(KEY_MENU_ORDER)) {
            val arr = json.getJSONArray(KEY_MENU_ORDER)
            val list = ArrayList<String>()
            for (i in 0 until arr.length()) list.add(arr.getString(i))
            editor.putString(KEY_MENU_ORDER, list.joinToString(","))
        }
        if (json.has(KEY_SMART_ORDER)) editor.putBoolean(KEY_SMART_ORDER, json.getBoolean(KEY_SMART_ORDER))
        if (json.has(KEY_USAGE)) editor.putString(KEY_USAGE, json.getJSONObject(KEY_USAGE).toString())
        if (json.has(KEY_TOOL_USAGE)) editor.putString(KEY_TOOL_USAGE, json.getJSONObject(KEY_TOOL_USAGE).toString())
        if (json.has(KEY_SCHEDULE_ENABLED)) editor.putBoolean(KEY_SCHEDULE_ENABLED, json.getBoolean(KEY_SCHEDULE_ENABLED))
        if (json.has(KEY_SCHEDULE_START)) editor.putInt(KEY_SCHEDULE_START, json.getInt(KEY_SCHEDULE_START))
        if (json.has(KEY_SCHEDULE_END)) editor.putInt(KEY_SCHEDULE_END, json.getInt(KEY_SCHEDULE_END))
        if (json.has(KEY_HIDE_LANDSCAPE)) editor.putBoolean(KEY_HIDE_LANDSCAPE, json.getBoolean(KEY_HIDE_LANDSCAPE))
        if (json.has(KEY_ACTIONS)) {
            val arr = json.getJSONArray(KEY_ACTIONS)
            val set = HashSet<String>()
            for (i in 0 until arr.length()) set.add(arr.getString(i))
            editor.putStringSet(KEY_ACTIONS, set)
        }
        if (json.has(KEY_SHORTCUTS)) {
            val arr = json.getJSONArray(KEY_SHORTCUTS)
            val list = ArrayList<String>()
            for (i in 0 until arr.length()) list.add(arr.getString(i))
            editor.putString(KEY_SHORTCUTS, list.joinToString(","))
        }
        if (json.has(KEY_HIDDEN_APPS)) {
            val arr = json.getJSONArray(KEY_HIDDEN_APPS)
            val list = ArrayList<String>()
            for (i in 0 until arr.length()) list.add(arr.getString(i))
            editor.putString(KEY_HIDDEN_APPS, list.joinToString(","))
        }
        editor.commit()
        true
    } catch (_: Throwable) {
        false
    }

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
        private const val KEY_LONG_PRESS_MS = "gesture_long_press_ms"
        private const val KEY_DOUBLE_TAP_MS = "gesture_double_tap_ms"
        private const val KEY_ORB_STYLE = "orb_style"
        private const val KEY_ACCENT = "orb_accent"
        private const val KEY_SHINE = "orb_shine"
        private const val KEY_IDLE_FADE = "idle_fade"
        private const val KEY_IDLE_DIM = "idle_dim"
        private const val KEY_MENU_STYLE = "menu_style"
        private const val KEY_MENU_ORDER = "menu_order"
        private const val KEY_SMART_ORDER = "smart_order"
        private const val KEY_USAGE = "usage_counts"
        private const val KEY_TOOL_USAGE = "tool_usage"
        private const val KEY_SCHEDULE_ENABLED = "schedule_enabled"
        private const val KEY_SCHEDULE_START = "schedule_start"
        private const val KEY_SCHEDULE_END = "schedule_end"
        private const val KEY_HIDE_LANDSCAPE = "hide_landscape"
        private const val KEY_HIDDEN_APPS = "hidden_apps"
        private const val KEY_SHORTCUTS = "app_shortcuts"

        /** Sentinel id meaning "gesture disabled". */
        const val GESTURE_NONE = "none"

        const val MAX_APP_SHORTCUTS = 4
        const val MAX_HIDDEN_APPS = 20

        const val DEFAULT_LONG_PRESS_MS = 500
        const val DEFAULT_DOUBLE_TAP_MS = 330
        const val DEFAULT_IDLE_DIM = 40
        const val DEFAULT_SCHEDULE_START = 8 * 60
        const val DEFAULT_SCHEDULE_END = 22 * 60

        /** Orb style ids. */
        const val STYLE_CLASSIC = 0
        const val STYLE_NEON = 1
        const val STYLE_MINIMAL = 2

        /** Menu style ids. */
        const val STYLE_MENU_FULL = 0
        const val STYLE_MENU_COMPACT = 1

        /** Accent palette (ARGB). */
        val ACCENT_COLORS = intArrayOf(
            0xFF0A84FF.toInt(), // blue
            0xFFBF5AF2.toInt(), // purple
            0xFFFF375F.toInt(), // pink
            0xFF30D158.toInt(), // green
            0xFFFF9F0A.toInt(), // orange
            0xFFFFFFFF.toInt(), // white
        )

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
