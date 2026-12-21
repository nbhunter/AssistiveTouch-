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
import android.widget.EditText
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
import com.assistivetouch.app.util.ScheduleManager
import com.assistivetouch.app.util.Ui
import com.assistivetouch.app.util.UpdateChecker

/**
 * iOS-style grouped settings screen: setup checklist, general toggles,
 * menu action switches and an about section.
 */
class MainActivity : AppCompatActivity() {

    private lateinit var store: SettingsStore
    private lateinit var content: LinearLayout
    private lateinit var toolsContent: LinearLayout
    private lateinit var aboutContent: LinearLayout
    private lateinit var settingsScroll: android.widget.ScrollView
    private lateinit var toolsScroll: android.widget.ScrollView
    private lateinit var aboutScroll: android.widget.ScrollView
    private lateinit var bottomBar: LinearLayout
    private lateinit var bottomBarWrap: View
    private lateinit var notifLauncher: ActivityResultLauncher<String>
    private lateinit var exportLauncher: ActivityResultLauncher<String>
    private lateinit var importLauncher: ActivityResultLauncher<Array<String>>

    /** Latest release found by the background update check (null = none/offline). */
    private var pendingUpdate: UpdateChecker.Latest? = null
    private var updateChecked = false

    /** Current bottom-tab index: 0 = Tools, 1 = Settings, 2 = About. */
    private var currentTab = 1

    /** Live search query on the Tools tab (v1.8.0). */
    private var toolsQuery = ""
    private lateinit var toolsGrid: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        store = SettingsStore(this)
        content = findViewById(R.id.content)
        toolsContent = findViewById(R.id.tools_content)
        aboutContent = findViewById(R.id.about_content)
        settingsScroll = findViewById(R.id.settings_scroll)
        toolsScroll = findViewById(R.id.tools_scroll)
        aboutScroll = findViewById(R.id.about_scroll)
        bottomBar = findViewById(R.id.bottom_bar)
        bottomBarWrap = findViewById(R.id.bottom_bar_wrap)

        // iOS 26: tab bar minimises on scroll-down, expands on scroll-up
        attachTabBarMinimize(settingsScroll)
        attachTabBarMinimize(toolsScroll)
        attachTabBarMinimize(aboutScroll)

        notifLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
            buildUi()
        }
        exportLauncher = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
            if (uri != null) exportSettingsTo(uri)
        }
        importLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) importSettingsFrom(uri)
        }

        buildBottomBar()
        buildUi()
        switchTab(savedInstanceState?.getInt("tab", 1) ?: 1)
        checkPendingShare()
        checkForUpdate(userTriggered = false)
    }

    /**
     * Text shared from another app (ShareActivity) → pick which tool
     * processes it. v1.8.0 share-to-tool.
     */
    private fun checkPendingShare() {
        val text = Toolbox.takePendingInput()
        if (text.isBlank()) return
        val tools = Toolbox.all.filter { it.id in Toolbox.textCapable }
        val labels = tools.map { "${it.emoji} ${it.name}" }.toTypedArray()
        androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle(getString(R.string.share_chooser_title))
            .setItems(labels) { _, which ->
                val tool = tools[which]
                Toolbox.pendingInput = text
                store.recordToolUsage(tool.id)
                Toolbox.open(this@MainActivity, tool)
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt("tab", currentTab)
    }

    override fun onResume() {
        super.onResume()
        buildUi()
        startServiceIfReady()
    }

    // ------------------------------------------------------------ tabs

    private fun buildBottomBar() {
        bottomBar.removeAllViews()
        val tabs = listOf(
            Triple("Tools", R.drawable.ic_tab_tools, 0),
            Triple("Settings", R.drawable.ic_tab_settings, 1),
            Triple("About", R.drawable.ic_tab_about, 2),
        )
        for ((label, icon, index) in tabs) {
            val item = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f)
                isClickable = true
                isFocusable = true
                setOnClickListener { switchTab(index) }
                val attrs = obtainStyledAttributes(intArrayOf(android.R.attr.selectableItemBackground))
                val ripple = attrs.getResourceId(0, 0)
                attrs.recycle()
                if (ripple != 0) foreground = ContextCompat.getDrawable(this@MainActivity, ripple)
            }
            item.addView(
                ImageView(this).apply {
                    val d = ContextCompat.getDrawable(this@MainActivity, icon)?.mutate()
                    d?.setTint(tabColor(index))
                    setImageDrawable(d)
                    layoutParams = LinearLayout.LayoutParams(dp(22), dp(22))
                },
            )
            item.addView(
                TextView(this).apply {
                    text = label
                    textSize = 11f
                    setTextColor(tabColor(index))
                    gravity = Gravity.CENTER
                    setPadding(0, dp(2), 0, 0)
                },
            )
            bottomBar.addView(item)
        }
    }

    private fun tabColor(index: Int): Int =
        if (index == currentTab) color(R.color.ios_blue) else secondaryColor()

    private fun switchTab(index: Int) {
        currentTab = index
        toolsScroll.visibility = if (index == 0) View.VISIBLE else View.GONE
        settingsScroll.visibility = if (index == 1) View.VISIBLE else View.GONE
        aboutScroll.visibility = if (index == 2) View.VISIBLE else View.GONE
        setTabBarHidden(false) // a fresh tab always shows the bar
        buildBottomBar()
        // Rebuild the visible tab so fresh data appears (update row, profile, …)
        when (index) {
            0 -> buildToolsTab()
            1 -> buildUi()
            2 -> buildAboutTab()
        }
    }

    /**
     * iOS 26 Liquid Glass behaviour: the floating tab bar slides away
     * while the user scrolls down (focus on content) and fluidly comes
     * back the moment they scroll up.
     */
    private var tabBarHidden = false

    private fun attachTabBarMinimize(scroll: android.widget.ScrollView) {
        scroll.setOnScrollChangeListener { _, _, scrollY, _, oldScrollY ->
            val dy = scrollY - oldScrollY
            when {
                dy > 10 && !tabBarHidden -> setTabBarHidden(true)
                dy < -10 && tabBarHidden -> setTabBarHidden(false)
            }
        }
    }

    private fun setTabBarHidden(hidden: Boolean) {
        if (tabBarHidden == hidden || bottomBarWrap.height == 0 && hidden) return
        tabBarHidden = hidden
        val h = if (bottomBarWrap.height > 0) {
            bottomBarWrap.height.toFloat()
        } else {
            resources.displayMetrics.density * 66f
        }
        bottomBarWrap.animate()
            .translationY(if (hidden) h else 0f)
            .alpha(if (hidden) 0f else 1f)
            .setDuration(200L)
            .start()
    }

    // ------------------------------------------------------------ sections

    private fun buildUi() {
        content.removeAllViews()

        buildHero()

        buildStatusSection()
        buildGeneralSection()
        buildAppearanceSection()
        buildScheduleSection()
        buildVisibilitySection()
        buildGesturesSection()
        buildActionsSection()
        buildShortcutsSection()
        buildDataSection()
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

    // ------------------------------------------------------------ tools tab

    private fun buildToolsTab() {
        toolsContent.removeAllViews()

        // Hero header for the tools page
        val hero = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundResource(R.drawable.bg_hero)
            setPadding(dp(20), dp(22), dp(20), dp(20))
        }
        hero.addView(
            TextView(this).apply {
                text = "🧰 Toolbox"
                textSize = 26f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(color(R.color.white))
            },
        )
        hero.addView(
            TextView(this).apply {
                text = getString(R.string.tools_tagline)
                textSize = 13f
                setTextColor(0xCCFFFFFF.toInt())
                setPadding(0, dp(6), 0, 0)
            },
        )
        toolsContent.addView(
            hero,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { bottomMargin = dp(6) },
        )

        // Live search (v1.8.0) — iOS search field: pill fill + magnifier
        val search = EditText(this).apply {
            hint = getString(R.string.tools_search_hint)
            textSize = 15f
            setHintTextColor(secondaryColor())
            setTextColor(labelColor())
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(10).toFloat()
                setColor(color(R.color.separator))
            }
            setPadding(dp(14), dp(12), dp(14), dp(12))
            maxLines = 1
            val mag = ContextCompat.getDrawable(this@MainActivity, R.drawable.ic_search)?.mutate()
            mag?.setTint(secondaryColor())
            if (mag != null) {
                mag.setBounds(0, 0, mag.intrinsicWidth, mag.intrinsicHeight)
                setCompoundDrawablesRelative(mag, null, null, null)
            }
            compoundDrawablePadding = dp(8)
            addTextChangedListener(object : android.text.TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) = Unit
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) = Unit
                override fun afterTextChanged(s: android.text.Editable?) {
                    toolsQuery = s?.toString() ?: ""
                    rebuildToolGrid()
                }
            })
        }
        toolsContent.addView(
            search,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { bottomMargin = dp(4) },
        )

        toolsGrid = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        toolsContent.addView(toolsGrid)
        rebuildToolGrid()

        toolsContent.addView(
            TextView(this).apply {
                text = getString(R.string.app_made_with)
                textSize = 12.5f
                setTextColor(secondaryColor())
                gravity = Gravity.CENTER
                setPadding(dp(8), dp(26), dp(8), dp(8))
            },
        )
    }

    /** Rebuild only the 2-column tool grid (search + most-used order). */
    private fun rebuildToolGrid() {
        toolsGrid.removeAllViews()
        val tools = Toolbox.sortedFor(this, toolsQuery)
        if (tools.isEmpty()) {
            toolsGrid.addView(
                TextView(this).apply {
                    text = getString(R.string.tools_no_results, toolsQuery)
                    textSize = 14f
                    setTextColor(secondaryColor())
                    gravity = Gravity.CENTER
                    setPadding(dp(8), dp(32), dp(8), dp(8))
                },
            )
            return
        }
        var i = 0
        while (i < tools.size) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(0, dp(4), 0, dp(4))
            }
            for (col in 0..1) {
                val idx = i + col
                if (idx >= tools.size) break
                row.addView(toolCard(tools[idx]))
            }
            toolsGrid.addView(row)
            i += 2
        }
    }

    private fun toolCard(tool: Toolbox.Tool): View {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundResource(R.drawable.bg_card)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = dp(2)
                marginEnd = dp(2)
                topMargin = dp(4)
                bottomMargin = dp(4)
            }
            minimumHeight = dp(100)
            setPadding(dp(12), dp(16), dp(12), dp(16))
            isClickable = true
            isFocusable = true
            val attrs = obtainStyledAttributes(intArrayOf(android.R.attr.selectableItemBackground))
            val ripple = attrs.getResourceId(0, 0)
            attrs.recycle()
            if (ripple != 0) foreground = ContextCompat.getDrawable(this@MainActivity, ripple)
            setOnClickListener {
                store.recordToolUsage(tool.id)
                Toolbox.open(this@MainActivity, tool)
            }
        }
        // iOS-style squircle icon tile (Settings.app glyph style)
        card.addView(
            ImageView(this).apply {
                layoutParams = LinearLayout.LayoutParams(dp(52), dp(52))
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp(12).toFloat()
                    setColor(tool.color)
                }
                scaleType = ImageView.ScaleType.CENTER
                val glyph = ContextCompat.getDrawable(this@MainActivity, tool.icon)?.mutate()
                glyph?.setTint(Color.WHITE)
                setImageDrawable(glyph)
            },
        )
        card.addView(
            TextView(this).apply {
                text = tool.name
                textSize = 13f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(labelColor())
                gravity = Gravity.CENTER
                setPadding(0, dp(8), 0, 0)
            },
        )
        return card
    }

    // ------------------------------------------------------------ about tab

    private fun buildAboutTab() {
        aboutContent.removeAllViews()

        // Hero
        val hero = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundResource(R.drawable.bg_hero)
            setPadding(dp(20), dp(28), dp(20), dp(24))
        }
        hero.addView(
            TextView(this).apply {
                text = "ℹ️ " + getString(R.string.about_page_title)
                textSize = 24f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(color(R.color.white))
                gravity = Gravity.CENTER
            },
        )
        aboutContent.addView(
            hero,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { bottomMargin = dp(6) },
        )

        // Quick links card
        val card = card()
        addIconRow(card, R.drawable.ic_row_info, 0xFF00ACC1.toInt(),
            getString(R.string.about_page_title), subtitle = getString(R.string.about_page_subtitle)) {
            startActivity(Intent(this, AboutActivity::class.java))
        }
        addIconRow(card, R.drawable.ic_tool_url, 0xFF24292E.toInt(),
            getString(R.string.about_github), subtitle = getString(R.string.about_github_subtitle)) {
            try {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/nbhunter/AssistiveTouch-")))
            } catch (_: Throwable) {
                // no browser
            }
        }
        addIconRow(card, R.drawable.ic_tool_password, 0xFF8E8E93.toInt(),
            getString(R.string.about_license), subtitle = getString(R.string.about_license_subtitle))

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
        aboutContent.addView(card)

        // Tools count card
        val infoCard = card()
        addInfoRow(infoCard, "🧰 ${Toolbox.all.size} tools", getString(R.string.tools_tagline)) { null }
        aboutContent.addView(infoCard)

        aboutContent.addView(
            TextView(this).apply {
                text = getString(R.string.app_made_with)
                textSize = 12.5f
                setTextColor(secondaryColor())
                gravity = Gravity.CENTER
                setPadding(dp(8), dp(26), dp(8), dp(8))
            },
        )
    }

    /**
     * Gradient hero banner (v1.6.0 visual refresh): app name + live version
     * chip over an indigo→violet card, with the tagline underneath.
     */
    private fun buildHero() {
        val hero = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundResource(R.drawable.bg_hero)
            setPadding(dp(20), dp(22), dp(20), dp(20))
        }

        val titleRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        titleRow.addView(
            TextView(this).apply {
                text = getString(R.string.app_name)
                textSize = 28f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(color(R.color.white))
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                layoutParams = LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f,
                )
            },
        )
        titleRow.addView(
            TextView(this).apply {
                text = "v" + appVersion()
                textSize = 12f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(color(R.color.white))
                gravity = Gravity.CENTER
                setPadding(dp(10), dp(4), dp(10), dp(4))
                background = GradientDrawable().apply {
                    setColor(0x33FFFFFF)
                    cornerRadius = 999f * resources.displayMetrics.density
                }
            },
        )
        hero.addView(titleRow)

        hero.addView(
            TextView(this).apply {
                text = getString(R.string.hero_tagline)
                textSize = 13.5f
                setTextColor(0xCCFFFFFF.toInt())
                setPadding(0, dp(8), 0, 0)
            },
        )

        content.addView(
            hero,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { bottomMargin = dp(6) },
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

        // Device brightness (WRITE_SETTINGS is a special grant — one toggle
        // in the system settings page, then the slider appears here).
        if (Settings.System.canWrite(this)) {
            val current = try {
                Settings.System.getInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS)
            } catch (_: Throwable) {
                128
            }
            addSliderRow(
                card, getString(R.string.slider_brightness_title),
                (current * 100) / 255, 1, 100,
                { v -> getString(R.string.slider_value_percent, v) },
            ) { v ->
                try {
                    Settings.System.putInt(
                        contentResolver,
                        Settings.System.SCREEN_BRIGHTNESS_MODE,
                        Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL,
                    )
                    Settings.System.putInt(
                        contentResolver,
                        Settings.System.SCREEN_BRIGHTNESS,
                        (v * 255) / 100,
                    )
                } catch (_: Throwable) {
                    // permission revoked mid-drag — the row flips next resume
                }
            }
        } else {
            addValueRow(card, getString(R.string.slider_brightness_title), getString(R.string.brightness_grant)) {
                try {
                    startActivity(
                        Intent(
                            Settings.ACTION_MANAGE_WRITE_SETTINGS,
                            Uri.parse("package:$packageName"),
                        ),
                    )
                } catch (_: Throwable) {
                    // no settings screen available
                }
            }
        }

        addSwitchRow(card, getString(R.string.switch_haptics_title), store.haptics) {
            store.haptics = it
        }

        addSwitchRow(card, getString(R.string.switch_boot_title), store.autoStart) {
            store.autoStart = it
        }

        content.addView(card)
    }

    private fun buildAppearanceSection() {
        content.addView(sectionHeader(getString(R.string.settings_section_appearance)))
        val card = card()

        val styles = listOf(
            getString(R.string.orb_style_classic),
            getString(R.string.orb_style_neon),
            getString(R.string.orb_style_minimal),
        )
        addIconRow(card, R.drawable.ic_row_orb, 0xFF00ACC1.toInt(),
            getString(R.string.orb_style_title), value = styles[store.orbStyle]) {
            showSingleChoice(getString(R.string.orb_style_title), styles, store.orbStyle) {
                store.orbStyle = it
                AssistiveTouchService.refresh(this)
                buildUi()
            }
        }

        val accents = listOf(
            getString(R.string.accent_blue),
            getString(R.string.accent_purple),
            getString(R.string.accent_pink),
            getString(R.string.accent_green),
            getString(R.string.accent_orange),
            getString(R.string.accent_white),
        )
        addIconRow(card, R.drawable.ic_tool_color, 0xFFAF52DE.toInt(),
            getString(R.string.accent_title), value = accents[store.accentIndex]) {
            showSingleChoice(getString(R.string.accent_title), accents, store.accentIndex) {
                store.accentIndex = it
                AssistiveTouchService.refresh(this)
                buildUi()
            }
        }

        val menuStyles = listOf(
            getString(R.string.menu_style_full),
            getString(R.string.menu_style_compact),
        )
        addIconRow(card, R.drawable.ic_row_grid, 0xFF34C759.toInt(),
            getString(R.string.menu_style_title), value = menuStyles[store.menuStyle]) {
            showSingleChoice(getString(R.string.menu_style_title), menuStyles, store.menuStyle) {
                store.menuStyle = it
                AssistiveTouchService.refresh(this)
                buildUi()
            }
        }

        addSwitchRow(card, getString(R.string.switch_shine_title), store.shineEnabled) {
            store.shineEnabled = it
            AssistiveTouchService.refresh(this)
        }

        addSwitchRow(card, getString(R.string.switch_idle_title), store.idleFadeEnabled) {
            store.idleFadeEnabled = it
            AssistiveTouchService.refresh(this)
        }

        addSliderRow(
            card, getString(R.string.slider_idle_dim_title),
            store.idleDim, 20, 90,
            { v -> getString(R.string.slider_value_percent, v) },
        ) { v ->
            store.idleDim = v
            AssistiveTouchService.refresh(this)
        }

        content.addView(card)
    }

    private fun buildScheduleSection() {
        content.addView(sectionHeader(getString(R.string.settings_section_schedule)))
        val card = card()

        addSwitchRow(card, getString(R.string.switch_schedule_title), store.scheduleEnabled) {
            store.scheduleEnabled = it
            if (it) ScheduleManager.scheduleNext(this) else ScheduleManager.cancel(this)
            AssistiveTouchService.refresh(this)
        }

        addValueRow(
            card,
            getString(R.string.schedule_from),
            ScheduleManager.formatTime(store.scheduleStart),
        ) {
            showTimePicker(store.scheduleStart) { minutes ->
                store.scheduleStart = minutes
                ScheduleManager.scheduleNext(this)
                AssistiveTouchService.refresh(this)
                buildUi()
            }
        }

        addValueRow(
            card,
            getString(R.string.schedule_to),
            ScheduleManager.formatTime(store.scheduleEnd),
        ) {
            showTimePicker(store.scheduleEnd) { minutes ->
                store.scheduleEnd = minutes
                ScheduleManager.scheduleNext(this)
                AssistiveTouchService.refresh(this)
                buildUi()
            }
        }

        content.addView(card)
    }

    private fun buildVisibilitySection() {
        content.addView(sectionHeader(getString(R.string.settings_section_visibility)))
        val card = card()

        addSwitchRow(card, getString(R.string.switch_hide_landscape), store.hideLandscape) {
            store.hideLandscape = it
            AssistiveTouchService.refresh(this)
        }

        val hiddenCount = store.hiddenApps().size
        val value = if (hiddenCount == 0) {
            getString(R.string.hide_apps_none)
        } else {
            getString(R.string.hide_apps_count, hiddenCount)
        }
        addValueRow(card, getString(R.string.hide_apps_title), value) {
            showHideAppsPicker()
        }

        content.addView(card)
    }

    private fun buildDataSection() {
        content.addView(sectionHeader(getString(R.string.settings_section_data)))
        val card = card()

        addIconRow(card, R.drawable.ic_row_export, 0xFF34C759.toInt(),
            getString(R.string.data_export)) {
            exportLauncher.launch("assistivetouch-settings.json")
        }
        addIconRow(card, R.drawable.ic_row_import, 0xFF00ACC1.toInt(),
            getString(R.string.data_import)) {
            importLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream"))
        }
        addIconRow(card, R.drawable.ic_row_update, 0xFFFF9F0A.toInt(),
            getString(R.string.update_row_title), value = updateDisplayValue()) {
            checkForUpdate(userTriggered = true)
        }

        content.addView(card)
    }

    /** Generic iOS-style single-choice dialog. */
    private fun showSingleChoice(title: String, labels: List<String>, checked: Int, onSelect: (Int) -> Unit) {
        val index = checked.coerceIn(0, labels.size - 1)
        androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle(title)
            .setSingleChoiceItems(labels.toTypedArray(), index) { dialog, which ->
                onSelect(which)
                dialog.dismiss()
            }
            .setNegativeButton(android.R.string.cancel) { dialog, _ -> dialog.dismiss() }
            .show()
    }

    private fun showTimePicker(currentMinutes: Int, onPicked: (Int) -> Unit) {
        android.app.TimePickerDialog(
            this,
            { _, hour, minute -> onPicked(hour * 60 + minute) },
            currentMinutes / 60,
            currentMinutes % 60,
            true,
        ).show()
    }

    private fun showHideAppsPicker() {
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = packageManager.queryIntentActivities(launcherIntent, 0)
            .map { info -> info.activityInfo.packageName to info.loadLabel(packageManager).toString() }
            .distinctBy { it.first }
            .sortedBy { it.second.lowercase() }
        if (apps.isEmpty()) {
            Ui.toast(this, R.string.toast_app_launch_failed)
            return
        }
        val hidden = store.hiddenApps().toMutableSet()
        val checked = apps.map { hidden.contains(it.first) }.toBooleanArray()
        val labels = apps.map { it.second }.toTypedArray()
        androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle(R.string.hide_apps_title)
            .setMultiChoiceItems(labels, checked) { _, which, isChecked ->
                val pkg = apps[which].first
                if (isChecked) hidden.add(pkg) else hidden.remove(pkg)
            }
            .setPositiveButton(android.R.string.ok) { _, _ ->
                store.setHiddenApps(hidden.toList().take(SettingsStore.MAX_HIDDEN_APPS))
                AssistiveTouchService.refresh(this)
                buildUi()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun exportSettingsTo(uri: Uri) {
        try {
            val json = store.toJson().toString(2)
            val out = contentResolver.openOutputStream(uri)
                ?: throw IllegalStateException("no stream")
            out.use { it.write(json.toByteArray(Charsets.UTF_8)) }
            Ui.toast(this, R.string.backup_exported)
        } catch (_: Throwable) {
            Ui.toast(this, R.string.backup_failed)
        }
    }

    private fun importSettingsFrom(uri: Uri) {
        try {
            val input = contentResolver.openInputStream(uri)
                ?: throw IllegalStateException("no stream")
            val text = input.use { it.readBytes().toString(Charsets.UTF_8) }
            if (!store.applyJson(org.json.JSONObject(text))) {
                throw IllegalStateException("bad json")
            }
            AssistiveTouchService.refresh(this)
            KeepAlive.schedule(this)
            ScheduleManager.scheduleNext(this)
            buildUi()
            Ui.toast(this, R.string.backup_imported)
        } catch (_: Throwable) {
            Ui.toast(this, R.string.backup_failed)
        }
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

        val windows = intArrayOf(200, 250, 330, 400, 500)
        addValueRow(card, getString(R.string.gesture_window), getString(R.string.value_ms, store.doubleTapMs)) {
            showSingleChoice(
                getString(R.string.gesture_window),
                windows.map { getString(R.string.value_ms, it) },
                windows.indexOf(store.doubleTapMs).coerceAtLeast(0),
            ) {
                store.doubleTapMs = windows[it]
                buildUi()
            }
        }

        val durations = intArrayOf(300, 400, 500, 700, 1000)
        addValueRow(card, getString(R.string.gesture_duration), getString(R.string.value_ms, store.longPressMs)) {
            showSingleChoice(
                getString(R.string.gesture_duration),
                durations.map { getString(R.string.value_ms, it) },
                durations.indexOf(store.longPressMs).coerceAtLeast(0),
            ) {
                store.longPressMs = durations[it]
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

        // AI smart order: the menu floats your most-used actions to the top.
        val smartCard = card()
        addSwitchRow(smartCard, getString(R.string.smart_order_title), store.smartOrderEnabled()) {
            store.setSmartOrderEnabled(it)
            AssistiveTouchService.refresh(this)
        }
        content.addView(smartCard)

        val card = card()

        // Shown in the user's menu order so ↑/↓ visibly rearrange the menu
        // (iOS "Customize Top Level Menu" parity).
        val ordered = store.menuOrder().mapNotNull { id -> ActionItem.all.find { it.id == id } }
        for (item in ordered) {
            addOrderableSwitchRow(
                card,
                title = getString(item.label),
                checked = store.isActionEnabled(item.id),
                onChange = { on ->
                    store.setActionEnabled(item.id, on)
                    AssistiveTouchService.refresh(this)
                },
                onMove = { delta -> moveAction(item.id, delta) },
            )
        }

        content.addView(card)
    }

    /** Swap an action with its neighbour in the persisted menu order. */
    private fun moveAction(id: String, delta: Int) {
        val order = store.menuOrder().toMutableList()
        val from = order.indexOf(id)
        val to = from + delta
        if (from < 0 || to < 0 || to >= order.size) return
        val tmp = order[from]
        order[from] = order[to]
        order[to] = tmp
        store.setMenuOrder(order)
        AssistiveTouchService.refresh(this)
        buildUi()
    }

    /** Like [addSwitchRow] but with ↑/↓ buttons that reorder the menu. */
    private fun addOrderableSwitchRow(
        card: LinearLayout,
        title: String,
        checked: Boolean,
        onChange: (Boolean) -> Unit,
        onMove: (Int) -> Unit,
    ) {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = dp(48)
            setPadding(dp(14), dp(6), dp(6), dp(6))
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

        fun arrow(glyph: String, desc: String, delta: Int) {
            row.addView(
                TextView(this).apply {
                    text = glyph
                    textSize = 15f
                    setTextColor(labelColor())
                    setPadding(dp(10), dp(6), dp(10), dp(6))
                    contentDescription = desc
                    isClickable = true
                    setOnClickListener { onMove(delta) }
                },
            )
        }
        arrow("↑", getString(R.string.desc_move_up), -1)
        arrow("↓", getString(R.string.desc_move_down), +1)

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
            card, getString(R.string.about_page_title),
            getString(R.string.about_page_subtitle),
        ) {
            startActivity(Intent(this, AboutActivity::class.java))
        }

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
            text = title.uppercase(java.util.Locale.getDefault())
            textSize = 12.5f
            typeface = Typeface.DEFAULT_BOLD
            letterSpacing = 0.07f
            setTextColor(color(R.color.ios_blue))
            setPadding(dp(16), dp(26), dp(16), dp(8))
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

    /**
     * Settings.app-style row (iOS 18/26): white glyph on a rounded
     * single-colour tile, title (+ optional subtitle), trailing value,
     * chevron. One colour per row, glyph roughly half the tile.
     */
    private fun addIconRow(
        card: LinearLayout,
        iconRes: Int,
        iconColor: Int,
        title: String,
        subtitle: String? = null,
        value: String? = null,
        onClick: (() -> Unit)? = null,
    ) {
        val row = if (onClick != null) newClickableRow() else LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = dp(56)
            setPadding(dp(14), dp(8), dp(14), dp(8))
        }
        if (onClick != null) row.setOnClickListener { onClick() }

        row.addView(
            ImageView(this).apply {
                val d = ContextCompat.getDrawable(this@MainActivity, iconRes)?.mutate()
                d?.setTint(0xFFFFFFFF.toInt())
                setImageDrawable(d)
                scaleType = ImageView.ScaleType.CENTER_INSIDE
                background = GradientDrawable().apply {
                    cornerRadius = dp(8).toFloat()
                    setColor(iconColor)
                }
                setPadding(dp(7), dp(7), dp(7), dp(7))
                layoutParams = LinearLayout.LayoutParams(dp(34), dp(34))
            },
        )

        val texts = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = dp(12)
            }
        }
        texts.addView(
            TextView(this).apply {
                text = title
                textSize = 16f
                setTextColor(labelColor())
                maxLines = 2
            },
        )
        if (subtitle != null) {
            texts.addView(
                TextView(this).apply {
                    text = subtitle
                    textSize = 13f
                    setTextColor(secondaryColor())
                    maxLines = 1
                    setPadding(0, dp(1), 0, 0)
                },
            )
        }
        row.addView(texts)

        if (value != null) {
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
        }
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

    // ------------------------------------------------------------ in-app updates

    /** Value shown on the "App update" row: latest known version or current. */
    private fun updateDisplayValue(): String =
        pendingUpdate?.let { getString(R.string.update_available, it.version) }
            ?: getString(R.string.app_version, appVersion())

    /**
     * Background release check. Silent on open (auto-prompts once per
     * version); interactive when the row is tapped.
     */
    private fun checkForUpdate(userTriggered: Boolean) {
        if (updateChecked && !userTriggered) return
        updateChecked = true
        if (userTriggered) Ui.toast(this, R.string.update_checking)
        var fetched: UpdateChecker.Latest? = null
        UpdateChecker.background({
            fetched = UpdateChecker.fetchLatest()
        }, {
            val latest = fetched
            val current = UpdateChecker.currentVersion(this)
            if (latest != null && UpdateChecker.isNewer(latest.version, current)) {
                pendingUpdate = latest
                if (userTriggered || dismissedVersion() != latest.version) {
                    showUpdateDialog(latest)
                }
            } else {
                pendingUpdate = null
                if (userTriggered) {
                    Ui.toast(this, getString(R.string.update_uptodate, current))
                }
            }
            if (!isFinishing && !isDestroyed) buildUi()
        })
    }

    private fun dismissedVersion(): String? =
        try {
            getSharedPreferences("update", MODE_PRIVATE).getString("dismissed", null)
        } catch (_: Throwable) {
            null
        }

    private fun showUpdateDialog(latest: UpdateChecker.Latest) {
        if (isFinishing || isDestroyed) return
        androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle(getString(R.string.update_dialog_title))
            .setMessage(getString(R.string.update_dialog_msg, latest.version))
            .setPositiveButton(getString(R.string.update_download)) { _, _ -> startDownload(latest) }
            .setNegativeButton(getString(R.string.update_later)) { _, _ ->
                try {
                    getSharedPreferences("update", MODE_PRIVATE).edit()
                        .putString("dismissed", latest.version).apply()
                } catch (_: Throwable) {
                    // ignore
                }
            }
            .show()
    }

    private fun startDownload(latest: UpdateChecker.Latest) {
        val url = latest.apkUrl
        if (url == null) {
            // Release without a matching APK asset — open the page in a browser.
            try {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(latest.pageUrl)))
            } catch (_: Throwable) {
                // no browser
            }
            return
        }
        Ui.toast(this, R.string.update_downloading)
        UpdateChecker.download(this, url) { file ->
            runOnUiThread {
                if (file == null) {
                    Ui.toast(this, R.string.update_download_failed)
                    return@runOnUiThread
                }
                if (!UpdateChecker.install(this, file)) {
                    // Per-source install permission missing: guide the user,
                    // they return here and tap the row again.
                    Ui.toast(this, R.string.update_install_hint)
                    UpdateChecker.openInstallPermission(this)
                }
            }
        }
    }

    private fun color(res: Int): Int = ContextCompat.getColor(this, res)

    private fun labelColor(): Int = color(R.color.label_primary)

    private fun secondaryColor(): Int = color(R.color.label_secondary)

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density + 0.5f).toInt()
}
