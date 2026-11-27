package com.faranignis.keyboard

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import android.widget.*

class SetupActivity : Activity() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val prefs = getSharedPreferences("kb", Context.MODE_PRIVATE)
        val d = resources.displayMetrics.density
        fun dp(v: Int) = (v * d).toInt()
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(32), dp(20), dp(20)) }

        col.addView(TextView(this).apply { text = "Liquid Keyboard"; textSize = 26f })
        col.addView(Button(this).apply {
            text = "1. Aktifkan keyboard"
            setOnClickListener { startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)) }
        })
        col.addView(Button(this).apply {
            text = "2. Pilih keyboard"
            setOnClickListener { (getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager).showInputMethodPicker() }
        })

        val label = TextView(this).apply { textSize = 16f; setPadding(0, dp(24), 0, 0) }
        fun hp() = prefs.getInt("h", 50).coerceIn(38, 68)
        label.text = "Tinggi tombol: ${hp()}"
        col.addView(label)
        col.addView(SeekBar(this).apply {
            max = 30; progress = hp() - 38
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, u: Boolean) {
                    label.text = "Tinggi tombol: ${p + 38}"
                    if (u) prefs.edit().putInt("h", p + 38).apply()
                }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        })
        col.addView(EditText(this).apply { hint = "Coba ketik di sini"; setPadding(0, dp(24), 0, dp(12)) })

        setContentView(ScrollView(this).apply { addView(col) })
    }
}
