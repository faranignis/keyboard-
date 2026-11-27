package com.faranignis.keyboard

import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.inputmethodservice.InputMethodService
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.view.*
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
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
    private val dict = "saya aku kamu kita yang dan untuk dengan tidak sudah belum bisa makan terima kasih selamat pagi malam hello the and that have with this you youtube".split(" ")
    private val emoji = "😀😃😄😁😆😅😂🤣😊😇🙂😉😍🥰😘😋😎🤩🥳😏😒😞😔😢😭😤😡🤯😱🤔🤗😴🙄👍👎👏🙌🙏💪👋✌️👌🐶🐱🦊🐻🐼🦁🐸🦄🍎🍔🍕🍜🍩☕⚽🎮🚗✈️💡📱❤️💔💯✨⭐🔥🎉✅❌"

    private val prefs by lazy { getSharedPreferences("kb", Context.MODE_PRIVATE) }
    private val keyH get() = prefs.getInt("h", 50).coerceIn(38, 68)
    private val txt get() = if (dark) Color.WHITE else Color.BLACK
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun isDark(): Boolean = when (prefs.getInt("theme", 0)) {
        1 -> false
        2 -> true
        else -> (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
    }

    private fun pill(c: Int, r: Int = 9) = GradientDrawable().apply { setColor(c); cornerRadius = dp(r).toFloat() }

    /** Blur hanya pada latar panel keyboard (bukan layar aplikasi di belakangnya). */
    private fun applyWindow() {
        val w = window?.window ?: return
        try {
            w.clearFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
            val blur = Build.VERSION.SDK_INT >= 31 &&
                (try { (getSystemService(Context.WINDOW_SERVICE) as WindowManager).isCrossWindowBlurEnabled } catch (e: Throwable) { false })
            val r = dp(24).toFloat()
            val bg = GradientDrawable().apply {
                setColor(
                    if (dark) Color.argb(if (blur) 150 else 240, 26, 26, 30)
                    else Color.argb(if (blur) 165 else 244, 244, 244, 248)
                )
                cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
            }
            w.setFormat(PixelFormat.TRANSLUCENT)
            w.setBackgroundDrawable(bg)
            if (Build.VERSION.SDK_INT >= 31) w.setBackgroundBlurRadius(if (blur) 90 else 0)
        } catch (e: Throwable) {}
    }

    override fun onCreateInputView(): View {
        root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(3), dp(2), dp(3), dp(6)) }
        bar = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        build()
        return root
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        if (::root.isInitialized) { shift = 1; mode = "abc"; build() }
    }

    override fun onUpdateSelection(a: Int, b: Int, c: Int, d: Int, e: Int, f: Int) {
        super.onUpdateSelection(a, b, c, d, e, f)
        if (::bar.isInitialized) refreshBar()
    }

    private fun build() {
        dark = isDark()
        applyWindow()
        root.removeAllViews()
        root.addView(bar, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(46)))
        refreshBar()
        when (mode) { "abc" -> letters(); "emoji" -> emojis(); "menu" -> menu(); else -> symbols() }
    }

    private fun row() = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
    private fun spacer(w: Float) = View(this).apply { layoutParams = LinearLayout.LayoutParams(0, 1, w) }

    private fun divider() = View(this).apply {
        setBackgroundColor(if (dark) Color.argb(60, 255, 255, 255) else Color.argb(50, 0, 0, 0))
        layoutParams = LinearLayout.LayoutParams(dp(1), dp(22))
    }

    private fun refreshBar() {
        bar.removeAllViews()
        val before = currentInputConnection?.getTextBeforeCursor(24, 0)?.toString() ?: ""
        val w = before.takeLastWhile { it.isLetter() }
        // pasangan (teks tampil, teks yang dimasukkan)
        val s: List<Pair<String, String>> =
            if (w.isEmpty()) listOf("Saya", "Halo", "Terima kasih").map { it to it }
            else listOf("“$w”" to w) + dict.filter { it.startsWith(w.lowercase()) && it != w.lowercase() }.take(2).map { it to it }
        for (i in 0 until 3) {
            if (i > 0) bar.addView(divider())
            val p = s.getOrNull(i)
            bar.addView(TextView(this).apply {
                text = p?.first ?: ""; gravity = Gravity.CENTER; setTextColor(txt); textSize = 17f
                maxLines = 1
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
                if (p != null) setOnClickListener {
                    if (w.isNotEmpty()) currentInputConnection?.deleteSurroundingText(w.length, 0)
                    type(p.second + " ")
                }
            })
        }
        bar.addView(divider())
        bar.addView(TextView(this).apply {
            text = "≡A"; textSize = 19f; gravity = Gravity.CENTER; setTextColor(txt)
            layoutParams = LinearLayout.LayoutParams(dp(62), ViewGroup.LayoutParams.MATCH_PARENT)
            setOnClickListener { mode = if (mode == "menu") "abc" else "menu"; build() }
        })
    }

    private fun key(
        label: String = "", icon: Int = 0, w: Float = 1f, fn: Boolean = false, act: Boolean = false,
        repeat: Boolean = false, extra: ((FrameLayout) -> Unit)? = null, onTap: () -> Unit
    ): FrameLayout {
        val bg = when {
            act -> Color.WHITE
            fn -> if (dark) Color.argb(150, 78, 78, 84) else Color.argb(150, 172, 178, 192)
            else -> if (dark) Color.argb(125, 118, 118, 124) else Color.argb(235, 255, 255, 255)
        }
        val fg = if (act) Color.BLACK else txt
        return FrameLayout(this).apply {
            background = pill(bg)
            layoutParams = LinearLayout.LayoutParams(0, dp(keyH), w).apply { setMargins(dp(3), dp(4), dp(3), dp(4)) }
            if (icon != 0) addView(ImageView(context).apply {
                setImageResource(icon); setColorFilter(fg)
                layoutParams = FrameLayout.LayoutParams(dp(24), dp(24), Gravity.CENTER)
            }) else addView(TextView(context).apply {
                text = label; gravity = Gravity.CENTER; setTextColor(fg)
                textSize = if (fn) 17f else 24f
                layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            })
            extra?.invoke(this)
            setOnTouchListener { v, e ->
                when (e.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        v.animate().scaleX(.94f).scaleY(.94f).setDuration(70).start()
                        v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        if (repeat) {
                            onTap()
                            val r = object : Runnable { override fun run() { onTap(); h.postDelayed(this, 55) } }
                            rep = r; h.postDelayed(r, 420)
                        }
                    }
                    MotionEvent.ACTION_UP -> {
                        v.animate().scaleX(1f).scaleY(1f).setDuration(110).start()
                        rep?.let { h.removeCallbacks(it) }
                        if (!repeat) onTap()
                    }
                    MotionEvent.ACTION_CANCEL -> {
                        v.animate().scaleX(1f).scaleY(1f).setDuration(110).start()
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

    private fun voice() {
        try {
            if (Build.VERSION.SDK_INT >= 28) {
                val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
                for (ime in imm.enabledInputMethodList) for (i in 0 until ime.subtypeCount) {
                    if (ime.getSubtypeAt(i).mode == "voice") { switchInputMethod(ime.id, ime.getSubtypeAt(i)); return }
                }
            }
            Toast.makeText(this, "Tidak ada keyboard suara aktif (mis. Gboard)", Toast.LENGTH_SHORT).show()
        } catch (e: Throwable) {}
    }

    private fun iconBtn(icon: Int, onTap: () -> Unit) = ImageView(this).apply {
        setImageResource(icon); setColorFilter(txt)
        setPadding(dp(16), dp(10), dp(16), dp(10))
        layoutParams = LinearLayout.LayoutParams(dp(64), dp(44))
        setOnClickListener { performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP); onTap() }
    }

    /** Baris bawah: [123][emoji][ spasi ][return]  lalu  [globe] ... [mic]. */
    private fun bottom(left: String, leftMode: String) {
        root.addView(row().apply {
            addView(key(left, w = 1.4f, fn = true) { mode = leftMode; build() })
            addView(key(icon = R.drawable.ic_emoji, w = 1.1f, fn = true) { mode = if (mode == "emoji") "abc" else "emoji"; build() })
            addView(key(w = 4.6f, extra = { f ->
                f.addView(TextView(this@KeyboardService).apply {
                    val sp = SpannableString("ID EN")
                    sp.setSpan(ForegroundColorSpan(Color.argb(110, Color.red(txt), Color.green(txt), Color.blue(txt))), 3, 5, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    text = sp; textSize = 11f; setTextColor(txt)
                    layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM or Gravity.END)
                        .apply { setMargins(0, 0, dp(10), dp(6)) }
                })
            }) {
                val now = System.currentTimeMillis()
                val b = currentInputConnection?.getTextBeforeCursor(2, 0)?.toString() ?: ""
                if (now - lastSpace < 400 && b.length == 2 && b[1] == ' ' && b[0].isLetterOrDigit()) {
                    currentInputConnection?.deleteSurroundingText(1, 0); type(". ")
                } else type(" ")
                lastSpace = now
            })
            addView(key(icon = R.drawable.ic_return, w = 2.1f, fn = true) { if (!sendDefaultEditorAction(true)) type("\n") })
        })
        root.addView(row().apply {
            addView(iconBtn(R.drawable.ic_globe) { try { switchToNextInputMethod(false) } catch (e: Throwable) {} })
            addView(spacer(1f))
            addView(iconBtn(R.drawable.ic_mic) { voice() })
        })
    }

    private fun letters() {
        listOf("qwertyuiop", "asdfghjkl", "zxcvbnm").forEachIndexed { i, rw ->
            val r = row()
            if (i == 1) r.addView(spacer(.5f))
            if (i == 2) {
                val toggle = {
                    val now = System.currentTimeMillis()
                    shift = if (shift == 1 && now - lastShift < 350) 2 else if (shift > 0) 0 else 1
                    lastShift = now; build()
                }
                if (shift == 2) r.addView(key("⇪", w = 1.5f, fn = true, act = true) { toggle() })
                else r.addView(key(icon = if (shift > 0) R.drawable.ic_shift_on else R.drawable.ic_shift, w = 1.5f, fn = true, act = shift > 0) { toggle() })
                r.addView(spacer(.25f))
            }
            rw.forEach { ch ->
                val t = if (shift > 0) ch.uppercase() else ch.toString()
                r.addView(key(t) { type(t) })
            }
            if (i == 1) r.addView(spacer(.5f))
            if (i == 2) { r.addView(spacer(.25f)); r.addView(key(icon = R.drawable.ic_backspace, w = 1.5f, fn = true, repeat = true) { del() }) }
            root.addView(r)
        }
        bottom("123", "num")
    }

    private fun symbols() {
        val rows = if (mode == "num") listOf("1234567890", "-/:;()$&@\"", ".,?!'") else listOf("[]{}#%^*+=", "_\\|~<>€£¥•", ".,?!'")
        rows.forEachIndexed { i, rw ->
            val r = row()
            if (i == 2) r.addView(key(if (mode == "num") "#+=" else "123", w = 1.5f, fn = true) { mode = if (mode == "num") "sym" else "num"; build() })
            rw.forEach { ch -> r.addView(key(ch.toString(), w = if (i == 2) 1.4f else 1f) { type(ch.toString()) }) }
            if (i == 2) r.addView(key(icon = R.drawable.ic_backspace, w = 1.5f, fn = true, repeat = true) { del() })
            root.addView(r)
        }
        bottom("ABC", "abc")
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
        root.addView(sv, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(keyH * 3 + 24)))
        bottom("ABC", "abc")
    }

    /** Panel pengaturan (ketuk "≡A"): tema dan tinggi keyboard. */
    private fun menu() {
        val pad = dp(16)
        root.addView(TextView(this).apply {
            text = "Pengaturan keyboard"; setTextColor(txt); textSize = 15f
            setPadding(pad, dp(10), pad, dp(2))
        })
        val names = listOf("Otomatis", "Terang", "Gelap")
        val t = prefs.getInt("theme", 0)
        root.addView(row().apply {
            addView(key("Tema: ${names[t]}", fn = true) { prefs.edit().putInt("theme", (t + 1) % 3).apply(); build() })
        })
        val label = TextView(this).apply {
            text = "Tinggi tombol: $keyH"; setTextColor(txt); textSize = 14f
            setPadding(pad, dp(6), pad, 0)
        }
        root.addView(label)
        root.addView(SeekBar(this).apply {
            max = 30; progress = keyH - 38
            setPadding(pad, dp(8), pad, dp(8))
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, u: Boolean) { label.text = "Tinggi tombol: ${p + 38}" }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {
                    prefs.edit().putInt("h", (s?.progress ?: 12) + 38).apply(); build()
                }
            })
        })
        root.addView(row().apply { "qwerty".forEach { addView(key(it.toString()) {}) } })
        root.addView(row().apply { addView(key("Selesai", fn = true) { mode = "abc"; build() }) })
    }
}
