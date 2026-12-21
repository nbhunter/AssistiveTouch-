package com.assistivetouch.app

import android.app.Activity
import android.graphics.Color
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import java.net.URLDecoder
import java.net.URLEncoder
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.Random
import java.util.UUID
import kotlin.math.roundToInt

/**
 * Built-in toolbox: 12 self-contained tools for hacker / student /
 * developer / general use. Pure computation — no extra permissions.
 * v1.7.0.
 */
object Toolbox {

    data class Tool(
        val id: String,
        val name: String,
        val emoji: String,
        val show: (Activity) -> Unit,
    )

    val all: List<Tool> = listOf(
        Tool("calc", "Calculator", "🧮", ::showCalculator),
        Tool("convert", "Unit Converter", "🔄", ::showUnitConverter),
        Tool("base64", "Base64", "🔐", ::showBase64),
        Tool("hash", "Hash Generator", "🔑", ::showHash),
        Tool("password", "Password Generator", "🛡️", ::showPassword),
        Tool("json", "JSON Formatter", "📋", ::showJson),
        Tool("url", "URL Codec", "🔗", ::showUrlCodec),
        Tool("uuid", "UUID Generator", "🆔", ::showUuid),
        Tool("timestamp", "Timestamp", "⏱️", ::showTimestamp),
        Tool("percent", "Percentage", "💯", ::showPercentage),
        Tool("random", "Random Number", "🎲", ::showRandom),
        Tool("color", "Color Picker", "🎨", ::showColorPicker),
    )

    // ------------------------------------------------------------ helpers

    private fun dp(activity: Activity, v: Int): Int =
        (v * activity.resources.displayMetrics.density + 0.5f).toInt()

    private fun label(activity: Activity, text: String, size: Float = 14f): TextView =
        TextView(activity).apply {
            this.text = text
            textSize = size
            setTextColor(Color.parseColor("#888888"))
        }

    private fun input(activity: Activity, hint: String, multiline: Boolean = false): EditText =
        EditText(activity).apply {
            this.hint = hint
            textSize = 15f
            setHintTextColor(Color.parseColor("#AAAAAA"))
            setTextColor(Color.parseColor("#222222"))
            if (multiline) {
                inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
                minLines = 3
                gravity = Gravity.TOP
            }
        }

