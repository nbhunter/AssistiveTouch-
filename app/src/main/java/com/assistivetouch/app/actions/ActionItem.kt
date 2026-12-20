package com.assistivetouch.app.actions

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.assistivetouch.app.R

/**
 * Every action that can appear in the AssistiveTouch menu.
 *
 * @param id     stable id stored in preferences
 * @param label  user-visible label (iOS style)
 * @param icon   white vector icon drawn on the glass chip
 * @param minApi minimum Android version needed to perform the action
 */
enum class ActionItem(
    val id: String,
    @StringRes val label: Int,
    @DrawableRes val icon: Int,
    val minApi: Int = 0,
) {
    HOME("home", R.string.action_home, R.drawable.ic_action_home),
    BACK("back", R.string.action_back, R.drawable.ic_action_back),
    RECENTS("recents", R.string.action_recents, R.drawable.ic_action_recents),
    NOTIFICATIONS("notifications", R.string.action_notifications, R.drawable.ic_action_notifications),
    QUICK_SETTINGS("quick_settings", R.string.action_quick_settings, R.drawable.ic_action_quick_settings),
    LOCK("lock", R.string.action_lock, R.drawable.ic_action_lock, minApi = 28),
    SCREENSHOT("screenshot", R.string.action_screenshot, R.drawable.ic_action_screenshot, minApi = 30),
    VOLUME_UP("volume_up", R.string.action_volume_up, R.drawable.ic_action_volume_up),
    VOLUME_DOWN("volume_down", R.string.action_volume_down, R.drawable.ic_action_volume_down),
    MUTE("mute", R.string.action_mute, R.drawable.ic_action_mute),
    COPY("copy", R.string.action_copy, R.drawable.ic_action_copy),
    CUT("cut", R.string.action_cut, R.drawable.ic_action_cut),
    PASTE("paste", R.string.action_paste, R.drawable.ic_action_paste),
    TORCH("torch", R.string.action_torch, R.drawable.ic_action_torch);

    companion object {
        val all: List<ActionItem> = values().toList()

        fun fromId(id: String): ActionItem? = all.firstOrNull { it.id == id }
    }
}
