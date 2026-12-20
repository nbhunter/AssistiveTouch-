package com.assistivetouch.app.util

import android.content.Context
import android.graphics.Typeface
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.util.TypedValue
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.core.content.ContextCompat

/** Small shared UI helpers. */
object Ui {

    fun dp(context: Context, value: Float): Float =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value, context.resources.displayMetrics)

    fun dp(context: Context, value: Int): Int = dp(context, value.toFloat()).toInt()

    fun sp(context: Context, value: Float): Float =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, value, context.resources.displayMetrics)

    fun toast(context: Context, @StringRes resId: Int) {
        Toast.makeText(context.applicationContext, resId, Toast.LENGTH_SHORT).show()
    }

    fun toast(context: Context, text: CharSequence) {
        Toast.makeText(context.applicationContext, text, Toast.LENGTH_SHORT).show()
    }

    /** Light one-shot vibration used by the overlay (no permission issues on API 26+). */
    fun haptic(context: Context, enabled: Boolean, durationMs: Long = 12) {
        if (!enabled) return
        try {
            val vibrator = ContextCompat.getSystemService(context, Vibrator::class.java) ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(durationMs)
            }
        } catch (_: Throwable) {
            // Some devices refuse; never crash over haptics.
        }
    }

    fun mediumTypeface(): Typeface =
        Typeface.create("sans-serif-medium", Typeface.NORMAL)
}
