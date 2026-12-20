package com.assistivetouch.app.overlay

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.animation.AccelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import com.assistivetouch.app.SettingsStore
import com.assistivetouch.app.actions.ActionItem
import com.assistivetouch.app.actions.MenuEntry
import com.assistivetouch.app.util.Ui
import kotlin.math.hypot

/**
 * Fullscreen root of the overlay window. Owns:
 *  - the glass orb (drag + tap),
 *  - the menu panel (staggered expand/collapse),
 *  - the dim scrim behind the open menu,
 *  - all touch logic, including pass-through when collapsed.
 *
 * Coordinates: [btnX]/[btnY] are always screen pixels (top-left of the orb).
 * While the window is in "collapsed" mode it is a small padded box around the
 * orb, so the local position is the padding; in "expanded" mode the window is
 * fullscreen at (0,0), so local == screen.
 */
class AssistiveTouchRoot(
    context: Context,
    private val store: SettingsStore,
) : FrameLayout(context) {

    val buttonView = GlassButtonView(context, store)
    val panelView = MenuPanelView(context, store)

    /** Real screen size in px (kept up to date by the service). */
    var screenW = 0
        set(value) { field = value; resizePanel(); clampButton(); positionChildren() }
    var screenH = 0
        set(value) { field = value; resizePanel(); clampButton(); positionChildren() }

    /** Button top-left in screen px. */
    var btnX = 0f
    var btnY = 0f

    /** Is the window currently fullscreen? (service flips this with its params) */
    var expandedConfig = false

    /** Is the menu logically open? Stays true while the close animation runs. */
    var expanded = false
        private set

    // Callbacks wired up by the service.
    var onExpandStart: (() -> Unit)? = null
    var onCollapseEnd: (() -> Unit)? = null
    var onButtonMoved: (() -> Unit)? = null
    var onActionSelected: ((MenuEntry) -> Unit)? = null
    var onEmptyMenu: (() -> Unit)? = null

    private var progress = 0f
    private var animator: ValueAnimator? = null
    private var animId = 0

    private val padPx = Ui.dp(context, WINDOW_PAD_DP).toFloat()
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop

    private var dragging = false
    private var dragMoved = false
    private var downRawX = 0f
    private var downRawY = 0f
    private var downBtnX = 0f
    private var downBtnY = 0f
    private var pressedItem = -1

    // Gesture recognition (long-press + optional double-tap).
    private val tapHandler = Handler(Looper.getMainLooper())
    private var longPressRunnable: Runnable? = null
    private var pendingSingleTap: Runnable? = null
    private var lastTapAt = 0L
    private var longPressFired = false

    // iOS "Idle Opacity": fade the orb after a moment without interaction.
    private var lastActiveAt = SystemClock.uptimeMillis()
    private var idleCheck: Runnable? = null

    private val scrimPaint = PaintFlagsWorkaround()

    init {
        setWillNotDraw(false) // we draw the scrim behind the children
        setBackgroundColor(Color.TRANSPARENT)

        addView(
            buttonView,
            LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.START),
        )
        addView(
            panelView,
            LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.START),
        )
        applyConfig()
    }

    /** Re-read settings: button size, menu items, panel size. */
    fun applyConfig() {
        val size = Ui.dp(context, store.buttonSizeDp)
        buttonView.layoutParams = LayoutParams(size, size, Gravity.TOP or Gravity.START)
        resizePanel()
        panelView.setItems(MenuEntry.buildList(context, store))
        val (w, h) = panelView.desiredSize()
        panelView.layoutParams = LayoutParams(w, h, Gravity.TOP or Gravity.START)
        clampButton()
        positionChildren()
        buttonView.syncShine()
        noteInteraction()
    }

    /** Keep the panel matched to the current menu style + screen size. */
    private fun resizePanel() {
        panelView.setFullMode(store.menuStyle == SettingsStore.STYLE_MENU_FULL, screenW, screenH)
        val (w, h) = panelView.desiredSize()
        val lp = panelView.layoutParams as? LayoutParams ?: return
        if (lp.width != w || lp.height != h) {
            lp.width = w
            lp.height = h
            panelView.layoutParams = lp
        }
    }

    /** Seed the orb position once the window exists (service computes it). */
    fun initPosition(x: Float, y: Float) {
        btnX = x
        btnY = y
        clampButton()
        positionChildren()
    }

    fun savePosition() {
        store.saveButtonPosition(btnX.toInt(), btnY.toInt())
    }

    private fun clampButton() {
        if (screenW <= 0 || screenH <= 0) return
        val size = buttonView.width.takeIf { it > 0 } ?: Ui.dp(context, store.buttonSizeDp)
        btnX = btnX.coerceIn(0f, (screenW - size).toFloat())
        btnY = btnY.coerceIn(0f, (screenH - size).toFloat())
    }

    private fun localBtnX(): Float = if (expandedConfig) btnX else padPx
    private fun localBtnY(): Float = if (expandedConfig) btnY else padPx

    private fun panelPosition(): Pair<Float, Float> {
        // Full-screen page: centred inset (a slim scrim ring stays tappable).
        if (panelView.fullMode && panelView.width > 0 && screenW > 0) {
            return (screenW - panelView.width) / 2f to (screenH - panelView.height) / 2f
        }
        val btnCx = btnX + buttonView.width / 2f
        val btnCy = btnY + buttonView.height / 2f
        val margin = Ui.dp(context, 10f)
        var px = btnCx - panelView.width / 2f
        var py = btnCy - panelView.height / 2f
        px = px.coerceIn(margin, (screenW - panelView.width - margin).coerceAtLeast(margin))
        py = py.coerceIn(margin, (screenH - panelView.height - margin).coerceAtLeast(margin))
        return px to py
    }

    private fun positionChildren() {
        buttonView.translationX = localBtnX()
        buttonView.translationY = localBtnY()
        if (expandedConfig && panelView.width > 0) {
            val (px, py) = panelPosition()
            panelView.translationX = px
            panelView.translationY = py
            if (panelView.fullMode) {
                // Full-screen page scales from its own centre (iOS sheet feel).
                panelView.pivotX = panelView.width / 2f
                panelView.pivotY = panelView.height / 2f
            } else {
                // Compact panel scales out of the orb's centre.
                panelView.pivotX = (localBtnX() + buttonView.width / 2f) - px
                panelView.pivotY = (localBtnY() + buttonView.height / 2f) - py
            }
        }
        updateVisuals()
    }

    private fun updateVisuals() {
        val p = progress
        panelView.alpha = p.coerceIn(0f, 1f)
        panelView.visibility = if (p > 0.001f) View.VISIBLE else View.INVISIBLE
        panelView.setProgress(p)
        val fade = (p * 1.6f).coerceIn(0f, 1f)
        val idle = if (idleDimmed()) store.idleDim / 100f else 1f
        buttonView.alpha = (1f - fade) * idle
        buttonView.scaleX = 1f - 0.12f * fade
        buttonView.scaleY = 1f - 0.12f * fade
    }

    private fun idleDimmed(): Boolean =
        store.idleFadeEnabled && (SystemClock.uptimeMillis() - lastActiveAt >= IDLE_DELAY_MS)

    /** Reset the idle timer and re-evaluate the fade immediately. */
    private fun noteInteraction() {
        lastActiveAt = SystemClock.uptimeMillis()
        idleCheck?.let { tapHandler.removeCallbacks(it) }
        val check = Runnable {
            idleCheck = null
            updateVisuals()
            invalidate()
        }
        idleCheck = check
        tapHandler.postDelayed(check, IDLE_DELAY_MS)
        updateVisuals()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val p = progress.coerceIn(0f, 1f)
        if (p > 0.001f && expandedConfig) {
            scrimPaint.color = ((p * SCRIM_ALPHA * 255).toInt() shl 24) // black with alpha
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), scrimPaint)
        }
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        super.onLayout(changed, l, t, r, b)
        positionChildren()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (screenW <= 0 && expandedConfig) {
            screenW = w
            screenH = h
        }
        positionChildren()
    }

    // ---------------------------------------------------------------- touch

    override fun onTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                if (expanded) {
                    noteInteraction()
                    pressedItem = panelView.itemAt(
                        ev.x - panelView.translationX,
                        ev.y - panelView.translationY,
                    )
                    return true
                }
                val bx = localBtnX()
                val by = localBtnY()
                val r = buttonView.width / 2f
                if (r > 0f && hypot(ev.x - (bx + r), ev.y - (by + r)) <= r * 1.25f) {
                    dragging = true
                    dragMoved = false
                    longPressFired = false
                    downRawX = ev.rawX
                    downRawY = ev.rawY
                    downBtnX = btnX
                    downBtnY = btnY
                    noteInteraction()
                    buttonView.setPressVisual(true)
                    // A second quick tap cancels the pending single-tap action
                    // so it can be promoted to a double-tap instead.
                    pendingSingleTap?.let { tapHandler.removeCallbacks(it) }
                    pendingSingleTap = null
                    scheduleLongPress()
                    return true
                }
                // Outside the orb → let the tap fall through to the app below.
                return false
            }

            MotionEvent.ACTION_MOVE -> {
                if (dragging) {
                    val dx = ev.rawX - downRawX
                    val dy = ev.rawY - downRawY
                    if (!dragMoved && hypot(dx, dy) > touchSlop) {
                        dragMoved = true
                        buttonView.setPressVisual(false)
                    }
                    if (dragMoved) {
                        btnX = downBtnX + dx
                        btnY = downBtnY + dy
                        clampButton()
                        onButtonMoved?.invoke()
                        positionChildren()
                    }
                    return true
                }
                return expanded
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (expanded) {
                    val idx = pressedItem
                    pressedItem = -1
                    if (ev.actionMasked == MotionEvent.ACTION_UP && idx >= 0) {
                        val lx = ev.x - panelView.translationX
                        val ly = ev.y - panelView.translationY
                        if (panelView.itemAt(lx, ly) == idx && idx < panelView.items.size) {
                            val item = panelView.items[idx]
                            haptic()
                            setExpanded(false)
                            onActionSelected?.invoke(item)
                            return true
                        }
                    }
                    // Tap outside the panel closes the menu (iOS behaviour).
                    if (ev.actionMasked == MotionEvent.ACTION_UP) {
                        val lx = ev.x - panelView.translationX
                        val ly = ev.y - panelView.translationY
                        val insidePanel = lx >= 0 && ly >= 0 &&
                            lx <= panelView.width && ly <= panelView.height
                        if (!insidePanel) setExpanded(false)
                    }
                    return true
                }

                if (dragging) {
                    dragging = false
                    buttonView.setPressVisual(false)
                    cancelLongPressTimer()
                    when {
                        dragMoved -> {
                            // A drag always wins, even if a long-press fired first.
                            snapToEdge()
                            savePosition()
                        }
                        longPressFired -> {
                            // Long-press gesture already consumed this touch.
                        }
                        ev.actionMasked == MotionEvent.ACTION_UP -> handleOrbTap()
                    }
                    return true
                }
                return false
            }
        }
        return super.onTouchEvent(ev)
    }

    fun toggleExpanded() = setExpanded(!expanded)

    fun setExpanded(value: Boolean) {
        if (expanded == value) return
        if (value) {
            if (panelView.items.isEmpty()) {
                onEmptyMenu?.invoke()
                return
            }
            expanded = true
            expandedConfig = true
            onExpandStart?.invoke() // window goes fullscreen first
            haptic()
            animateProgress(1f, OvershootInterpolator(1.15f), 330L, null)
        } else {
            // Keep `expanded` true until the close animation finishes so
            // outside taps stay swallowed while the menu fades away.
            animateProgress(0f, AccelerateInterpolator(1.15f), 190L) {
                expanded = false
                expandedConfig = false
                onCollapseEnd?.invoke() // window shrinks back to the orb
            }
        }
    }

    private fun animateProgress(
        target: Float,
        interpolator: android.animation.TimeInterpolator,
        durationMs: Long,
        onEnd: (() -> Unit)?,
    ) {
        animator?.cancel()
        val id = ++animId
        val anim = ValueAnimator.ofFloat(progress, target)
        anim.duration = durationMs
        anim.interpolator = interpolator
        anim.addUpdateListener { valueAnimator ->
            if (id != animId) return@addUpdateListener
            progress = valueAnimator.animatedValue as Float
            updateVisuals()
            invalidate()
        }
        anim.addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: Animator) {
                if (id != animId) return
                progress = target
                updateVisuals()
                invalidate()
                onEnd?.invoke()
            }
        })
        animator = anim
        anim.start()
    }

    /** Spring the orb to the nearest horizontal edge, like iOS. */
    private fun snapToEdge() {
        if (screenW <= 0) return
        val margin = Ui.dp(context, 8f)
        val size = buttonView.width
        val centre = btnX + size / 2f
        val target = if (centre < screenW / 2f) {
            margin
        } else {
            (screenW - size - margin).toFloat()
        }
        val from = btnX
        animator?.cancel()
        val id = ++animId
        val anim = ValueAnimator.ofFloat(from, target)
        anim.duration = 260L
        anim.interpolator = OvershootInterpolator(0.9f)
        anim.addUpdateListener { valueAnimator ->
            if (id != animId) return@addUpdateListener
            btnX = (valueAnimator.animatedValue as Float).coerceIn(0f, (screenW - size).toFloat())
            onButtonMoved?.invoke()
            positionChildren()
        }
        anim.addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: Animator) {
                if (id != animId) return
                savePosition()
            }
        })
        animator = anim
        anim.start()
    }

    // ------------------------------------------------------------- gestures

    /** Single tap on the orb — opens the menu, or feeds double-tap detection. */
    private fun handleOrbTap() {
        if (store.doubleTapAction == SettingsStore.GESTURE_NONE) {
            lastTapAt = 0L
            toggleExpanded()
            return
        }
        val now = SystemClock.uptimeMillis()
        if (now - lastTapAt < store.doubleTapMs) {
            pendingSingleTap?.let { tapHandler.removeCallbacks(it) }
            pendingSingleTap = null
            lastTapAt = 0L
            performGesture(store.doubleTapAction)
            return
        }
        lastTapAt = now
        val runnable = Runnable {
            pendingSingleTap = null
            if (!dragging && !longPressFired) toggleExpanded()
        }
        pendingSingleTap = runnable
        tapHandler.postDelayed(runnable, SINGLE_TAP_DELAY_MS)
    }

    private fun scheduleLongPress() {
        cancelLongPressTimer()
        if (store.longPressAction == SettingsStore.GESTURE_NONE) return
        val runnable = Runnable {
            if (dragging && !dragMoved && !longPressFired) {
                longPressFired = true
                buttonView.setPressVisual(false)
                performGesture(store.longPressAction)
            }
        }
        longPressRunnable = runnable
        tapHandler.postDelayed(runnable, store.longPressMs.toLong())
    }

    private fun cancelLongPressTimer() {
        longPressRunnable?.let { tapHandler.removeCallbacks(it) }
        longPressRunnable = null
    }

    private fun performGesture(actionId: String) {
        val item = ActionItem.fromId(actionId) ?: return
        Ui.haptic(context, store.haptics, GESTURE_HAPTIC_MS)
        onActionSelected?.invoke(
            MenuEntry(id = item.id, label = context.getString(item.label), iconRes = item.icon),
        )
    }

    override fun onDetachedFromWindow() {
        tapHandler.removeCallbacksAndMessages(null)
        longPressRunnable = null
        pendingSingleTap = null
        idleCheck = null
        animator?.cancel()
        super.onDetachedFromWindow()
    }

    private fun haptic() = Ui.haptic(context, store.haptics)

    companion object {
        const val WINDOW_PAD_DP = 16
        private const val SCRIM_ALPHA = 0.32f
        private const val SINGLE_TAP_DELAY_MS = 280L
        private const val GESTURE_HAPTIC_MS = 25L
        private const val IDLE_DELAY_MS = 3000L
    }
}

/** Minimal anti-aliased paint used for the scrim. */
private class PaintFlagsWorkaround : android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
