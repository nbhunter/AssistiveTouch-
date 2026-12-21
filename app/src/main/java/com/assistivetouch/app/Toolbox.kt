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
 * Built-in toolbox: 16 self-contained tools for hacker / student /
 * developer / general use. Pure computation — no extra permissions.
 * v1.8.0 adds: share-to-tool input channel, most-used sorting, base
 * converter, regex tester, text utilities, stopwatch, SHA-512.
 */
object Toolbox {

    data class Tool(
        val id: String,
        val name: String,
        val emoji: String,
        val show: (Activity) -> Unit,
        /** iOS-style squircle glyph (white on colored tile). */
        val icon: Int = R.drawable.ic_tool_calc,
        /** Squircle background colour (iOS system palette). */
        val color: Int = 0xFF00ACC1.toInt(),
    )

    /** Tool ids whose input field accepts text shared from other apps. */
    val textCapable: Set<String> = setOf(
        "calc", "base64", "hash", "json", "url", "color", "timestamp",
        "text", "regex", "base",
    )

    /**
     * One-shot input handed over by the share sheet (ShareActivity →
     * MainActivity → tool). Consumed by the first tool that reads it.
     */
    @Volatile
    var pendingInput: String = ""

    val all: List<Tool> = listOf(
        Tool("calc", "Calculator", "🧮", ::showCalculator,
            R.drawable.ic_tool_calc, 0xFF34C759.toInt()),
        Tool("convert", "Unit Converter", "🔄", ::showUnitConverter,
            R.drawable.ic_tool_convert, 0xFF007AFF.toInt()),
        Tool("base64", "Base64", "🔐", ::showBase64,
            R.drawable.ic_tool_base64, 0xFF5856D6.toInt()),
        Tool("hash", "Hash Generator", "🔑", ::showHash,
            R.drawable.ic_tool_hash, 0xFFFF9500.toInt()),
        Tool("password", "Password Generator", "🛡️", ::showPassword,
            R.drawable.ic_tool_password, 0xFFFF3B30.toInt()),
        Tool("json", "JSON Formatter", "📋", ::showJson,
            R.drawable.ic_tool_json, 0xFFAF52DE.toInt()),
        Tool("url", "URL Codec", "🔗", ::showUrlCodec,
            R.drawable.ic_tool_url, 0xFF007AFF.toInt()),
        Tool("uuid", "UUID Generator", "🆔", ::showUuid,
            R.drawable.ic_tool_uuid, 0xFF5AC8FA.toInt()),
        Tool("timestamp", "Timestamp", "⏱️", ::showTimestamp,
            R.drawable.ic_tool_timestamp, 0xFF8E8E93.toInt()),
        Tool("percent", "Percentage", "💯", ::showPercentage,
            R.drawable.ic_tool_percent, 0xFFFF2D55.toInt()),
        Tool("random", "Random Number", "🎲", ::showRandom,
            R.drawable.ic_tool_random, 0xFFFF9F0A.toInt()),
        Tool("color", "Color Picker", "🎨", ::showColorPicker,
            R.drawable.ic_tool_color, 0xFFFF375F.toInt()),
        Tool("base", "Base Converter", "🔢", ::showBaseConverter,
            R.drawable.ic_tool_base, 0xFF00C7BE.toInt()),
        Tool("regex", "Regex Tester", "🔎", ::showRegexTester,
            R.drawable.ic_tool_regex, 0xFF32ADE6.toInt()),
        Tool("text", "Text Utilities", "📝", ::showTextUtilities,
            R.drawable.ic_tool_text, 0xFF007AFF.toInt()),
        Tool("stopwatch", "Stopwatch", "⏲️", ::showStopwatch,
            R.drawable.ic_tool_stopwatch, 0xFFFF3B30.toInt()),
    )

