package com.assistivetouch.app

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.util.Size
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.NotFoundException
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer
import java.util.concurrent.Executors

/**
 * Full-screen QR scanner (v1.11.0) — CameraX preview with a ZXing
 * analyzer (fully offline, no Play-services dependency), iOS-style
 * overlay: back chevron + title, corner-bracket reticle, hint,
 * permission card.
 *
 * The decoded text travels back through [onResult]; null = cancelled.
 */
class QrScanActivity : AppCompatActivity() {

    private var provider: ProcessCameraProvider? = null
    private val executor = Executors.newSingleThreadExecutor()
    private var delivered = false

    private lateinit var previewView: PreviewView
    private lateinit var slot: FrameLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }

        previewView = PreviewView(this).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
        root.addView(previewView, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT,
        ))

        // ---- iOS nav overlay ---------------------------------------------
        val back = TextView(this).apply {
            text = "‹"
            textSize = 30f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            setPadding(dp(12), dp(10), dp(16), 0)
            isClickable = true
            isFocusable = true
            contentDescription = getString(R.string.action_back)
            setOnClickListener { finish() }
        }
        val title = TextView(this).apply {
            text = "Scan"
            textSize = 17f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
        }
        val topBar = FrameLayout(this).apply {
            setBackgroundColor(0x66000000)
            addView(back, FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
            ).apply { gravity = Gravity.START or Gravity.CENTER_VERTICAL })
            addView(title, FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, dp(56),
            ).apply { gravity = Gravity.CENTER })
        }
        root.addView(topBar, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT,
        ))

        // ---- reticle + hint ----------------------------------------------
        root.addView(ReticleView(this), FrameLayout.LayoutParams(dp(240), dp(240)).apply {
            gravity = Gravity.CENTER
        })
        root.addView(
            TextView(this).apply {
                text = getString(R.string.qr_scan_hint)
                textSize = 14f
                setTextColor(Color.WHITE)
                setShadowLayer(6f, 0f, 1f, 0xCC000000.toInt())
            },
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
            ).apply {
                gravity = Gravity.CENTER_HORIZONTAL or Gravity.BOTTOM
                bottomMargin = dp(96)
            },
        )

        // ---- permission / no-camera slot ---------------------------------
        slot = FrameLayout(this)
        root.addView(slot, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT,
        ).apply { gravity = Gravity.CENTER })

        setContentView(root)

        when {
            !packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY) ->
                showNoCamera()
            hasCameraPermission() -> startCamera()
            else -> showPermissionCard()
        }
    }

    private fun hasCameraPermission(): Boolean =
        ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED

    private fun showPermissionCard() {
        slot.removeAllViews()
        slot.addView(buildCard(
            getString(R.string.qr_permission_msg),
            getString(R.string.qr_grant),
        ) {
            requestPermissions(arrayOf(Manifest.permission.CAMERA), REQ_CAMERA)
        })
    }

    private fun showNoCamera() {
        slot.removeAllViews()
        slot.addView(buildCard(getString(R.string.qr_no_camera), null, null))
    }

    /** iOS-style dark rounded card with a message and optional action. */
    private fun buildCard(message: String, actionLabel: String?, action: (() -> Unit)?): LinearLayout {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(28), dp(24), dp(28), dp(24))
            background = GradientDrawable().apply {
                cornerRadius = dp(16).toFloat()
                setColor(0xE61C1C1E.toInt())
            }
        }
        card.addView(
            TextView(this).apply {
                text = message
                textSize = 15f
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(dp(260), LinearLayout.LayoutParams.WRAP_CONTENT)
            },
        )
        if (actionLabel != null && action != null) {
            card.addView(
                TextView(this).apply {
                    text = actionLabel
                    textSize = 16f
                    typeface = Typeface.DEFAULT_BOLD
                    setTextColor(Color.WHITE)
                    gravity = Gravity.CENTER
                    setPadding(dp(24), dp(12), dp(24), dp(12))
                    background = GradientDrawable().apply {
                        cornerRadius = dp(12).toFloat()
                        setColor(ContextCompat.getColor(this@QrScanActivity, R.color.ios_blue))
                    }
                    isClickable = true
                    isFocusable = true
                    setOnClickListener { action() }
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                    ).apply { topMargin = dp(18) }
                },
            )
        }
        return card
    }

    override fun onRequestPermissionsResult(
        requestCode: Int, permissions: Array<out String>, grantResults: IntArray,
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode != REQ_CAMERA) return
        if (grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) {
            slot.removeAllViews()
            startCamera()
        } else {
            Toast.makeText(this, R.string.qr_permission_msg, Toast.LENGTH_SHORT).show()
            showPermissionCard()
        }
    }

    private fun startCamera() {
        val future = ProcessCameraProvider.getInstance(this)
        future.addListener({
            val p = future.get()
            provider = p
            val preview = Preview.Builder().build().also {
                it.setSurfaceProvider(previewView.surfaceProvider)
            }
            val analyze = ImageAnalysis.Builder()
                .setTargetResolution(Size(1280, 720))
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build()
            analyze.setAnalyzer(executor) { image -> analyzeFrame(image) }
            try {
                p.unbindAll()
                p.bindToLifecycle(this, CameraSelector.DEFAULT_BACK_CAMERA, preview, analyze)
            } catch (e: IllegalArgumentException) {
                try {
                    p.unbindAll()
                    p.bindToLifecycle(this, CameraSelector.DEFAULT_FRONT_CAMERA, preview, analyze)
                } catch (e2: Exception) {
                    showNoCamera()
                }
            }
        }, ContextCompat.getMainExecutor(this))
    }

    // ---- ZXing analyzer ---------------------------------------------------
    private fun analyzeFrame(image: ImageProxy) {
        try {
            val rotation = image.imageInfo.rotationDegrees
            val plane = image.planes[0]
            val w = image.width
            val h = image.height
            val rowStride = plane.rowStride
            val raw = ByteArray(plane.buffer.remaining()).also { plane.buffer.get(it) }
            // tighten rows — rowStride may carry padding
            val tight = if (rowStride == w) raw else ByteArray(w * h).also { out ->
                var o = 0
                for (y in 0 until h) {
                    System.arraycopy(raw, y * rowStride, out, o, w)
                    o += w
                }
            }
            val (data, dw, dh) = when (rotation) {
                90 -> Triple(transpose90(tight, w, h), h, w)
                180 -> Triple(tight.reversedArray(), w, h)
                270 -> Triple(transpose270(tight, w, h), h, w)
                else -> Triple(tight, w, h)
            }
            val reader = MultiFormatReader().apply {
                setHints(
                    mapOf(
                        DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE),
                        DecodeHintType.TRY_HARDER to true,
                    ),
                )
            }
            val source = PlanarYUVLuminanceSource(data, dw, dh, 0, 0, dw, dh, false)
            val result = reader.decode(BinaryBitmap(HybridBinarizer(source)))
            runOnUiThread { deliver(result.text) }
        } catch (e: NotFoundException) {
            // no QR in this frame — keep scanning
        } catch (e: Exception) {
            // frame race during teardown — ignore
        } finally {
            image.close()
        }
    }

    /** 90° clockwise luminance transpose. */
    private fun transpose90(src: ByteArray, w: Int, h: Int): ByteArray {
        val dst = ByteArray(src.size)
        var di = 0
        for (cx in 0 until h) {
            for (cy in 0 until w) {
                dst[di++] = src[(h - 1 - cx) * w + cy]
            }
        }
        return dst
    }

    /** 270° clockwise (90° counter-clockwise) luminance transpose. */
    private fun transpose270(src: ByteArray, w: Int, h: Int): ByteArray {
        val dst = ByteArray(src.size)
        var di = 0
        for (cx in 0 until h) {
            for (cy in 0 until w) {
                dst[di++] = src[cx * w + (w - 1 - cy)]
            }
        }
        return dst
    }

    private fun deliver(text: String) {
        if (delivered) return
        delivered = true
        val cb = onResult
        onResult = null
        cb?.invoke(text)
        finish()
    }

    override fun onDestroy() {
        super.onDestroy()
        if (!delivered) {
            val cb = onResult
            onResult = null
            cb?.invoke(null)
        }
        try {
            provider?.unbindAll()
        } catch (e: Exception) {
            // provider never bound
        }
        executor.shutdown()
    }

    private fun dp(v: Int): Int =
        (v * resources.displayMetrics.density + 0.5f).toInt()

    /** iOS-style white corner brackets (scan frame). */
    private inner class ReticleView(context: Context) : View(context) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            strokeWidth = dp(4).toFloat()
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
        }

        override fun onDraw(canvas: Canvas) {
            val w = width.toFloat()
            val h = height.toFloat()
            val len = dp(36).toFloat()
            // top-left
            canvas.drawLine(0f, len, 0f, 0f, paint)
            canvas.drawLine(0f, 0f, len, 0f, paint)
            // top-right
            canvas.drawLine(w - len, 0f, w, 0f, paint)
            canvas.drawLine(w, 0f, w, len, paint)
            // bottom-left
            canvas.drawLine(0f, h - len, 0f, h, paint)
            canvas.drawLine(0f, h, len, h, paint)
            // bottom-right
            canvas.drawLine(w - len, h, w, h, paint)
            canvas.drawLine(w, h - len, w, h, paint)
        }
    }

    companion object {
        private const val REQ_CAMERA = 101
        /** Set by the QR tool before launching; null = cancelled. */
        @Volatile
        var onResult: ((String?) -> Unit)? = null
    }
}
