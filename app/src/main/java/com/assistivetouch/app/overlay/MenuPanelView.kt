package com.assistivetouch.app.overlay

import android.content.Context
import android.graphics.Canvas
import android.graphics.Outline
import android.graphics.RectF
import android.graphics.drawable.Drawable
import androidx.core.content.ContextCompat
import com.assistivetouch.app.R
import com.assistivetouch.app.SettingsStore
import com.assistivetouch.app.actions.MenuEntry
import com.assistivetouch.app.util.Ui
import kotlin.math.ceil

/**
 * The expanded AssistiveTouch menu: a dark liquid-glass squircle holding a
 * grid of icon chips with labels, animated with a staggered pop-in.
 *
 * Pure drawing view — touch handling and animation progress live in
 * [AssistiveTouchRoot].
 */
class MenuPanelView(context: Context, private val store: SettingsStore) : android.view.View(context) {

    var items: List<MenuEntry> = emptyList()
        private set

    /** Full-screen page mode: the panel fills the screen (inset a little). */
    var fullMode = false
        private set
    private var fullW = 0
    private var fullH = 0

    private var cellRects: List<RectF> = emptyList()
    private var iconDrawables: List<Drawable> = emptyList()
    private var progress = 0f

    private val density = resources.displayMetrics.density

    private val padPx = dp(PAD_DP)
    private var cellW = dp(CELL_W_DP)
    private var cellH = dp(CELL_H_DP)
    private var chipR = dp(CHIP_DP) / 2f
    private val gapX = dp(GAP_X_DP)
    private val gapY = dp(GAP_Y_DP)
    private val radiusPx = dp(PANEL_RADIUS_DP)