    /**
     * Tools for the grid: filter by query, then most-used first (usage
     * learned via [SettingsStore.recordToolUsage]; ties keep list order).
     */
    fun sortedFor(context: android.content.Context, query: String): List<Tool> {
        val q = query.trim()
        val filtered = if (q.isEmpty()) {
            all
        } else {
            all.filter {
                it.name.contains(q, ignoreCase = true) || it.id.contains(q, ignoreCase = true)
            }
        }
        val usage = try {
            SettingsStore(context).toolUsage()
        } catch (_: Throwable) {
            emptyMap()
        }
        return filtered.sortedWith(
            compareByDescending<Tool> { usage[it.id] ?: 0 }
                .thenBy { all.indexOf(it) },
        )
    }

    /** Consume the pending shared input (empty string when none). */
    fun takePendingInput(): String {
        val s = pendingInput
        pendingInput = ""
        return s
    }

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

    private fun dialog(activity: Activity, title: String, content: View): AlertDialog {
        val d = AlertDialog.Builder(activity)
            .setTitle(title)
            .setView(content)
            .setNegativeButton("Close", null)
            .show()
        // iOS-style tinted text buttons
        val accent = activity.getColor(R.color.ios_blue)
        d.getButton(AlertDialog.BUTTON_NEGATIVE)?.setTextColor(accent)
        d.getButton(AlertDialog.BUTTON_POSITIVE)?.setTextColor(accent)
        return d
    }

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