    private fun button(activity: Activity, text: String, onClick: () -> Unit): TextView =
        TextView(activity).apply {
            this.text = text
            textSize = 15f
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor("#00ACC1"))
            setPadding(dp(activity, 16), dp(activity, 10), dp(activity, 16), dp(activity, 10))
            isClickable = true
            setOnClickListener { onClick() }
        }

    private fun output(activity: Activity): TextView =
        TextView(activity).apply {
            textSize = 14f
            setTextColor(Color.parseColor("#222222"))
            setBackgroundColor(Color.parseColor("#F0F0F0"))
            setPadding(dp(activity, 10), dp(activity, 8), dp(activity, 10), dp(activity, 8))
            typeface = android.graphics.Typeface.MONOSPACE
            visibility = View.GONE
        }

    private fun vSpace(activity: Activity, dpVal: Int): View =
        View(activity).apply {
            layoutParams = LinearLayout.LayoutParams(1, dp(activity, dpVal))
        }

    private fun dialog(activity: Activity, title: String, content: View): AlertDialog =
        AlertDialog.Builder(activity)
            .setTitle(title)
            .setView(content)
            .setNegativeButton("Close", null)
            .show()

    private fun showOutput(tv: TextView, text: String) {
        tv.text = text
        tv.visibility = View.VISIBLE
    }

    // ------------------------------------------------------------ 1. Calculator

    /** Recursive-descent evaluator for + - * / ( ) and unary minus. */
    private class ExprEvaluator(tokens: List<String>) {
        private val toks = tokens
        private var pos = 0

        fun evaluate(): Double {
            val r = parseExpr()
            if (pos < toks.size) throw IllegalArgumentException("unexpected '${toks[pos]}'")
            return r
        }

        private fun peek(): String? = toks.getOrNull(pos)
        private fun next(): String? = toks.getOrNull(pos++)?.also { }

        private fun parseExpr(): Double {
            var r = parseTerm()
            while (peek() == "+" || peek() == "-") {
                val op = next()
                val rhs = parseTerm()
                r = if (op == "+") r + rhs else r - rhs
            }
            return r
        }

        private fun parseTerm(): Double {
            var r = parseFactor()
            while (peek() == "*" || peek() == "/") {
                val op = next()
                val rhs = parseFactor()
                r = if (op == "*") r * rhs else r / rhs
            }
            return r
        }

        private fun parseFactor(): Double {
            val t = next() ?: throw IllegalArgumentException("unexpected end")
            return when {
                t == "-" -> -parseFactor()
                t == "(" -> {
                    val r = parseExpr()
                    if (next() != ")") throw IllegalArgumentException("expected ')'")
                    r
                }
                else -> t.toDoubleOrNull() ?: throw IllegalArgumentException("bad number '$t'")
            }
        }
    }

    private fun tokenize(s: String): List<String> {
        val out = mutableListOf<String>()
        var i = 0
        while (i < s.length) {
            when {
                s[i].isWhitespace() -> i++
                s[i] in "+-*/()" -> { out.add(s[i].toString()); i++ }
                s[i].isDigit() || s[i] == '.' -> {
                    val start = i
                    while (i < s.length && (s[i].isDigit() || s[i] == '.')) i++
                    out.add(s.substring(start, i))
                }
                else -> throw IllegalArgumentException("bad char '${s[i]}'")
            }
        }
        return out
    }

    private fun showCalculator(activity: Activity) {
        val layout = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(activity, 20), dp(activity, 8), dp(activity, 20), dp(activity, 8))
        }
        val et = input(activity, "e.g. (2+3)*4")
        val out = output(activity)
        layout.addView(et)
        layout.addView(vSpace(activity, 8))
        layout.addView(button(activity, "Calculate") {
            try {
                val result = ExprEvaluator(tokenize(et.text.toString())).evaluate()
                showOutput(out, if (result == result.toLong().toDouble()) result.toLong().toString() else result.toString())
            } catch (e: Exception) {
                showOutput(out, "Error: ${e.message}")
            }
        })
        layout.addView(vSpace(activity, 8))
        layout.addView(out)
        dialog(activity, "Calculator", layout)
    }

    // ------------------------------------------------------------ 2. Unit Converter

    private val unitCategories = mapOf(
        "Length" to mapOf(
            "Meter" to 1.0, "Kilometer" to 1000.0, "Centimeter" to 0.01,
            "Millimeter" to 0.001, "Mile" to 1609.344, "Yard" to 0.9144,
            "Foot" to 0.3048, "Inch" to 0.0254,
        ),
        "Weight" to mapOf(
            "Kilogram" to 1.0, "Gram" to 0.001, "Milligram" to 0.000001,
            "Pound" to 0.45359237, "Ounce" to 0.028349523125, "Ton" to 1000.0,
        ),
        "Temperature" to mapOf(
            "Celsius" to 1.0, "Fahrenheit" to 1.0, "Kelvin" to 1.0,
        ),
    )

    private fun showUnitConverter(activity: Activity) {
        val layout = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(activity, 20), dp(activity, 8), dp(activity, 20), dp(activity, 8))
        }
        val categories = unitCategories.keys.toList()
        var catIdx = 0
        val fromView = TextView(activity).apply {
            text = "From: —"
            textSize = 15f
            setTextColor(Color.parseColor("#222222"))
            setPadding(0, 0, 0, dp(activity, 4))
            isClickable = true
        }
        val toView = TextView(activity).apply {
            text = "To: —"
            textSize = 15f
            setTextColor(Color.parseColor("#222222"))
            setPadding(0, 0, 0, dp(activity, 8))
            isClickable = true
        }
        val catView = TextView(activity).apply {
            text = "Category: ${categories[0]}"
            textSize = 15f
            setTextColor(Color.parseColor("#00ACC1"))
            setPadding(0, 0, 0, dp(activity, 8))
            isClickable = true
            setOnClickListener {
                AlertDialog.Builder(activity)
                    .setTitle("Category")
                    .setItems(categories.toTypedArray()) { _, which ->
                        catIdx = which
                        text = "Category: ${categories[which]}"
                        fromView.text = "From: —"
                        toView.text = "To: —"
                    }
                    .show()
            }
        }
        val et = input(activity, "Value")
        val out = output(activity)
        var fromUnit = ""
        var toUnit = ""

        fun pickFrom() {
            val units = unitCategories[categories[catIdx]]!!.keys.toList()
            AlertDialog.Builder(activity)
                .setTitle("From unit")
                .setItems(units.toTypedArray()) { _, which ->
                    fromUnit = units[which]
                    fromView.text = "From: $fromUnit"
                }
                .show()
        }
        fun pickTo() {
            val units = unitCategories[categories[catIdx]]!!.keys.toList()
            AlertDialog.Builder(activity)
                .setTitle("To unit")
                .setItems(units.toTypedArray()) { _, which ->
                    toUnit = units[which]
                    toView.text = "To: $toUnit"
                }
                .show()
        }
        fromView.setOnClickListener { pickFrom() }
        toView.setOnClickListener { pickTo() }

        layout.addView(catView)
        layout.addView(fromView)
        layout.addView(toView)
        layout.addView(et)
        layout.addView(vSpace(activity, 8))
        layout.addView(button(activity, "Convert") {
            val v = et.text.toString().toDoubleOrNull()
            if (v == null || fromUnit.isEmpty() || toUnit.isEmpty()) {
                showOutput(out, "Pick units and enter a value")
                return@button
            }
            val cat = categories[catIdx]
            val result = if (cat == "Temperature") {
                convertTemperature(v, fromUnit, toUnit)
            } else {
                val factors = unitCategories[cat]!!
                v * factors[fromUnit]!! / factors[toUnit]!!
            }
            showOutput(out, "$v $fromUnit = $result $toUnit")
        })
        layout.addView(vSpace(activity, 8))
        layout.addView(out)
        dialog(activity, "Unit Converter", layout)
    }

    private fun convertTemperature(v: Double, from: String, to: String): Double {
        // to Celsius
        val c = when (from) {
            "Celsius" -> v
            "Fahrenheit" -> (v - 32) * 5 / 9
            "Kelvin" -> v - 273.15
            else -> v
        }
        return when (to) {
            "Celsius" -> c
            "Fahrenheit" -> c * 9 / 5 + 32
            "Kelvin" -> c + 273.15
            else -> c
        }
    }

    // ------------------------------------------------------------ 3. Base64

    private fun showBase64(activity: Activity) {
        val layout = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(activity, 20), dp(activity, 8), dp(activity, 20), dp(activity, 8))
        }
        val et = input(activity, "Text to encode / decode", multiline = true)
        val out = output(activity)
        layout.addView(et)
        layout.addView(vSpace(activity, 8))
        val btnRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
        btnRow.addView(button(activity, "Encode") {
            val src = et.text.toString()
            if (src.isEmpty()) return@button
            val encoded = android.util.Base64.encodeToString(src.toByteArray(), android.util.Base64.NO_WRAP)
            showOutput(out, encoded)
        })
        btnRow.addView(vSpace(activity, 8))
        btnRow.addView(button(activity, "Decode") {
            val src = et.text.toString()
            if (src.isEmpty()) return@button
            try {
                val decoded = String(android.util.Base64.decode(src, android.util.Base64.NO_WRAP))
                showOutput(out, decoded)
            } catch (_: Exception) {
                showOutput(out, "Invalid Base64 input")
            }
        })
        layout.addView(btnRow)
        layout.addView(vSpace(activity, 8))
        layout.addView(out)
        dialog(activity, "Base64", layout)
    }

    // ------------------------------------------------------------ 4. Hash

    private fun showHash(activity: Activity) {
        val layout = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(activity, 20), dp(activity, 8), dp(activity, 20), dp(activity, 8))
        }
        val et = input(activity, "Text to hash")
        val out = output(activity)
        layout.addView(et)
        layout.addView(vSpace(activity, 8))
        val btnRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
        for (algo in listOf("MD5", "SHA-1", "SHA-256")) {
            btnRow.addView(button(activity, algo) {
                val src = et.text.toString()
                if (src.isEmpty()) return@button
                try {
                    val digest = MessageDigest.getInstance(algo)
                    val hash = digest.digest(src.toByteArray())
                    val hex = hash.joinToString("") { "%02x".format(it) }
                    showOutput(out, "$algo: $hex")
                } catch (_: Exception) {
                    showOutput(out, "Error computing $algo")
                }
            })
            btnRow.addView(vSpace(activity, 6))
        }
        layout.addView(btnRow)
        layout.addView(vSpace(activity, 8))
        layout.addView(out)
        dialog(activity, "Hash Generator", layout)
    }

    // ------------------------------------------------------------ 5. Password

    private fun showPassword(activity: Activity) {
        val layout = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(activity, 20), dp(activity, 8), dp(activity, 20), dp(activity, 8))
        }
        val lengthView = TextView(activity).apply {
            text = "Length: 16"
            textSize = 15f
            setTextColor(Color.parseColor("#222222"))
            setPadding(0, 0, 0, dp(activity, 8))
        }
        val seek = android.widget.SeekBar(activity).apply {
            max = 64 - 4
            progress = 16 - 4
            setOnSeekBarChangeListener(object : android.widget.SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: android.widget.SeekBar?, p: Int, fu: Boolean) {
                    lengthView.text = "Length: ${p + 4}"
                }
                override fun onStartTrackingTouch(sb: android.widget.SeekBar?) {}
                override fun onStopTrackingTouch(sb: android.widget.SeekBar?) {}
            })
        }
        val out = output(activity)
        layout.addView(lengthView)
        layout.addView(seek)
        layout.addView(vSpace(activity, 8))
        layout.addView(button(activity, "Generate") {
            val len = seek.progress + 4
            val chars = "abcdefghijkmnopqrstuvwxyzABCDEFGHJKLMNPQRSTUVWXYZ23456789!@#\$%^&*()-_=+"
            val rnd = Random()
            val pw = (1..len).map { chars[rnd.nextInt(chars.length)] }.joinToString("")
            showOutput(out, pw)
        })
        layout.addView(vSpace(activity, 8))
        layout.addView(out)
        dialog(activity, "Password Generator", layout)
    }

    // ------------------------------------------------------------ 6. JSON Formatter

    private fun showJson(activity: Activity) {
        val layout = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(activity, 20), dp(activity, 8), dp(activity, 20), dp(activity, 8))
        }
        val et = input(activity, "Paste JSON here", multiline = true)
        val out = output(activity)
        layout.addView(et)
        layout.addView(vSpace(activity, 8))
        layout.addView(button(activity, "Format") {
            val src = et.text.toString().trim()
            if (src.isEmpty()) return@button
            try {
                val obj = org.json.JSONObject(src)
                showOutput(out, obj.toString(2))
            } catch (_: Exception) {
                try {
                    val arr = org.json.JSONArray(src)
                    showOutput(out, arr.toString(2))
                } catch (_: Exception) {
                    showOutput(out, "Invalid JSON")
                }
            }
        })
        layout.addView(vSpace(activity, 8))
        layout.addView(out)
        dialog(activity, "JSON Formatter", layout)
    }

    // ------------------------------------------------------------ 7. URL Codec

    private fun showUrlCodec(activity: Activity) {
        val layout = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(activity, 20), dp(activity, 8), dp(activity, 20), dp(activity, 8))
        }
        val et = input(activity, "URL or encoded string", multiline = true)
        val out = output(activity)
        layout.addView(et)
        layout.addView(vSpace(activity, 8))
        val btnRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
        btnRow.addView(button(activity, "Encode") {
            val src = et.text.toString()
            if (src.isEmpty()) return@button
            showOutput(out, URLEncoder.encode(src, "UTF-8"))
        })
        btnRow.addView(vSpace(activity, 8))
        btnRow.addView(button(activity, "Decode") {
            val src = et.text.toString()
            if (src.isEmpty()) return@button
            try {
                showOutput(out, URLDecoder.decode(src, "UTF-8"))
            } catch (_: Exception) {
                showOutput(out, "Invalid encoded input")
            }
        })
        layout.addView(btnRow)
        layout.addView(vSpace(activity, 8))
        layout.addView(out)
        dialog(activity, "URL Codec", layout)
    }

    // ------------------------------------------------------------ 8. UUID

    private fun showUuid(activity: Activity) {
        val layout = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(activity, 20), dp(activity, 8), dp(activity, 20), dp(activity, 8))
        }
        val out = output(activity)
        layout.addView(button(activity, "Generate UUID v4") {
            showOutput(out, UUID.randomUUID().toString())
        })
        layout.addView(vSpace(activity, 8))
        layout.addView(out)
        dialog(activity, "UUID Generator", layout)
    }

    // ------------------------------------------------------------ 9. Timestamp

    private fun showTimestamp(activity: Activity) {
        val layout = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(activity, 20), dp(activity, 8), dp(activity, 20), dp(activity, 8))
        }
        val et = input(activity, "Epoch ms or date (yyyy-MM-dd HH:mm:ss)")
        val out = output(activity)
        layout.addView(et)
        layout.addView(vSpace(activity, 8))
        val btnRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
        btnRow.addView(button(activity, "Now") {
            val now = System.currentTimeMillis()
            val date = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date(now))
            showOutput(out, "$now ms\n$date")
        })
        btnRow.addView(vSpace(activity, 8))
        btnRow.addView(button(activity, "Convert") {
            val src = et.text.toString().trim()
            if (src.isEmpty()) return@button
            try {
                if (src.all { it.isDigit() }) {
                    val ms = src.toLong()
                    val date = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date(ms))
                    showOutput(out, "$ms ms\n$date")
                } else {
                    val date = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).parse(src)
                    if (date != null) {
                        showOutput(out, "${date.time} ms\n${src}")
                    } else {
                        showOutput(out, "Unparseable date")
                    }
                }
            } catch (_: Exception) {
                showOutput(out, "Invalid input")
            }
        })
        layout.addView(btnRow)
        layout.addView(vSpace(activity, 8))
        layout.addView(out)
        dialog(activity, "Timestamp Converter", layout)
    }

    // ------------------------------------------------------------ 10. Percentage

    private fun showPercentage(activity: Activity) {
        val layout = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(activity, 20), dp(activity, 8), dp(activity, 20), dp(activity, 8))
        }
        val et1 = input(activity, "Value (e.g. 200)")
        val et2 = input(activity, "Percent (e.g. 15)")
        val out = output(activity)
        layout.addView(label(activity, "What is X% of Y?"))
        layout.addView(et1)
        layout.addView(vSpace(activity, 6))
        layout.addView(et2)
        layout.addView(vSpace(activity, 8))
        layout.addView(button(activity, "Calculate") {
            val v = et1.text.toString().toDoubleOrNull()
            val p = et2.text.toString().toDoubleOrNull()
            if (v == null || p == null) {
                showOutput(out, "Enter two numbers")
                return@button
            }
            val result = v * p / 100.0
            val formatted = if (result == result.toLong().toDouble()) result.toLong().toString() else "%.4f".format(result)
            showOutput(out, "$p% of $v = $formatted")
        })
        layout.addView(vSpace(activity, 8))
        layout.addView(out)
        dialog(activity, "Percentage Calculator", layout)
    }

    // ------------------------------------------------------------ 11. Random Number

    private fun showRandom(activity: Activity) {
        val layout = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(activity, 20), dp(activity, 8), dp(activity, 20), dp(activity, 8))
        }
        val etMin = input(activity, "Min (e.g. 1)")
        val etMax = input(activity, "Max (e.g. 100)")
        val out = output(activity)
        layout.addView(etMin)
        layout.addView(vSpace(activity, 6))
        layout.addView(etMax)
        layout.addView(vSpace(activity, 8))
        layout.addView(button(activity, "Generate") {
            val min = etMin.text.toString().toIntOrNull() ?: 0
            val max = etMax.text.toString().toIntOrNull() ?: 100
            if (min > max) {
                showOutput(out, "Min must be ≤ max")
                return@button
            }
            val r = Random().nextInt(max - min + 1) + min
            showOutput(out, r.toString())
        })
        layout.addView(vSpace(activity, 8))
        layout.addView(out)
        dialog(activity, "Random Number", layout)
    }

    // ------------------------------------------------------------ 12. Color Picker

    private fun showColorPicker(activity: Activity) {
        val layout = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(activity, 20), dp(activity, 8), dp(activity, 20), dp(activity, 8))
        }
        val et = input(activity, "Hex color (e.g. #FF5733 or FF5733)")
        val preview = View(activity).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(activity, 48),
            )
            setBackgroundColor(Color.parseColor("#FF5733"))
        }
        val out = output(activity)
        layout.addView(et)
        layout.addView(vSpace(activity, 8))
        layout.addView(preview)
        layout.addView(vSpace(activity, 8))
        layout.addView(button(activity, "Preview") {
            var hex = et.text.toString().trim()
            if (hex.isEmpty()) hex = "#FF5733"
            if (!hex.startsWith("#")) hex = "#$hex"
            try {
                val c = Color.parseColor(hex)
                preview.setBackgroundColor(c)
                val r = Color.red(c)
                val g = Color.green(c)
                val b = Color.blue(c)
                showOutput(out, "HEX: $hex\nRGB: ($r, $g, $b)\nARGB: #${"%08X".format(c)}")
            } catch (_: Exception) {
                showOutput(out, "Invalid hex color")
            }
        })
        layout.addView(vSpace(activity, 8))
        layout.addView(out)
        dialog(activity, "Color Picker", layout)
    }
}
