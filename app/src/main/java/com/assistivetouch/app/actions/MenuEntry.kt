package com.assistivetouch.app.actions

import android.content.Context
import android.graphics.drawable.Drawable
import androidx.annotation.DrawableRes
import androidx.appcompat.content.res.AppCompatResources

/**
 * One item in the floating menu. Either a built-in system action
 * ([ActionItem]) or a user-picked app shortcut.
 */
data class MenuEntry(
    /** Stable id: an [ActionItem.id] or a package name for app shortcuts. */
    val id: String,
    /** Already-resolved, user-visible label. */
    val label: String,
    @DrawableRes val iconRes: Int = 0,
    /** Non-null for app shortcuts. */
    val packageName: String? = null,
) {
    val isApp: Boolean get() = packageName != null

    /** Icon for the glass chip: app icon as-is, system icon as white glyph. */
    fun loadIcon(context: Context): Drawable? = if (isApp) {
        try {
            context.packageManager.getApplicationIcon(packageName!!)
        } catch (_: Throwable) {
            null
        }
    } else {
        AppCompatResources.getDrawable(context, iconRes)
    }

    companion object {
        /** Build the full menu list: enabled system actions, then app shortcuts. */
        fun buildList(context: Context, store: com.assistivetouch.app.SettingsStore): List<MenuEntry> {
            val entries = ArrayList<MenuEntry>()
            store.enabledActions().forEach { item ->
                entries.add(
                    MenuEntry(
                        id = item.id,
                        label = context.getString(item.label),
                        iconRes = item.icon,
                    ),
                )
            }
            store.appShortcuts().forEach { pkg ->
                entries.add(
                    MenuEntry(
                        id = pkg,
                        label = appLabel(context, pkg),
                        packageName = pkg,
                    ),
                )
            }
            return entries
        }

        fun appLabel(context: Context, packageName: String): String = try {
            val pm = context.packageManager
            pm.getApplicationInfo(packageName, 0).loadLabel(pm).toString()
        } catch (_: Throwable) {
            packageName
        }
    }
}
