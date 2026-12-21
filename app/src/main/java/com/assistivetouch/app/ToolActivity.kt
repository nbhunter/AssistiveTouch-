package com.assistivetouch.app

import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.content.ContextCompat

/**
 * Full-page tool host (v1.10.0) — every tool opens as its own screen
 * instead of a dialog:
 *  - iOS navigation bar: back chevron, centred bold title, hairline
 *  - scrollable content for regular tools, full-bleed black for the
 *    iPhone Calculator (fullscreen flag on the [Toolbox.Tool])
 *  - destroy hook so live tools (stopwatch) can clean up their timers
 */
class ToolActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val tool = intent?.getStringExtra(EXTRA_TOOL)?.let { Toolbox.byId(it) }
        if (tool == null) {
            finish()
            return
        }
        val initial = Toolbox.takePendingInput()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(
                if (tool.fullscreen) Color.BLACK
                else ContextCompat.getColor(this@ToolActivity, R.color.grouped_bg),
            )
        }

        // ---- iOS navigation bar ------------------------------------------
        val titleColor =
            if (tool.fullscreen) Color.WHITE
            else ContextCompat.getColor(this, R.color.label_primary)
        val accent =
            if (tool.fullscreen) Color.WHITE
            else ContextCompat.getColor(this, R.color.ios_blue)

        val back = TextView(this).apply {
            text = "‹"
            textSize = 30f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(accent)
            setPadding(dp(12), 0, dp(16), 6)
            isClickable = true
            isFocusable = true
            contentDescription = getString(R.string.action_back)
            setOnClickListener { finish() }
        }
        val title = TextView(this).apply {
            text = tool.name
            textSize = 17f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(titleColor)
            gravity = Gravity.CENTER
            maxLines = 1
            layoutParams = LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f,
            )
        }
        // balancing spacer keeps the title optically centred
        val spacer = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(56), 1)
        }
        val navBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = dp(48)
            setPadding(dp(4), dp(6), dp(4), dp(6))
            if (tool.fullscreen) setBackgroundColor(Color.BLACK)
            else setBackgroundResource(R.drawable.bg_card)
        }
        navBar.addView(back)
        navBar.addView(title)
        navBar.addView(spacer)
        root.addView(navBar)
        if (!tool.fullscreen) {
            root.addView(View(this).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, 1,
                )
                setBackgroundColor(ContextCompat.getColor(this@ToolActivity, R.color.separator))
            })
        }

        // ---- content ------------------------------------------------------
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        if (tool.fullscreen) {
            root.addView(content, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f,
            ))
        } else {
            val scroll = ScrollView(this).apply {
                isFillViewport = true
                isVerticalScrollBarEnabled = false
                isHorizontalScrollBarEnabled = false
                clipToPadding = false
            }
            scroll.addView(content, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ))
            root.addView(scroll, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f,
            ).apply { bottomMargin = dp(8) })
        }

        setContentView(root)
        if (tool.fullscreen) window.statusBarColor = Color.BLACK
        tool.build(this, content, initial)
    }

    override fun onDestroy() {
        super.onDestroy()
        Toolbox.runDestroyHook()
    }

    private fun dp(v: Int): Int =
        (v * resources.displayMetrics.density + 0.5f).toInt()

    companion object {
        const val EXTRA_TOOL = "tool"
    }
}
