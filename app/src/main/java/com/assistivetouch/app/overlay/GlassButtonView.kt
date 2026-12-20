package com.assistivetouch.app.overlay

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Outline
import android.view.View
import android.view.ViewOutlineProvider
import android.view.animation.LinearInterpolator
import com.assistivetouch.app.SettingsStore
import com.assistivetouch.app.util.Ui

/**
 * The floating orb — a circular liquid-glass button with a real
 * elevation shadow (via a custom oval outline) and an optional
 * rotating specular highlight ("live shine").
 */
class GlassButtonView(context: Context, private val store: SettingsStore) : View(context) {

    private var pressedVisual = false
    private var shineAngle = SHINE_BASE_ANGLE

    /** Slow orbit of the specular highlight (iOS 26 dynamic light). */
    private val shineAnimator = ValueAnimator.ofFloat(0f, 360f).apply {
        duration = 8000L
        repeatCount = ValueAnimator.INFINITE
        repeatMode = ValueAnimator.RESTART
        interpolator = LinearInterpolator()
        addUpdateListener { animator ->
            shineAngle = SHINE_BASE_ANGLE + (animator.animatedValue as Float)
            invalidate()
        }
    }

    init {
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                if (view.width > 0 && view.height > 0) {
                    outline.setOval(0, 0, view.width, view.height)
                }
            }
        }
        elevation = Ui.dp(context, 10f)
        LiquidGlass.density = resources.displayMetrics.density
    }

    fun setPressVisual(pressed: Boolean) {
        if (pressedVisual != pressed) {
            pressedVisual = pressed
            invalidate()
        }
    }

    /** Start/stop the shine to match the current preference. */
    fun syncShine() {
        if (store.shineEnabled) {
            if (!shineAnimator.isStarted) shineAnimator.start()
        } else {
            if (shineAnimator.isStarted) shineAnimator.cancel()
            shineAngle = SHINE_BASE_ANGLE
            invalidate()
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        syncShine()
    }

    override fun onDetachedFromWindow() {
        shineAnimator.cancel()
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        LiquidGlass.drawButton(
            canvas = canvas,
            cx = width / 2f,
            cy = height / 2f,
            radius = width / 2f,
            opacity = store.opacity / 100f,
            pressed = pressedVisual,
            style = store.orbStyle,
            accent = SettingsStore.ACCENT_COLORS[store.accentIndex],
            shineAngle = shineAngle,
        )
    }

    private companion object {
        const val SHINE_BASE_ANGLE = 200f
    }
}
