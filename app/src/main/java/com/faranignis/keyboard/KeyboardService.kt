package com.faranignis.keyboard

import android.content.res.Configuration
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.inputmethodservice.InputMethodService
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.*
import android.widget.*

class KeyboardService : InputMethodService() {
    private var dark = false
    private var shift = 0 // 0 mati, 1 sekali, 2 caps lock
    private var mode = "abc"
    private var lastSpace = 0L
    private var lastShift = 0L
    private var rep: Runnable? = null
    private val h = Handler(Looper.getMainLooper())
    private lateinit var root: LinearLayout
    private lateinit var bar: LinearLayout
    private val dict = "saya aku kamu kita yang dan untuk dengan tidak sudah belum bisa makan terima kasih selamat pagi malam hello the and that have with this".split(" ")
    private val emoji = "😀😃😄😁😆😅😂🤣😊😇🙂😉😍🥰😘😋😎🤩🥳😏😒😞😔😢😭😤😡🤯😱🤔🤗😴🙄👍👎👏🙌🙏💪👋✌️👌🐶🐱🦊🐻🐼🦁🐸🦄🍎🍔🍕🍜🍩☕⚽🎮🚗✈️💡📱❤️💔💯✨⭐🔥🎉✅❌"

    private val txt get() = if (dark) Color.WHITE else Color.BLACK
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun glass(c: Int, r: Int) = GradientDrawable().apply {
        setColor(c); cornerRadius = r.toFloat()
        setStroke(dp(1), Color.argb(if (dark) 40 else 160, 255, 255, 255))
    }