    private val labelPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xF2FFFFFF.toInt()
        textAlign = android.graphics.Paint.Align.CENTER
        textSize = LABEL_SP * resources.displayMetrics.scaledDensity
        typeface = Ui.mediumTypeface()
    }

    init {
        LiquidGlass.density = density
        outlineProvider = object : android.view.ViewOutlineProvider() {
            override fun getOutline(view: android.view.View, outline: Outline) {
                if (view.width > 0 && view.height > 0) {
                    outline.setRoundRect(0, 0, view.width, view.height, radiusPx)
                }
            }
        }
        elevation = dp(18f)
    }

    private fun dp(v: Float): Float = v * density
    private fun dp(v: Int): Int = (v * density + 0.5f).toInt()

    private fun columnCount(): Int = when {
        items.isEmpty() -> 1
        items.size == 1 -> 1
        items.size == 2 -> 2
        fullMode && items.size > 9 -> 4
        else -> 3
    }

    private fun rowCount(): Int = maxOf(1, ceil(items.size / columnCount().toFloat()).toInt())

    /**
     * Switch between the full-screen page and the compact floating panel.
     * [screenW]/[screenH] are the real screen size; until they are known the
     * panel keeps its compact size.
     */
    fun setFullMode(full: Boolean, screenW: Int, screenH: Int) {
        val inset = if (full) dp(FULL_INSET_DP).toInt() else 0
        val w = if (full && screenW > 0) screenW - inset * 2 else 0
        val h = if (full && screenH > 0) screenH - inset * 2 else 0
        if (fullMode == full && w == fullW && h == fullH) return
        fullMode = full
        fullW = w
        fullH = h
        rebuildLayout()
        requestLayout()
    }

    /** Panel size in px for the current item list. */
    fun desiredSize(): Pair<Int, Int> {
        if (fullMode && fullW > 0) return fullW to fullH
        val cols = columnCount()
        val rows = rowCount()
        val w = (padPx * 2 + cols * cellW + (cols - 1) * gapX).toInt()
        val h = (padPx * 2 + rows * cellH + (rows - 1) * gapY).toInt()
        return w to h
    }

    fun setItems(newItems: List<MenuEntry>) {
        items = newItems
        rebuildLayout()
        requestLayout()
        invalidate()
    }

    /** Animation progress (0 = closed, 1 = open), drives the staggered pop-in. */
    fun setProgress(value: Float) {
        if (progress != value) {
            progress = value
            invalidate()
        }
    }

    private fun rebuildLayout() {
        val cols = columnCount()
        if (fullMode && fullW > 0) {
            // Full-screen page: wider grid with proportionally larger chips,
            // centred in the page.
            val avail = fullW - padPx * 2 - (cols - 1) * gapX
            cellW = minOf(dp(MAX_CELL_W_DP), avail / cols)
            cellH = cellW * 1.15f
            chipR = minOf(dp(MAX_CHIP_DP), cellW * 0.62f) / 2f
        } else {
            cellW = dp(CELL_W_DP)
            cellH = dp(CELL_H_DP)
            chipR = dp(CHIP_DP) / 2f
        }
        val rows = rowCount()
        val contentW = cols * cellW + (cols - 1) * gapX
        val contentH = rows * cellH + (rows - 1) * gapY
        val originX = if (fullMode && fullW > 0) (fullW - contentW) / 2f else padPx
        val originY = if (fullMode && fullH > 0) (fullH - contentH) / 2f else padPx
        cellRects = items.mapIndexed { i, _ ->
            val col = i % cols
            val row = i / cols
            val left = originX + col * (cellW + gapX)
            val top = originY + row * (cellH + gapY)
            RectF(left, top, left + cellW, top + cellH)
        }
        iconDrawables = items.map { entry ->
            val icon = entry.loadIcon(context)?.mutate()
            if (icon != null && !entry.isApp) {
                icon.setTint(0xFFFFFFFF.toInt())
            }
            icon ?: ContextCompat.getDrawable(context, R.drawable.ic_status_overlay)!!
        }
    }

    /** Local coordinates → item index, or -1. */
    fun itemAt(x: Float, y: Float): Int {
        cellRects.forEachIndexed { index, rect ->
            if (rect.contains(x, y)) return index
        }
        return -1
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val (w, h) = desiredSize()
        setMeasuredDimension(
            MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(h, MeasureSpec.EXACTLY),
        )
    }

    private fun itemProgress(index: Int): Float {
        val stagger = 0.08f
        val raw = (progress * (1f + stagger * items.size) - stagger * index).coerceIn(0f, 1f)
        // smoothstep for a soft landing
        return raw * raw * (3f - 2f * raw)
    }

    override fun onDraw(canvas: Canvas) {
        if (items.isEmpty() && progress <= 0f) return

        val rect = RectF(0f, 0f, width.toFloat(), height.toFloat())
        LiquidGlass.drawPanel(canvas, rect, radiusPx, store.opacity / 100f)

        val iconSize = dp(ICON_DP)
        for (i in items.indices) {
            val p = itemProgress(i)
            if (p <= 0.01f) continue

            val cell = cellRects[i]
            val chipCx = cell.centerX()
            val chipCy = cell.top + chipR + dp(2f)

            // chip + icon pop together inside one save/restore pair
            canvas.save()
            val scale = 0.72f + 0.28f * p
            canvas.scale(scale, scale, chipCx, chipCy)
            canvas.saveLayerAlpha(chipCx - chipR, chipCy - chipR, chipCx + chipR, chipCy + chipR, (p * 255).toInt())
            LiquidGlass.drawChip(canvas, chipCx, chipCy, chipR)
            canvas.restore()

            val icon = iconDrawables[i]
            val half = iconSize / 2
            icon.setBounds(
                (chipCx - half).toInt(), (chipCy - half).toInt(),
                (chipCx + half).toInt(), (chipCy + half).toInt(),
            )
            icon.alpha = (p * 255).toInt()
            icon.draw(canvas)
            canvas.restore()

            // label
            labelPaint.alpha = (p * 255 * 0.96f).toInt()
            val labelTop = cell.top + chipR * 2 + dp(9f)
            val baseline = labelTop - labelPaint.ascent()
            canvas.drawText(
                items[i].label,
                cell.centerX(),
                baseline,
                labelPaint,
            )
        }
    }

    companion object {
        private const val PAD_DP = 18f
        private const val CELL_W_DP = 74f
        private const val CELL_H_DP = 82f
        private const val CHIP_DP = 50f
        private const val GAP_X_DP = 4f
        private const val GAP_Y_DP = 6f
        private const val PANEL_RADIUS_DP = 40f
        private const val ICON_DP = 24f
        private const val LABEL_SP = 10.5f

        // Full-screen page tuning.
        private const val FULL_INSET_DP = 14f
        private const val MAX_CELL_W_DP = 96f
        private const val MAX_CHIP_DP = 58f
    }
}