    /**
     * Real iPhone Calculator (iOS): black canvas, circular keys —
     * gray functions (AC/C, +/−, %), orange operators (÷ × − + =),
     * dark digits with a wide 0 key, right-aligned auto-shrinking
     * display and the active-operator inversion highlight.
     */
    private fun showCalculator(activity: Activity) {
        val initial = takePendingInput()

        // ---- state machine ------------------------------------------------
        var acc: Double? = null            // accumulator
        var pendingOp: Char? = null        // + − × ÷ waiting for operand
        var lastOp: Char? = null           // for = repeat
        var lastOperand = 0.0
        var entry = "0"                    // digits being typed
        var entering = false
        var evaluated = false

        fun fmt(v: Double): String {
            if (v.isNaN() || v.isInfinite()) return "Error"
            if (v == Math.floor(v) && Math.abs(v) < 1e15) return v.toLong().toString()
            var s = String.format(Locale.US, "%.9f", v).trimEnd('0').trimEnd('.')
            if (s.length > 15) s = String.format(Locale.US, "%.8g", v)
            return s
        }

        fun current(): Double =
            if (entering) entry.toDoubleOrNull() ?: 0.0 else acc ?: 0.0

        fun apply(a: Double, op: Char, b: Double): Double = when (op) {
            '+' -> a + b
            '−' -> a - b
            '×' -> a * b
            '÷' -> a / b
            else -> b
        }

        // ---- views ---------------------------------------------------------
        val display = TextView(activity).apply {
            textSize = 52f
            typeface = android.graphics.Typeface.DEFAULT
            setTextColor(Color.WHITE)
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
            setPadding(dp(activity, 20), dp(activity, 16), dp(activity, 20), dp(activity, 8))
            text = "0"
            maxLines = 1
        }

        // forward declaration so listeners can flip highlight state
        var opButtons = listOf<Pair<Char, TextView>>()
        var clearBtn: TextView? = null

        fun render() {
            val shown = if (entering) entry else (acc?.let { fmt(it) } ?: "0")
            display.text = shown
            display.textSize = when {
                shown.length <= 9 -> 52f
                shown.length <= 12 -> 40f
                else -> 30f
            }
            clearBtn?.text = if (entering || entry != "0") "C" else "AC"
            for ((op, btn) in opButtons) {
                // iOS keeps the operator inverted while the next operand is typed
                val active = pendingOp == op && !evaluated
                val bg = btn.background.mutate() as android.graphics.drawable.GradientDrawable
                if (active) {
                    bg.setColor(Color.WHITE)
                    btn.setTextColor(Color.parseColor("#FF9F0A"))
                } else {
                    bg.setColor(Color.parseColor("#FF9F0A"))
                    btn.setTextColor(Color.WHITE)
                }
            }
        }

        fun keySize() = dp(activity, 58)
        fun gap() = dp(activity, 10)

        fun digitKey(label: String, wide: Boolean = false): TextView =
            TextView(activity).apply {
                text = label
                textSize = if (wide) 26f else 26f
                typeface = android.graphics.Typeface.DEFAULT
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
                background = android.graphics.drawable.GradientDrawable().apply {
                    setColor(Color.parseColor("#333333"))
                    cornerRadius = 999f * activity.resources.displayMetrics.density
                }
                val size = keySize()
                layoutParams = LinearLayout.LayoutParams(
                    if (wide) size * 2 + gap() else size, size,
                ).apply { marginEnd = gap() }
                isClickable = true
                setOnClickListener {
                    if (evaluated) {
                        acc = null; pendingOp = null; lastOp = null
                        evaluated = false
                        entry = "0"; entering = false
                    }
                    if (label == ".") {
                        if (!entering) { entry = "0."; entering = true }
                        else if (!entry.contains(".")) entry += "."
                    } else {
                        if (!entering) { entry = if (label == "0") "0" else label; entering = true }
                        else if (entry == "0") entry = label
                        else if (entry.replace("-", "").replace(".", "").length < 12) entry += label
                    }
                    render()
                }
            }

        fun functionKey(label: String): TextView =
            TextView(activity).apply {
                text = label
                textSize = 22f
                typeface = android.graphics.Typeface.DEFAULT_BOLD
                setTextColor(Color.BLACK)
                gravity = Gravity.CENTER
                background = android.graphics.drawable.GradientDrawable().apply {
                    setColor(Color.parseColor("#A5A5A5"))
                    cornerRadius = 999f * activity.resources.displayMetrics.density
                }
                layoutParams = LinearLayout.LayoutParams(keySize(), keySize()).apply { marginEnd = gap() }
                isClickable = true
                setOnClickListener {
                    when (label) {
                        "AC", "C" -> {
                            if (label == "C" && entering) {
                                entry = "0"; entering = false
                            } else {
                                acc = null; pendingOp = null; lastOp = null
                                entry = "0"; entering = false; evaluated = false
                            }
                        }
                        "+/−" -> {
                            if (entering) {
                                entry = if (entry.startsWith("-")) entry.drop(1) else "-$entry"
                            } else {
                                val v = -(acc ?: 0.0); acc = v; evaluated = false
                            }
                        }
                        "%" -> {
                            if (entering) {
                                entry = fmt((entry.toDoubleOrNull() ?: 0.0) / 100.0)
                                entering = false; acc = entry.toDoubleOrNull() ?: 0.0
                            } else {
                                acc = (acc ?: 0.0) / 100.0; evaluated = false
                            }
                        }
                    }
                    render()
                }
            }.also { if (label == "AC" || label == "C") clearBtn = it }

        fun opKey(op: Char): TextView =
            TextView(activity).apply {
                text = op.toString()
                textSize = 32f
                typeface = android.graphics.Typeface.DEFAULT
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
                background = android.graphics.drawable.GradientDrawable().apply {
                    setColor(Color.parseColor("#FF9F0A"))
                    cornerRadius = 999f * activity.resources.displayMetrics.density
                }
                layoutParams = LinearLayout.LayoutParams(keySize(), keySize())
                isClickable = true
                setOnClickListener {
                    evaluated = false
                    if (entering) {
                        val v = current()
                        acc = if (acc == null || pendingOp == null) v
                        else apply(acc!!, pendingOp!!, v)
                        entering = false
                    } else if (acc == null) {
                        acc = 0.0
                    }
                    pendingOp = op
                    render()
                }
            }

        fun equalsKey(): TextView =
            TextView(activity).apply {
                text = "="
                textSize = 32f
                typeface = android.graphics.Typeface.DEFAULT_BOLD
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
                background = android.graphics.drawable.GradientDrawable().apply {
                    setColor(Color.parseColor("#FF9F0A"))
                    cornerRadius = 999f * activity.resources.displayMetrics.density
                }
                layoutParams = LinearLayout.LayoutParams(keySize(), keySize())
                isClickable = true
                setOnClickListener {
                    val rhs = when {
                        entering -> current()
                        pendingOp != null && acc != null -> acc!!
                        lastOp != null -> lastOperand
                        else -> return@setOnClickListener
                    }
                    val op = pendingOp ?: lastOp ?: return@setOnClickListener
                    val a = acc ?: current()
                    val result = apply(a, op, rhs)
                    lastOp = op; lastOperand = rhs
                    acc = result
                    pendingOp = null
                    entering = false
                    evaluated = true
                    render()
                }
            }

        // ---- layout --------------------------------------------------------
        val root = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.BLACK)
            setPadding(dp(activity, 10), dp(activity, 4), dp(activity, 10), dp(activity, 14))
        }
        root.addView(display)

        fun row(vararg views: View) {
            val r = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, gap() / 2, 0, gap() / 2)
            }
            for (v in views) r.addView(v)
            root.addView(r)
        }

        val ac = functionKey("AC")
        val pm = functionKey("+/−")
        val pct = functionKey("%")
        val div = opKey('÷')
        opButtons = listOf('÷' to div, '×' to opKey('×'), '−' to opKey('−'), '+' to opKey('+'))
        // opKey('×') etc. created above — wire them into rows below

        row(ac, pm, pct, div)
        row(digitKey("7"), digitKey("8"), digitKey("9"), opButtons[1].second)
        row(digitKey("4"), digitKey("5"), digitKey("6"), opButtons[2].second)
        row(digitKey("1"), digitKey("2"), digitKey("3"), opButtons[3].second)

        val bottom = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, gap() / 2, 0, 0)
        }
        bottom.addView(digitKey("0", wide = true))
        bottom.addView(digitKey("."))
        bottom.addView(equalsKey())
        root.addView(bottom)

        // ---- shared-text prefill: evaluate expression, show result --------
        if (initial.isNotBlank()) {
            try {
                val v = ExprEvaluator(tokenize(initial)).evaluate()
                acc = v
                display.text = fmt(v)
            } catch (_: Exception) {
                // non-mathematical shared text — start fresh
            }
        }

        val alert = AlertDialog.Builder(activity)
            .setView(root)
            .setNegativeButton("Close", null)
            .show()
        alert.getButton(AlertDialog.BUTTON_NEGATIVE)?.setTextColor(Color.parseColor("#8E8E93"))
        // widen so the four circular keys keep their 1:1 aspect
        alert.window?.setLayout(
            (activity.resources.displayMetrics.widthPixels * 0.92).toInt(),
            android.view.ViewGroup.LayoutParams.WRAP_CONTENT,
        )
        render()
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
        val initial = takePendingInput()
        val layout = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(activity, 20), dp(activity, 8), dp(activity, 20), dp(activity, 8))
        }
        val et = input(activity, "Text to encode / decode", multiline = true)
        if (initial.isNotBlank()) et.setText(initial)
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
        val initial = takePendingInput()
        val layout = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(activity, 20), dp(activity, 8), dp(activity, 20), dp(activity, 8))
        }
        val et = input(activity, "Text to hash")
        if (initial.isNotBlank()) et.setText(initial)
        val out = output(activity)
        layout.addView(et)
        layout.addView(vSpace(activity, 8))
        fun hashRow(algos: List<String>): LinearLayout {
            val row = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
            for (algo in algos) {
                row.addView(button(activity, algo) {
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
                row.addView(vSpace(activity, 6))
            }
            return row
        }
        layout.addView(hashRow(listOf("MD5", "SHA-1")))
        layout.addView(vSpace(activity, 6))
        layout.addView(hashRow(listOf("SHA-256", "SHA-512")))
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
        val initial = takePendingInput()
        val layout = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(activity, 20), dp(activity, 8), dp(activity, 20), dp(activity, 8))
        }
        val et = input(activity, "Paste JSON here", multiline = true)
        if (initial.isNotBlank()) et.setText(initial)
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
        val initial = takePendingInput()
        val layout = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(activity, 20), dp(activity, 8), dp(activity, 20), dp(activity, 8))
        }
        val et = input(activity, "URL or encoded string", multiline = true)
        if (initial.isNotBlank()) et.setText(initial)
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
        val initial = takePendingInput()
        val layout = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(activity, 20), dp(activity, 8), dp(activity, 20), dp(activity, 8))
        }
        val et = input(activity, "Epoch ms or date (yyyy-MM-dd HH:mm:ss)")
        if (initial.isNotBlank()) et.setText(initial)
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
        val initial = takePendingInput()
        val layout = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(activity, 20), dp(activity, 8), dp(activity, 20), dp(activity, 8))
        }
        val et = input(activity, "Hex color (e.g. #FF5733 or FF5733)")
        if (initial.isNotBlank()) et.setText(initial.trim())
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

    // ------------------------------------------------------------ 13. Base Converter

    private fun showBaseConverter(activity: Activity) {
        val initial = takePendingInput()
        val layout = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(activity, 20), dp(activity, 8), dp(activity, 20), dp(activity, 8))
        }
        val et = input(activity, "Number — dec, 0x… hex or 0b… binary")
        if (initial.isNotBlank()) et.setText(initial.trim())
        val out = output(activity)
        layout.addView(et)
        layout.addView(vSpace(activity, 8))
        layout.addView(button(activity, "Convert") {
            val s = et.text.toString().trim()
            if (s.isEmpty()) return@button
            try {
                val v = when {
                    s.startsWith("0x", ignoreCase = true) -> s.substring(2).toLong(16)
                    s.startsWith("0b", ignoreCase = true) -> s.substring(2).toLong(2)
                    else -> s.toLong()
                }
                showOutput(
                    out,
                    "DEC: $v\nHEX: 0x${v.toString(16).uppercase()}\nOCT: 0o${v.toString(8)}\nBIN: 0b${v.toString(2)}",
                )
            } catch (_: Exception) {
                showOutput(out, "Invalid number")
            }
        })
        layout.addView(vSpace(activity, 8))
        layout.addView(out)
        dialog(activity, "Base Converter", layout)
    }

    // ------------------------------------------------------------ 14. Regex Tester

    private fun showRegexTester(activity: Activity) {
        val initial = takePendingInput()
        val layout = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(activity, 20), dp(activity, 8), dp(activity, 20), dp(activity, 8))
        }
        val patternEt = input(activity, "Pattern, e.g. \\d{3}-\\d{4}")
        val sampleEt = input(activity, "Sample text to test", multiline = true)
        if (initial.isNotBlank()) sampleEt.setText(initial)
        val out = output(activity)
        layout.addView(label(activity, "Pattern"))
        layout.addView(patternEt)
        layout.addView(vSpace(activity, 6))
        layout.addView(label(activity, "Sample"))
        layout.addView(sampleEt)
        layout.addView(vSpace(activity, 8))
        layout.addView(button(activity, "Test") {
            val pattern = patternEt.text.toString()
            val sample = sampleEt.text.toString()
            if (pattern.isEmpty() || sample.isEmpty()) {
                showOutput(out, "Enter a pattern and sample text")
                return@button
            }
            try {
                val regex = Regex(pattern)
                val matches = regex.findAll(sample).map { it.value }.toList()
                showOutput(
                    out,
                    if (matches.isEmpty()) "No matches"
                    else "${matches.size} match(es):\n" + matches.distinct().joinToString("\n"),
                )
            } catch (e: Exception) {
                showOutput(out, "Invalid pattern: ${e.message}")
            }
        })
        layout.addView(vSpace(activity, 8))
        layout.addView(out)
        dialog(activity, "Regex Tester", layout)
    }

    // ------------------------------------------------------------ 15. Text Utilities

    private fun showTextUtilities(activity: Activity) {
        val initial = takePendingInput()
        val layout = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(activity, 20), dp(activity, 8), dp(activity, 20), dp(activity, 8))
        }
        val et = input(activity, "Text to analyze", multiline = true)
        if (initial.isNotBlank()) et.setText(initial)
        val out = output(activity)

        fun stats(): String {
            val t = et.text.toString()
            val words = t.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.size
            return "Words $words · Chars ${t.length} · Lines ${t.count { it == '\n' } + 1}"
        }

        fun showTransform(transform: (String) -> String) {
            val t = et.text.toString()
            if (t.isEmpty()) return
            showOutput(out, stats() + "\n----\n" + transform(t))
        }

        layout.addView(et)
        layout.addView(vSpace(activity, 8))
        val row1 = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
        row1.addView(button(activity, "UPPER") { showTransform { it.uppercase() } })
        row1.addView(vSpace(activity, 6))
        row1.addView(button(activity, "lower") { showTransform { it.lowercase() } })
        layout.addView(row1)
        layout.addView(vSpace(activity, 6))
        val row2 = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
        row2.addView(button(activity, "Title") {
            showTransform { t ->
                t.split(Regex("(?<=\\S)(?=\\s)|(?<=\\s)(?=\\S)")).joinToString("") { w ->
                    if (w.isNotBlank() && w.first().isLetter()) w.replaceFirstChar { it.uppercaseChar() } else w
                }
            }
        })
        row2.addView(vSpace(activity, 6))
        row2.addView(button(activity, "Trim") { showTransform { it.trim() } })
        layout.addView(row2)
        layout.addView(vSpace(activity, 8))
        layout.addView(out)
        dialog(activity, "Text Utilities", layout)
    }

    // ------------------------------------------------------------ 16. Stopwatch

    private fun showStopwatch(activity: Activity) {
        val layout = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(activity, 20), dp(activity, 8), dp(activity, 20), dp(activity, 8))
            gravity = Gravity.CENTER_HORIZONTAL
        }
        val timeView = TextView(activity).apply {
            text = "00:00.00"
            textSize = 40f
            typeface = android.graphics.Typeface.MONOSPACE
            setTextColor(Color.parseColor("#00ACC1"))
            gravity = Gravity.CENTER
            setPadding(0, dp(activity, 12), 0, dp(activity, 12))
        }
        val lapsView = TextView(activity).apply {
            textSize = 13f
            setTextColor(Color.parseColor("#666666"))
            visibility = View.GONE
        }
        layout.addView(timeView)
        layout.addView(lapsView)

        var running = false
        var startedAt = 0L
        var elapsed = 0L
        var lapCount = 0
        val handler = android.os.Handler(android.os.Looper.getMainLooper())

        fun format(ms: Long): String {
            val cs = (ms % 1000) / 10
            val s = (ms / 1000) % 60
            val m = (ms / 60000) % 60
            return "%02d:%02d.%02d".format(m, s, cs)
        }

        val tick = object : Runnable {
            override fun run() {
                if (running) {
                    timeView.text = format(elapsed + (System.currentTimeMillis() - startedAt))
                    handler.postDelayed(this, 50)
                }
            }
        }

        var startBtn: TextView? = null
        startBtn = button(activity, "Start") {
            if (!running) {
                running = true
                startedAt = System.currentTimeMillis()
                startBtn?.text = "Pause"
                handler.post(tick)
            } else {
                running = false
                elapsed += System.currentTimeMillis() - startedAt
                timeView.text = format(elapsed)
                startBtn?.text = "Start"
            }
        }
        val startBtnRef = startBtn
        val resetBtn = button(activity, "Reset") {
            running = false
            elapsed = 0L
            lapCount = 0
            timeView.text = "00:00.00"
            lapsView.visibility = View.GONE
            lapsView.text = ""
            startBtnRef?.text = "Start"
            handler.removeCallbacks(tick)
        }
        val lapBtn = button(activity, "Lap") {
            val now = if (running) elapsed + (System.currentTimeMillis() - startedAt) else elapsed
            if (now == 0L) return@button
            lapCount++
            lapsView.visibility = View.VISIBLE
            lapsView.append("Lap $lapCount  ${format(now)}\n")
        }

        val btnRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        btnRow.addView(startBtnRef)
        btnRow.addView(vSpace(activity, 8))
        btnRow.addView(lapBtn)
        btnRow.addView(vSpace(activity, 8))
        btnRow.addView(resetBtn)
        layout.addView(btnRow)

        val dlg = dialog(activity, "Stopwatch", layout)
        dlg.setOnDismissListener {
            running = false
            handler.removeCallbacks(tick)
        }
    }
}
