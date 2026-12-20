package com.assistivetouch.app.overlay

import android.content.Context
import android.graphics.Canvas
import android.graphics.Outline
import android.view.View
import android.view.ViewOutlineProvider
import com.assistivetouch.app.SettingsStore
import com.assistivetouch.app.util.Ui

/**
 * The floating orb itself — a circular liquid-glass button with a real
 * elevation shadow (via a custom oval outline).
 */
class GlassButtonView(context: Context, private val store: SettingsStore) : View(context) {

    private var pressedVisual = false

    init {
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                if (view.width > 0 && view.height > 0) {
                    outline.setOval(0, 0, view.width, view.height)
                }
            }
        }
        elevation = Ui.dp(context, 10f).toFloat()
        LiquidGlass.density = resources.displayMetrics.density
    }

    fun setPressVisual(pressed: Boolean) {
        if (pressedVisual != pressed) {
            pressedVisual = pressed
            invalidate()
        }
    }

    override fun onDraw(canvas: Canvas) {
        LiquidGlass.drawButton(
            canvas = canvas,
            cx = width / 2f,
            cy = height / 2f,
            radius = width / 2f,
            opacity = store.opacity / 100f,
            pressed = pressedVisual,
        )
    }
}
