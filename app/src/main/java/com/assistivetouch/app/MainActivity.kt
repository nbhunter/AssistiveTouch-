package com.assistivetouch.app

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SwitchCompat
import androidx.core.content.ContextCompat
import com.assistivetouch.app.actions.ActionExecutor
import com.assistivetouch.app.actions.ActionItem
import com.assistivetouch.app.actions.MenuEntry
import com.assistivetouch.app.service.AssistiveAccessibilityService
import com.assistivetouch.app.service.AssistiveTouchService
import com.assistivetouch.app.util.KeepAlive
import com.assistivetouch.app.util.Ui

/**
 * iOS-style grouped settings screen: setup checklist, general toggles,
 * menu action switches and an about section.
 */
class MainActivity : AppCompatActivity() {

    private lateinit var store: SettingsStore
    private lateinit var content: LinearLayout
    private lateinit var notifLauncher: ActivityResultLauncher<String>

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        store = SettingsStore(this)
        content = findViewById(R.id.content)

        notifLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
            buildUi()
        }

        buildUi()
    }

    override fun onResume() {
        super.onResume()
        buildUi()
        startServiceIfReady()
    }

    // ------------------------------------------------------------ sections

    private fun buildUi() {
        content.removeAllViews()

        content.addView(
            TextView(this).apply {
                text = getString(R.string.app_name)
                textSize = 34f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(labelColor())
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                setPadding(0, dp(14), 0, 0)
            },
        )
        content.addView(
            TextView(this).apply {
                text = getString(R.string.app_tagline)
                textSize = 15f
                setTextColor(secondaryColor())
                setPadding(0, dp(2), 0, dp(6))
            },
        )

        buildStatusSection()
        buildGeneralSection()
        buildGesturesSection()
        buildActionsSection()
        buildShortcutsSection()
        buildAboutSection()

        content.addView(
            TextView(this).apply {
                text = getString(R.string.app_made_with)
                textSize = 12.5f
                setTextColor(secondaryColor())
                gravity = Gravity.CENTER
                setPadding(dp(8), dp(26), dp(8), dp(8))
            },
        )
    }

    private fun buildStatusSection() {
        content.addView(sectionHeader(getString(R.string.settings_section_status)))
        val card = card()

        addStatusRow(
            card, R.drawable.ic_status_overlay, color(R.color.ios_blue),
            getString(R.string.status_overlay_title),
            getString(R.string.status_overlay_subtitle),
            Settings.canDrawOverlays(this),
        ) { openOverlaySettings() }

        addStatusRow(
            card, R.drawable.ic_status_accessibility, color(R.color.ios_purple),
            getString(R.string.status_accessibility_title),
            getString(R.string.status_accessibility_subtitle),
            AssistiveAccessibilityService.isEnabled(this),
        ) { ActionExecutor.openAccessibilitySettings(this) }

        addStatusRow(
            card, R.drawable.ic_action_notifications, color(R.color.ios_orange),
            getString(R.string.status_notifications_title),
            getString(R.string.status_notifications_subtitle),
            notificationsGranted(),
        ) { onNotificationsRow() }

        addStatusRow(
            card, R.drawable.ic_status_battery, color(R.color.ios_green),
            getString(R.string.status_battery_title),
            getString(R.string.status_battery_subtitle),
            isIgnoringBatteryOptimizations(),
        ) { onBatteryRow() }

        content.addView(card)
    }

    private fun buildGeneralSection() {
        content.addView(sectionHeader(getString(R.string.settings_section_general)))
        val card = card()

        addSwitchRow(
            card, getString(R.string.switch_enable_title), store.enabled,
        ) { on ->
            store.enabled = on
            if (on) {
                if (Settings.canDrawOverlays(this)) {
                    AssistiveTouchService.start(this)
                    KeepAlive.schedule(this)
                } else {
                    Ui.toast(this, R.string.toast_overlay_needed)
                    openOverlaySettings()
                }
            } else {
                KeepAlive.cancel(this)
                AssistiveTouchService.stop(this)
            }
        }

        addSliderRow(
            card, getString(R.string.slider_size_title),
            store.buttonSizeDp, SettingsStore.MIN_SIZE_DP, SettingsStore.MAX_SIZE_DP,
            { v -> getString(R.string.slider_value_dp, v) },
        ) { v ->
            store.buttonSizeDp = v
            AssistiveTouchService.refresh(this)
        }

        addSliderRow(
            card, getString(R.string.slider_opacity_title),
            store.opacity, SettingsStore.MIN_OPACITY, SettingsStore.MAX_OPACITY,
            { v -> getString(R.string.slider_value_percent, v) },
        ) { v ->
            store.opacity = v
            AssistiveTouchService.refresh(this)
        }

        addSwitchRow(card, getString(R.string.switch_haptics_title), store.haptics) {
            store.haptics = it
        }

        addSwitchRow(card, getString(R.string.switch_boot_title), store.autoStart) {
            store.autoStart = it
        }

        content.addView(card)
    }

    private fun buildGesturesSection() {
        content.addView(sectionHeader(getString(R.string.settings_section_gestures)))
        val card = card()

        addValueRow(
            card,
            getString(R.string.gesture_double_tap),
            gestureLabel(store.doubleTapAction),
        ) {
            showGesturePicker(getString(R.string.gesture_double_tap), store.doubleTapAction) {
                store.doubleTapAction = it
                buildUi()
            }
        }

        addValueRow(
            card,
            getString(R.string.gesture_long_press),
            gestureLabel(store.longPressAction),
        ) {
            showGesturePicker(getString(R.string.gesture_long_press), store.longPressAction) {
                store.longPressAction = it
                buildUi()
            }
        }

        content.addView(card)
    }

    private fun gestureLabel(actionId: String): String =
        if (actionId == SettingsStore.GESTURE_NONE) {
            getString(R.string.gesture_none)
        } else {
            ActionItem.fromId(actionId)?.let { getString(it.label) } ?: getString(R.string.gesture_none)
        }

    private fun showGesturePicker(title: String, current: String, onSelect: (String) -> Unit) {
        val ids = mutableListOf(SettingsStore.GESTURE_NONE)
        ids.addAll(ActionItem.all.map { it.id })
        val labels = ids.map { id ->
            if (id == SettingsStore.GESTURE_NONE) {
                getString(R.string.gesture_none)
            } else {
                getString(ActionItem.fromId(id)!!.label)
            }
        }
        val checked = ids.indexOf(current).coerceAtLeast(0)
        androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle(title)
            .setSingleChoiceItems(labels.toTypedArray(), checked) { dialog, which ->
                onSelect(ids[which])
                dialog.dismiss()
            }
            .setNegativeButton(android.R.string.cancel) { dialog, _ -> dialog.dismiss() }
            .show()
    }

    private fun buildActionsSection() {
        content.addView(sectionHeader(getString(R.string.settings_section_actions)))
        val card = card()

        for (item in ActionItem.all) {
            addSwitchRow(card, getString(item.label), store.isActionEnabled(item.id)) { on ->
                store.setActionEnabled(item.id, on)
                AssistiveTouchService.refresh(this)
            }
        }

        content.addView(card)
    }

    private fun buildShortcutsSection() {
        content.addView(sectionHeader(getString(R.string.settings_section_shortcuts)))
        val card = card()

        for (pkg in store.appShortcuts()) {
            val label = MenuEntry.appLabel(this, pkg)
            val row = newClickableRow()
            row.setOnClickListener { confirmRemoveShortcut(pkg, label) }

            row.addView(
                ImageView(this).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(30), dp(30))
                    scaleType = ImageView.ScaleType.FIT_CENTER
                    try {
                        setImageDrawable(packageManager.getApplicationIcon(pkg))
                    } catch (_: Throwable) {
                        setImageResource(R.drawable.ic_status_overlay)
                    }
                },
            )

            val texts = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                setPadding(dp(12), 0, 0, 0)
            }
            texts.addView(
                TextView(this).apply {
                    text = label
                    textSize = 16f
                    setTextColor(labelColor())
                    maxLines = 1
                    ellipsize = android.text.TextUtils.TruncateAt.END
                },
            )
            texts.addView(
                TextView(this).apply {
                    text = pkg
                    textSize = 12f
                    setTextColor(secondaryColor())
                    maxLines = 1
                    ellipsize = android.text.TextUtils.TruncateAt.END
                },
            )
            row.addView(texts)

            row.addView(
                ImageView(this).apply {
                    val d = ContextCompat.getDrawable(this@MainActivity, R.drawable.ic_action_close)?.mutate()
                    d?.setTint(color(R.color.ios_red))
                    setImageDrawable(d)
                    layoutParams = LinearLayout.LayoutParams(dp(20), dp(20))
                },
            )

            card.addView(row)
            addDivider(card)
        }

        val addRow = newClickableRow()
        addRow.setOnClickListener { showAppPicker() }
        addRow.addView(
            TextView(this).apply {
                text = getString(R.string.shortcut_add)
                textSize = 16f
                setTextColor(color(R.color.ios_blue))
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            },
        )
        addRow.addView(
            ImageView(this).apply {
                val d = ContextCompat.getDrawable(this@MainActivity, R.drawable.ic_chevron_right)?.mutate()
                d?.setTint(color(R.color.ios_blue))
                setImageDrawable(d)
                layoutParams = LinearLayout.LayoutParams(dp(20), dp(20))
            },
        )
        card.addView(addRow)

        content.addView(card)
    }

    private fun confirmRemoveShortcut(pkg: String, label: String) {
        androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle(R.string.shortcut_remove_title)
            .setMessage(getString(R.string.shortcut_remove_message, label))
            .setPositiveButton(R.string.shortcut_remove_confirm) { _, _ ->
                store.removeAppShortcut(pkg)
                AssistiveTouchService.refresh(this)
                buildUi()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun showAppPicker() {
        if (store.appShortcuts().size >= SettingsStore.MAX_APP_SHORTCUTS) {
            Ui.toast(this, getString(R.string.shortcut_max, SettingsStore.MAX_APP_SHORTCUTS))
            return
        }
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = packageManager.queryIntentActivities(launcherIntent, 0)
            .map { info ->
                info.activityInfo.packageName to info.loadLabel(packageManager).toString()
            }
            .distinctBy { it.first }
            .sortedBy { it.second.lowercase() }
        if (apps.isEmpty()) {
            Ui.toast(this, R.string.toast_app_launch_failed)
            return
        }
        val labels = apps.map { it.second }.toTypedArray()
        androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle(R.string.shortcut_add)
            .setItems(labels) { _, which ->
                val pkg = apps[which].first
                if (store.addAppShortcut(pkg)) {
                    AssistiveTouchService.refresh(this)
                    buildUi()
                } else {
                    Ui.toast(this, getString(R.string.shortcut_max, SettingsStore.MAX_APP_SHORTCUTS))
                }
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun buildAboutSection() {
        content.addView(sectionHeader(getString(R.string.settings_section_about)))
        val card = card()

        addInfoRow(
            card, getString(R.string.about_github),
            getString(R.string.about_github_subtitle),
        ) {
            try {
                startActivity(
                    Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/nbhunter/AssistiveTouch-")),
                )
            } catch (_: Throwable) {
                // no browser available
            }
        }

        addInfoRow(
            card, getString(R.string.about_license),
            getString(R.string.about_license_subtitle),
        ) { null }

        // Version row (no chevron)
        val versionRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = dp(48)
            setPadding(dp(14), dp(8), dp(14), dp(8))
        }
        versionRow.addView(
            TextView(this).apply {
                text = getString(R.string.app_version, appVersion())
                textSize = 16f
                setTextColor(labelColor())
            },
        )
        card.addView(versionRow)

        content.addView(card)
    }

    // ------------------------------------------------------------ row builders

    private fun sectionHeader(title: String): TextView =
        TextView(this).apply {
            text = title
            textSize = 13f
            setTextColor(secondaryColor())
            setPadding(dp(16), dp(24), dp(16), dp(8))
        }

    private fun card(): LinearLayout =
        LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundResource(R.drawable.bg_card)
            clipToOutline = true
        }

    private fun addStatusRow(
        card: LinearLayout,
        iconRes: Int,
        iconColor: Int,
        title: String,
        subtitle: String,
        granted: Boolean,
        onClick: () -> Unit,
    ) {
        val row = newClickableRow()
        row.setOnClickListener { onClick() }

        row.addView(
            ImageView(this).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp(8).toFloat()
                    setColor(iconColor)
                }
                val icon = ContextCompat.getDrawable(this@MainActivity, iconRes)?.mutate()
                icon?.setTint(Color.WHITE)
                setImageDrawable(icon)
                scaleType = ImageView.ScaleType.CENTER
                setPadding(dp(5), dp(5), dp(5), dp(5))
                layoutParams = LinearLayout.LayoutParams(dp(30), dp(30))
            },
        )

        val texts = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            setPadding(dp(12), 0, 0, 0)
        }
        texts.addView(
            TextView(this).apply {
                text = title
                textSize = 16f
                setTextColor(labelColor())
            },
        )
        texts.addView(
            TextView(this).apply {
                text = subtitle
                textSize = 13f
                setTextColor(secondaryColor())
            },
        )
        row.addView(texts)

        val trailing = ImageView(this).apply {
            val (res, tint) = if (granted) {
                R.drawable.ic_check to color(R.color.ios_green)
            } else {
                R.drawable.ic_chevron_right to secondaryColor()
            }
            val d = ContextCompat.getDrawable(this@MainActivity, res)?.mutate()
            d?.setTint(tint)
            setImageDrawable(d)
            layoutParams = LinearLayout.LayoutParams(dp(22), dp(22))
        }
        row.addView(trailing)

        card.addView(row)
        addDivider(card)
    }

    private fun addSwitchRow(card: LinearLayout, title: String, checked: Boolean, onChange: (Boolean) -> Unit) {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = dp(48)
            setPadding(dp(14), dp(6), dp(14), dp(6))
        }
        row.addView(
            TextView(this).apply {
                text = title
                textSize = 16f
                setTextColor(labelColor())
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                maxLines = 2
            },
        )
        val toggle = SwitchCompat(this).apply {
            isChecked = checked
            setPadding(dp(10), 0, dp(4), 0)
            trackTintList = android.content.res.ColorStateList(
                arrayOf(
                    intArrayOf(android.R.attr.state_checked),
                    intArrayOf(),
                ),
                intArrayOf(
                    color(R.color.switch_on),
                    color(R.color.switch_off_light),
                ),
            )
            thumbTintList = android.content.res.ColorStateList.valueOf(color(R.color.switch_thumb))
            setOnCheckedChangeListener { _, value -> onChange(value) }
        }
        row.addView(toggle)

        card.addView(row)
        addDivider(card)
    }

    private fun addSliderRow(
        card: LinearLayout,
        title: String,
        value: Int,
        rangeMin: Int,
        rangeMax: Int,
        format: (Int) -> String,
        onChange: (Int) -> Unit,
    ) {
        val wrap = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(10), dp(14), dp(6))
        }

        val head = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val titleView = TextView(this).apply {
            text = title
            textSize = 16f
            setTextColor(labelColor())
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val valueView = TextView(this).apply {
            text = format(value)
            textSize = 14f
            setTextColor(secondaryColor())
            gravity = Gravity.END
            minWidth = dp(56)
        }
        head.addView(titleView)
        head.addView(valueView)
        wrap.addView(head)

        val seek = SeekBar(this).apply {
            max = rangeMax - rangeMin
            progress = (value - rangeMin).coerceIn(0, rangeMax - rangeMin)
            splitTrack = false
            progressTintList = android.content.res.ColorStateList.valueOf(color(R.color.ios_blue))
            thumbTintList = android.content.res.ColorStateList.valueOf(color(R.color.ios_blue))
            setPadding(0, dp(4), 0, dp(4))
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    val v = rangeMin + progress
                    valueView.text = format(v)
                    onChange(v)
                }

                override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
                override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
            })
        }
        wrap.addView(seek)

        card.addView(wrap)
        addDivider(card)
    }

    /** iOS-style row: title on the left, current value + chevron on the right. */
    private fun addValueRow(card: LinearLayout, title: String, value: String, onClick: () -> Unit) {
        val row = newClickableRow()
        row.setOnClickListener { onClick() }

        row.addView(
            TextView(this).apply {
                text = title
                textSize = 16f
                setTextColor(labelColor())
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                maxLines = 2
            },
        )
        row.addView(
            TextView(this).apply {
                text = value
                textSize = 14f
                setTextColor(secondaryColor())
                gravity = Gravity.END
                maxLines = 1
                setPadding(dp(8), 0, dp(4), 0)
            },
        )
        row.addView(
            ImageView(this).apply {
                val d = ContextCompat.getDrawable(this@MainActivity, R.drawable.ic_chevron_right)?.mutate()
                d?.setTint(secondaryColor())
                setImageDrawable(d)
                layoutParams = LinearLayout.LayoutParams(dp(20), dp(20))
            },
        )

        card.addView(row)
        addDivider(card)
    }

    private fun addInfoRow(card: LinearLayout, title: String, subtitle: String, onClick: (() -> Unit)?) {
        val row = if (onClick != null) newClickableRow() else LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = dp(48)
            setPadding(dp(14), dp(8), dp(14), dp(8))
        }
        if (onClick != null) row.setOnClickListener { onClick() }

        val texts = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        texts.addView(
            TextView(this).apply {
                text = title
                textSize = 16f
                setTextColor(labelColor())
            },
        )
        texts.addView(
            TextView(this).apply {
                text = subtitle
                textSize = 13f
                setTextColor(secondaryColor())
            },
        )
        row.addView(texts)

        if (onClick != null) {
            row.addView(
                ImageView(this).apply {
                    val d = ContextCompat.getDrawable(this@MainActivity, R.drawable.ic_chevron_right)?.mutate()
                    d?.setTint(secondaryColor())
                    setImageDrawable(d)
                    layoutParams = LinearLayout.LayoutParams(dp(20), dp(20))
                },
            )
        }

        card.addView(row)
        addDivider(card)
    }

    private fun newClickableRow(): LinearLayout =
        LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = dp(56)
            setPadding(dp(14), dp(8), dp(14), dp(8))
            isClickable = true
            isFocusable = true
            val attrs = obtainStyledAttributes(intArrayOf(android.R.attr.selectableItemBackground))
            val ripple = attrs.getResourceId(0, 0)
            attrs.recycle()
            if (ripple != 0) {
                foreground = ContextCompat.getDrawable(this@MainActivity, ripple)
            }
        }

    private fun addDivider(card: LinearLayout) {
        card.addView(
            View(this).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    1,
                ).apply {
                    marginStart = dp(14)
                }
                setBackgroundColor(color(R.color.separator))
            },
        )
    }

    // -------------------------------------------------------------- actions

    private fun startServiceIfReady() {
        if (!store.enabled) return
        if (!Settings.canDrawOverlays(this)) return
        AssistiveTouchService.start(this)
        KeepAlive.schedule(this)
    }

    private fun onNotificationsRow() {
        if (notificationsGranted()) {
            try {
                startActivity(
                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, packageName),
                )
            } catch (_: Throwable) {
                // ignore
            }
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            Ui.toast(this, R.string.toast_notif_asked)
        }
    }

    private fun onBatteryRow() {
        if (isIgnoringBatteryOptimizations()) {
            openAppSettings()
            return
        }
        try {
            startActivity(
                Intent(
                    Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                    Uri.parse("package:$packageName"),
                ),
            )
        } catch (_: Throwable) {
            openAppSettings()
        }
    }

    private fun isIgnoringBatteryOptimizations(): Boolean =
        try {
            val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
            pm.isIgnoringBatteryOptimizations(packageName)
        } catch (_: Throwable) {
            false
        }

    private fun notificationsGranted(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    private fun openOverlaySettings() {
        try {
            startActivity(
                Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName"),
                ),
            )
        } catch (_: Throwable) {
            try {
                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION))
            } catch (_: Throwable) {
                openAppSettings()
            }
        }
    }

    private fun openAppSettings() {
        try {
            startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")),
            )
        } catch (_: Throwable) {
            // ignore
        }
    }

    // -------------------------------------------------------------- helpers

    private fun appVersion(): String = try {
        packageManager.getPackageInfo(packageName, 0).versionName ?: "?"
    } catch (_: Throwable) {
        "?"
    }

    private fun color(res: Int): Int = ContextCompat.getColor(this, res)

    private fun labelColor(): Int = color(R.color.label_primary)

    private fun secondaryColor(): Int = color(R.color.label_secondary)

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density + 0.5f).toInt()
}