    override fun onCreateInputView(): View {
        dark = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(4), dp(4), dp(4), dp(10)) }
        bar = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        try { // blur latar (Android 12+), bila perangkat mendukung
            if (Build.VERSION.SDK_INT >= 31) window.window?.let { w ->
                w.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                val lp = w.attributes; lp.blurBehindRadius = 60; w.attributes = lp
                w.setBackgroundBlurRadius(60)
            }
        } catch (e: Throwable) {}
        build()
        return root
    }

    override fun onStartInputView(info: android.view.inputmethod.EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        if (::root.isInitialized) { shift = 1; mode = "abc"; build() }
    }
    override fun onUpdateSelection(a: Int, b: Int, c: Int, d: Int, e: Int, f: Int) {
        super.onUpdateSelection(a, b, c, d, e, f)
        if (::bar.isInitialized) refreshBar()
    }

    private fun build() {
        root.removeAllViews()
        root.background = glass(if (dark) Color.argb(110, 30, 32, 42) else Color.argb(110, 255, 255, 255), dp(26))
        root.addView(bar); refreshBar()
        when (mode) { "abc" -> letters(); "emoji" -> emojis(); else -> symbols() }
    }

    private fun row() = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }

    private fun refreshBar() {
        bar.removeAllViews()
        val before = currentInputConnection?.getTextBeforeCursor(24, 0)?.toString() ?: ""
        val w = before.takeLastWhile { it.isLetter() }
        val s = if (w.isEmpty()) listOf("Saya", "Halo", "Terima kasih")
        else dict.filter { it.startsWith(w.lowercase()) && it != w.lowercase() }.take(3).ifEmpty { listOf(w) }
        s.forEach { x ->
            bar.addView(TextView(this).apply {
                text = x; gravity = Gravity.CENTER; setTextColor(txt); textSize = 16f
                setPadding(0, dp(10), 0, dp(10))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                setOnClickListener { if (w.isNotEmpty()) currentInputConnection?.deleteSurroundingText(w.length, 0); type("$x ") }
            })
        }
        bar.addView(TextView(this).apply {
            text = "◐"; textSize = 20f; setTextColor(txt); setPadding(dp(14), 0, dp(14), 0)
            setOnClickListener { dark = !dark; build() }
        })
    }

    private fun key(label: String, w: Float = 1f, fn: Boolean = false, act: Boolean = false, repeat: Boolean = false, onTap: () -> Unit): TextView {
        val bg = when {
            act -> Color.WHITE
            fn -> if (dark) Color.argb(140, 70, 74, 88) else Color.argb(140, 170, 176, 190)
            else -> if (dark) Color.argb(130, 125, 129, 142) else Color.argb(230, 255, 255, 255)
        }
        return TextView(this).apply {
            text = label; gravity = Gravity.CENTER; textSize = if (fn) 15f else 22f
            setTextColor(if (act) Color.BLACK else txt); background = glass(bg, dp(10))
            layoutParams = LinearLayout.LayoutParams(0, dp(46), w).apply { setMargins(dp(3), dp(4), dp(3), dp(4)) }
            setOnTouchListener { v, e ->
                when (e.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        v.animate().scaleX(.93f).scaleY(.93f).setDuration(80).start()
                        v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        if (repeat) {
                            onTap()
                            val r = object : Runnable { override fun run() { onTap(); h.postDelayed(this, 55) } }
                            rep = r; h.postDelayed(r, 420)
                        }
                    }
                    MotionEvent.ACTION_UP -> {
                        v.animate().scaleX(1f).scaleY(1f).setDuration(120).start()
                        rep?.let { h.removeCallbacks(it) }
                        if (!repeat) onTap()
                    }
                    MotionEvent.ACTION_CANCEL -> {
                        v.animate().scaleX(1f).scaleY(1f).setDuration(120).start()
                        rep?.let { h.removeCallbacks(it) }
                    }
                }
                true
            }
        }
    }

    private fun type(s: String) {
        currentInputConnection?.commitText(s, 1)
        if (shift == 1 && mode == "abc") { shift = 0; build() }
        if (shift == 0 && s.endsWith(". ")) { shift = 1; build() }
    }
    private fun del() { sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL) }

    private fun bottom(left: String, leftMode: String): LinearLayout = row().apply {
        addView(key(left, 1.4f, true) { mode = leftMode; build() })
        addView(key("🌐", 1f, true) { try { switchToNextInputMethod(false) } catch (e: Throwable) {} })
        addView(key("🙂", 1f, true) { mode = "emoji"; build() })
        addView(key("Indonesia", 4.2f) {
            val now = System.currentTimeMillis()
            val b = currentInputConnection?.getTextBeforeCursor(2, 0)?.toString() ?: ""
            if (now - lastSpace < 400 && b.length == 2 && b[1] == ' ' && b[0].isLetterOrDigit()) {
                currentInputConnection?.deleteSurroundingText(1, 0); type(". ")
            } else type(" ")
            lastSpace = now
        })
        addView(key("return", 1.6f, true) { if (!sendDefaultEditorAction(true)) type("\n") })
    }

    private fun letters() {
        listOf("qwertyuiop", "asdfghjkl", "zxcvbnm").forEachIndexed { i, rw ->
            val r = row()
            if (i == 1) r.setPadding(dp(14), 0, dp(14), 0)
            if (i == 2) r.addView(key(if (shift == 2) "⇪" else "⇧", 1.4f, true, shift > 0) {
                val now = System.currentTimeMillis()
                shift = if (shift == 1 && now - lastShift < 350) 2 else if (shift > 0) 0 else 1
                lastShift = now; build()
            })
            rw.forEach { ch -> r.addView(key(if (shift > 0) ch.uppercase() else ch.toString()) { type(if (shift > 0) ch.uppercase() else ch.toString()) }) }
            if (i == 2) r.addView(key("⌫", 1.4f, true, repeat = true) { del() })
            root.addView(r)
        }
        root.addView(bottom("123", "num"))
    }

    private fun symbols() {
        val rows = if (mode == "num") listOf("1234567890", "-/:;()$&@\"", ".,?!'") else listOf("[]{}#%^*+=", "_\\|~<>€£¥•", ".,?!'")
        rows.forEachIndexed { i, rw ->
            val r = row()
            if (i == 2) r.addView(key(if (mode == "num") "#+=" else "123", 1.4f, true) { mode = if (mode == "num") "sym" else "num"; build() })
            rw.forEach { ch -> r.addView(key(ch.toString()) { type(ch.toString()) }) }
            if (i == 2) r.addView(key("⌫", 1.4f, true, repeat = true) { del() })
            root.addView(r)
        }
        root.addView(bottom("ABC", "abc"))
    }

    private fun emojis() {
        val sv = ScrollView(this)
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val list = emoji.codePoints().toArray().let { cps ->
            // gabungkan variation selector / ZWJ ke emoji sebelumnya
            val out = mutableListOf<String>()
            for (cp in cps) { val s = String(Character.toChars(cp)); if ((cp == 0xFE0F || cp == 0x200D) && out.isNotEmpty()) out[out.size - 1] += s else out.add(s) }
            out
        }
        list.chunked(8).forEach { chunk ->
            val r = row()
            chunk.forEach { e -> r.addView(TextView(this).apply {
                text = e; textSize = 26f; gravity = Gravity.CENTER; setPadding(0, dp(8), 0, dp(8))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                setOnClickListener { type(e) }
            }) }
            col.addView(r)
        }
        sv.addView(col)
        root.addView(sv, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(190)))
        root.addView(row().apply {
            addView(key("ABC", 1.5f, true) { mode = "abc"; build() })
            addView(key("", 5f, true) {})
            addView(key("⌫", 1.5f, true, repeat = true) { del() })
        })
    }
}
