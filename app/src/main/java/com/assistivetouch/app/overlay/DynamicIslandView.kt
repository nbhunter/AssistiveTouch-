package com.assistivetouch.app.overlay

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import android.view.View
import androidx.core.content.ContextCompat
import com.assistivetouch.app.R
import com.assistivetouch.app.SettingsStore
import com.assistivetouch.app.actions.ActionItem
import com.assistivetouch.app.util.Ui
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.min

/**
 * iPhone-style **Dynamic Island**: a black pill at the top centre of the
 * screen showing the time and battery, morphing between three states:
 *
 *  - [Mode.PILL]   compact glanceable pill (tap → expand),
 *  - [Mode.CARD]   expanded card: big clock, date, battery and up to three
 *                  quick actions taken from the enabled menu actions
 *                  (tap outside collapses — FLAG_WATCH_OUTSIDE_TOUCH),
 *  - [Mode.FEEDBACK] a short "island toast" shown right after a menu action
 *                  runs (icon + label), auto-collapsing after a moment.
 *
 * The window is always sized strictly to the visible state (research: keep
 * overlay windows bounded so Android 12+ never dims or blocks touches on the
 * apps below). Positioning, params and sizing live in the service.
 */
class DynamicIslandView(
    context: Context,
    private val store: SettingsStore,
    /** The service re-measures the view and calls WindowManager.updateViewLayout. */
    private val onWindowChanged: () -> Unit,
    /** A quick-action chip in the expanded card was tapped. */
    private val onQuickAction: (ActionItem) -> Unit,
) : View(context) {

    enum class Mode { PILL, CARD, FEEDBACK }

    var mode: Mode = Mode.PILL
        private set

    private val handler = Handler(Looper.getMainLooper())
    private var batteryPct = -1
    private var charging = false
    private var quickActions: List<ActionItem> = emptyList()
    private var quickIcons: List<Drawable> = emptyList()
    private var feedbackIcon = 0
    private var feedbackLabel = ""

    private val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())
    private val dateFormat = SimpleDateFormat("EEE, d MMM", Locale.getDefault())

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xF2000000.toInt() }
    private val chipPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x38FFFFFF }
    private val whitePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt() }
    private val dimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x99FFFFFF.toInt() }
    private val greenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF30D158.toInt() }

    private val tickRunnable = object : Runnable {
        override fun run() {
            readBattery()
            invalidate()
            handler.postDelayed(this, TICK_MS)
        }
    }

    // ------------------------------------------------------------ sizing

    private fun dp(v: Float): Int = (v * resources.displayMetrics.density + 0.5f).toInt()

    private fun desiredWidth(): Int = when (mode) {
        Mode.PILL -> dp(PILL_W_DP)
        Mode.CARD -> min(dp(CARD_W_DP), resources.displayMetrics.widthPixels - dp(24f))
        Mode.FEEDBACK -> dp(FEEDBACK_W_DP)
    }

    private fun desiredHeight(): Int = when (mode) {
        Mode.PILL -> dp(PILL_H_DP)
        Mode.CARD -> dp(CARD_H_DP)
        Mode.FEEDBACK -> dp(FEEDBACK_H_DP)
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        setMeasuredDimension(
            MeasureSpec.makeMeasureSpec(desiredWidth(), MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(desiredHeight(), MeasureSpec.EXACTLY),
        )
    }

    // ------------------------------------------------------------ state

    fun refresh() {
        readBattery()
        quickActions = store.enabledActions().take(3)
        quickIcons = quickActions.map { item ->
            ContextCompat.getDrawable(context, item.icon)?.mutate()?.apply {
                setTint(0xFFFFFFFF.toInt())
            } ?: ContextCompat.getDrawable(context, R.drawable.ic_status_overlay)!!
        }
        invalidate()
    }

    fun expand() {
        if (mode == Mode.CARD) return
        mode = Mode.CARD
        onWindowChanged()
        invalidate()
    }

    fun collapse() {
        if (mode == Mode.PILL) return
        handler.removeCallbacksAndMessages(null)
        mode = Mode.PILL
        onWindowChanged()
        invalidate()
        handler.postDelayed(tickRunnable, TICK_MS)
    }

    /** Island-style confirmation after a menu action ran. */
    fun showFeedback(iconRes: Int, label: String) {
        if (iconRes <= 0) return
        feedbackIcon = iconRes
        feedbackLabel = label
        handler.removeCallbacksAndMessages(null)
        mode = Mode.FEEDBACK
        onWindowChanged()
        invalidate()
        handler.postDelayed({
            if (mode == Mode.FEEDBACK) collapse()
        }, FEEDBACK_MS)
    }

    private fun readBattery() {
        try {
            val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val level = intent?.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = intent?.getIntExtra(android.os.BatteryManager.EXTRA_SCALE, 100) ?: 100
            batteryPct = if (level >= 0 && scale > 0) (level * 100 / scale) else -1
            charging = intent?.getIntExtra(android.os.BatteryManager.EXTRA_STATUS, -1) ==
                android.os.BatteryManager.BATTERY_STATUS_CHARGING
        } catch (_: Throwable) {
            batteryPct = -1
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        readBattery()
        quickActions = store.enabledActions().take(3)
        handler.postDelayed(tickRunnable, TICK_MS)
    }

    override fun onDetachedFromWindow() {
        handler.removeCallbacksAndMessages(null)
        super.onDetachedFromWindow()
    }

    // ------------------------------------------------------------ touch

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_OUTSIDE -> {
                // Tapped anywhere else on the screen → fold back to the pill.
                if (mode != Mode.PILL) collapse()
                return true
            }

            MotionEvent.ACTION_UP -> when (mode) {
                Mode.PILL -> expand()
                Mode.CARD -> {
                    val hit = computeChips().firstOrNull { it.first.contains(event.x, event.y) }
                    collapse()
                    hit?.let { onQuickAction(it.second) }
                }

                Mode.FEEDBACK -> collapse()
            }
        }
        return true
    }

    private fun computeChips(): List<Pair<RectF, ActionItem>> {
        val n = quickActions.size
        if (n == 0 || width <= 0) return emptyList()
        val chip = dp(CHIP_DP)
        val gap = dp(CHIP_GAP_DP)
        val totalW = n * chip + (n - 1) * gap
        var x = (width - totalW) / 2f
        val y = (height - dp(60f)).toFloat()
        return quickActions.map { item ->
            val rect = RectF(x, y, x + chip, y + chip)
            x += chip + gap
            rect to item
        }
    }

    // ------------------------------------------------------------ drawing

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val radius = when (mode) {
            Mode.PILL, Mode.FEEDBACK -> h / 2f
            Mode.CARD -> min(h / 2f, dp(CARD_RADIUS_DP).toFloat())
        }
        canvas.drawRoundRect(RectF(0f, 0f, w, h), radius, radius, bgPaint)

        when (mode) {
            Mode.PILL -> drawPill(canvas, w, h)
            Mode.CARD -> drawCard(canvas, w, h)
            Mode.FEEDBACK -> drawFeedback(canvas, w, h)
        }
    }

    private fun sp(v: Float): Float = v * resources.displayMetrics.scaledDensity

    private fun drawPill(canvas: Canvas, w: Float, h: Float) {
        whitePaint.textSize = sp(PILL_TEXT_SP)
        whitePaint.typeface = Ui.mediumTypeface()
        dimPaint.textSize = sp(PILL_TEXT_SP)

        val time = timeFormat.format(Date())
        val batt = if (batteryPct >= 0) "$batteryPct%" else ""
        val dot = "·"
        whitePaint.textAlign = Paint.Align.LEFT
        dimPaint.textAlign = Paint.Align.LEFT

        val timeW = whitePaint.measureText(time)
        val dotW = dimPaint.measureText(dot)
        val battW = if (batt.isNotEmpty()) whitePaint.measureText(batt) else 0f
        val gap = dp(6f).toFloat()
        val total = timeW + gap + dotW + gap + battW
        var x = (w - total) / 2f
        val baseline = h / 2f - (whitePaint.ascent() + whitePaint.descent()) / 2f

        canvas.drawText(time, x, baseline, whitePaint)
        x += timeW + gap
        canvas.drawText(dot, x, baseline, dimPaint)
        x += dotW + gap
        if (batt.isNotEmpty()) {
            canvas.drawText(batt, x, baseline, if (charging) greenPaint.apply {
                textSize = sp(PILL_TEXT_SP)
                textAlign = Paint.Align.LEFT
                typeface = Ui.mediumTypeface()
            } else whitePaint)
        }
    }

    private fun drawCard(canvas: Canvas, w: Float, h: Float) {
        val pad = dp(20f).toFloat()

        // Big clock + date (left), battery (right).
        whitePaint.typeface = Ui.mediumTypeface()
        whitePaint.textAlign = Paint.Align.LEFT
        whitePaint.textSize = sp(CLOCK_SP)
        val time = timeFormat.format(Date())
        val timeBaseline = pad - whitePaint.ascent() + sp(4f)
        canvas.drawText(time, pad, timeBaseline, whitePaint)

        dimPaint.textAlign = Paint.Align.LEFT
        dimPaint.textSize = sp(DATE_SP)
        val date = dateFormat.format(Date())
        canvas.drawText(date, pad, timeBaseline + sp(DATE_SP) + sp(6f), dimPaint)

        whitePaint.textAlign = Paint.Align.RIGHT
        whitePaint.textSize = sp(BATT_SP)
        val batt = if (batteryPct >= 0) "$batteryPct%" else "--"
        val battPaint = if (charging) greenPaint.apply {
            textSize = sp(BATT_SP)
            textAlign = Paint.Align.RIGHT
        } else whitePaint
        canvas.drawText(batt, w - pad, timeBaseline - sp(2f), battPaint)
        // Quick-action chips.
        dimPaint.textAlign = Paint.Align.CENTER
        dimPaint.textSize = sp(CHIP_LABEL_SP)
        for ((i, pair) in computeChips().withIndex()) {
            val (rect, _) = pair
            canvas.drawRoundRect(rect, rect.height() / 2f, rect.height() / 2f, chipPaint)
            val icon = quickIcons.getOrNull(i) ?: continue
            val iconSize = dp(22f)
            val cx = rect.centerX()
            val cy = rect.centerY()
            icon.setBounds(
                (cx - iconSize / 2).toInt(), (cy - iconSize / 2).toInt(),
                (cx + iconSize / 2).toInt(), (cy + iconSize / 2).toInt(),
            )
            icon.draw(canvas)
            val label = context.getString(quickActions[i].label)
            canvas.drawText(label, cx, rect.bottom + sp(11f), dimPaint)
        }
    }

    private fun drawFeedback(canvas: Canvas, w: Float, h: Float) {
        whitePaint.typeface = Ui.mediumTypeface()
        whitePaint.textAlign = Paint.Align.LEFT
        whitePaint.textSize = sp(FEEDBACK_TEXT_SP)

        val label = feedbackLabel
        val textW = whitePaint.measureText(label)
        val iconSize = dp(20f)
        val gap = dp(10f)
        val total = iconSize + gap + textW
        var x = (w - total) / 2f
        val baseline = h / 2f - (whitePaint.ascent() + whitePaint.descent()) / 2f

        val icon = ContextCompat.getDrawable(context, feedbackIcon)?.mutate()
        if (icon != null) {
            icon.setTint(0xFFFFFFFF.toInt())
            icon.setBounds(
                x.toInt(), (h / 2f - iconSize / 2).toInt(),
                (x + iconSize).toInt(), (h / 2f + iconSize / 2).toInt(),
            )
            icon.draw(canvas)
        }
        x += iconSize + gap
        canvas.drawText(label, x, baseline, whitePaint)
    }

    private companion object {
        const val PILL_W_DP = 132f
        const val PILL_H_DP = 30f
        const val PILL_TEXT_SP = 13f
        const val CARD_W_DP = 330f
        const val CARD_H_DP = 132f
        const val CARD_RADIUS_DP = 34f
        const val CLOCK_SP = 26f
        const val DATE_SP = 11.5f
        const val BATT_SP = 15f
        const val CHIP_DP = 44f
        const val CHIP_GAP_DP = 26f
        const val CHIP_LABEL_SP = 9.5f
        const val FEEDBACK_W_DP = 190f
        const val FEEDBACK_H_DP = 54f
        const val FEEDBACK_TEXT_SP = 13f
        const val TICK_MS = 15_000L
        const val FEEDBACK_MS = 1900L
    }
}
