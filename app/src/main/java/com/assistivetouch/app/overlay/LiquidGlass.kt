package com.assistivetouch.app.overlay

import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader

/**
 * Canvas painters for the Liquid Glass look.
 *
 * Design language (iconic iOS AssistiveTouch):
 *  - the floating button is a milky white glass orb with a specular arc,
 *  - the expanded menu is a dark frosted squircle with light-catching borders,
 *  - every chip inside the menu is a miniature glass lens.
 *
 * All alpha is scaled by the user opacity preference so the whole overlay
 * fades together.
 */
object LiquidGlass {

    /** Set once by the views; identical on every instance. */
    var density: Float = 1f

    private fun dp(v: Float): Float = v * density

    private fun argb(alpha: Float, r: Int, g: Int, b: Int): Int =
        ((alpha.coerceIn(0f, 1f) * 255).toInt() shl 24) or (r shl 16) or (g shl 8) or b

    /** The floating orb: white translucent glass. */
    fun drawButton(canvas: Canvas, cx: Float, cy: Float, radius: Float, opacity: Float, pressed: Boolean) {
        val a = opacity.coerceIn(0f, 1f)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)

        // Dimensional base — brighter toward the top-left.
        p.shader = RadialGradient(
            cx - radius * 0.35f, cy - radius * 0.45f, radius * 1.7f,
            intArrayOf(
                argb(a * 0.92f, 255, 255, 255),
                argb(a * 0.62f, 252, 252, 254),
                argb(a * 0.34f, 232, 234, 242),
            ),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP,
        )
        p.style = Paint.Style.FILL
        canvas.drawCircle(cx, cy, radius, p)

        // Inner lens ring for depth.
        p.shader = null
        p.style = Paint.Style.STROKE
        p.strokeWidth = dp(1f)
        p.color = argb(a * 0.22f, 255, 255, 255)
        canvas.drawCircle(cx, cy, radius * 0.55f, p)

        // Outer border: light top-left → shade bottom-right.
        p.strokeWidth = dp(1.6f)
        p.shader = LinearGradient(
            cx - radius, cy - radius, cx + radius, cy + radius,
            intArrayOf(
                argb(0.95f, 255, 255, 255),
                argb(0.50f, 255, 255, 255),
                argb(0.38f, 38, 38, 46),
            ),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawCircle(cx, cy, radius - dp(0.9f), p)

        // Specular highlight arc.
        p.shader = null
        p.color = argb(0.95f, 255, 255, 255)
        p.strokeCap = Paint.Cap.ROUND
        p.strokeWidth = dp(2.2f)
        val arc = RectF(
            cx - radius * 0.76f, cy - radius * 0.76f,
            cx + radius * 0.76f, cy + radius * 0.76f,
        )
        canvas.drawArc(arc, 202f, 58f, false, p)

        if (pressed) {
            p.shader = null
            p.style = Paint.Style.FILL
            p.color = argb(0.28f, 255, 255, 255)
            canvas.drawCircle(cx, cy, radius, p)
        }
    }

    /** The expanded menu: dark frosted squircle with a refractive border. */
    fun drawPanel(canvas: Canvas, rect: RectF, radius: Float, opacity: Float) {
        val a = opacity.coerceIn(0f, 1f)
        val w = rect.width()
        val h = rect.height()
        val p = Paint(Paint.ANTI_ALIAS_FLAG)

        val path = android.graphics.Path().apply { addRoundRect(rect, radius, radius, android.graphics.Path.Direction.CW) }
        canvas.save()
        canvas.clipPath(path)

        // Base fill: vertical dark glass.
        p.style = Paint.Style.FILL
        p.shader = LinearGradient(
            0f, rect.top, 0f, rect.bottom,
            intArrayOf(
                argb(a * 0.66f, 30, 30, 34),
                argb(a * 0.58f, 46, 46, 52),
                argb(a * 0.70f, 22, 22, 26),
            ),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawRect(rect, p)

        // Top sheen.
        p.shader = LinearGradient(
            0f, rect.top, 0f, rect.top + h * 0.5f,
            intArrayOf(argb(a * 0.30f, 255, 255, 255), argb(0f, 255, 255, 255)),
            floatArrayOf(0f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawRect(rect.left, rect.top, rect.right, rect.top + h * 0.5f, p)

        // Top-left radial glow.
        p.shader = RadialGradient(
            rect.left + w * 0.18f, rect.top + h * 0.04f, maxOf(w, h) * 0.8f,
            intArrayOf(argb(a * 0.24f, 255, 255, 255), argb(0f, 255, 255, 255)),
            floatArrayOf(0f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawRect(rect, p)

        // Bottom inner shade for depth.
        p.shader = LinearGradient(
            0f, rect.bottom - h * 0.35f, 0f, rect.bottom,
            intArrayOf(argb(0f, 0, 0, 0), argb(a * 0.38f, 0, 0, 0)),
            floatArrayOf(0f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawRect(rect.left, rect.bottom - h * 0.35f, rect.right, rect.bottom, p)

        canvas.restore()

        // Refractive border: bright top, catch-light at the bottom edge.
        p.shader = LinearGradient(
            0f, rect.top, 0f, rect.bottom,
            intArrayOf(
                argb(0.88f, 255, 255, 255),
                argb(0.26f, 255, 255, 255),
                argb(0.20f, 0, 0, 0),
                argb(0.55f, 255, 255, 255),
            ),
            floatArrayOf(0f, 0.40f, 0.80f, 1f),
            Shader.TileMode.CLAMP,
        )
        p.style = Paint.Style.STROKE
        p.strokeWidth = dp(1.4f)
        canvas.drawRoundRect(rect, radius, radius, p)
    }

    /** Mini glass lens behind each menu icon (drawn on the dark panel). */
    fun drawChip(canvas: Canvas, cx: Float, cy: Float, radius: Float) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)

        p.style = Paint.Style.FILL
        p.shader = RadialGradient(
            cx - radius * 0.4f, cy - radius * 0.5f, radius * 1.9f,
            intArrayOf(
                argb(0.60f, 255, 255, 255),
                argb(0.26f, 255, 255, 255),
                argb(0.14f, 170, 170, 184),
            ),
            floatArrayOf(0f, 0.6f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawCircle(cx, cy, radius, p)

        p.shader = null
        p.style = Paint.Style.STROKE
        p.strokeWidth = dp(1.1f)
        p.shader = LinearGradient(
            cx - radius, cy - radius, cx + radius, cy + radius,
            intArrayOf(
                argb(0.80f, 255, 255, 255),
                argb(0.22f, 255, 255, 255),
                argb(0.30f, 0, 0, 0),
            ),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawCircle(cx, cy, radius - dp(0.6f), p)
    }
}
