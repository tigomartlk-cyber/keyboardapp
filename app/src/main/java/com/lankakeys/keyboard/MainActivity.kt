package com.lankakeys.keyboard

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.inputmethod.InputMethodManager
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.Switch
import android.widget.TextView
import android.text.InputType
import androidx.core.view.setPadding

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val preferences = getSharedPreferences("keyboard_preferences", Context.MODE_PRIVATE)

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24))
        }
        content.addView(TextView(this).apply {
            text = getString(R.string.app_name)
            textSize = 28f
        })
        content.addView(TextView(this).apply {
            text = "Keyboard settings"
            textSize = 16f
            setPadding(0, dp(8), 0, dp(18))
        })
        content.addView(Button(this).apply {
            text = "Enable keyboard"
            setOnClickListener { startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)) }
        })
        content.addView(Button(this).apply {
            text = "Choose keyboard"
            setOnClickListener {
                (getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager)
                    .showInputMethodPicker()
            }
        })

        content.addView(label("Try the keyboard"))
        val testField = EditText(this).apply {
            hint = "Type amma, ayya, or kohomada"
            minLines = 2
            maxLines = 4
            gravity = Gravity.TOP or Gravity.START
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            setPadding(dp(12))
            setBackground(GradientDrawable().apply {
                setColor(Color.WHITE)
                setStroke(dp(1), Color.rgb(174, 193, 184))
                cornerRadius = dp(6).toFloat()
            })
        }
        content.addView(testField, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, dp(92)
        ))
        content.addView(Button(this).apply {
            text = "Clear test text"
            setOnClickListener { testField.text?.clear() }
        })

        content.addView(label("Sound feedback"))
        content.addView(Switch(this).apply {
            isChecked = preferences.getBoolean("sound_enabled", false)
            setOnCheckedChangeListener { _, checked -> preferences.edit().putBoolean("sound_enabled", checked).apply() }
        })
        content.addView(label("Haptic intensity"))
        content.addView(SeekBar(this).apply {
            max = 100
            progress = preferences.getInt("haptic_intensity", 35)
            setOnSeekBarChangeListener(onProgressChanged { preferences.edit().putInt("haptic_intensity", it).apply() })
        })
        content.addView(label("Keyboard height"))
        content.addView(SeekBar(this).apply {
            max = 140
            progress = preferences.getInt("keyboard_height_dp", 270) - 220
            setOnSeekBarChangeListener(onProgressChanged { preferences.edit().putInt("keyboard_height_dp", it + 220).apply() })
        })
        content.addView(label("Theme"))
        content.addView(Spinner(this).apply {
            val themeKeys = listOf("island", "jade", "light", "midnight", "neon", "aurora")
            val themes = listOf("Island", "Jade", "Light", "Midnight", "Neon", "Aurora")
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, themes)
            setSelection(themeKeys.indexOf(preferences.getString("keyboard_theme", "island")).coerceAtLeast(0))
            onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
                override fun onNothingSelected(parent: android.widget.AdapterView<*>?) = Unit
                override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: android.view.View?, position: Int, id: Long) {
                    preferences.edit().putString("keyboard_theme", themeKeys[position]).apply()
                }
            }
        })
        content.addView(Switch(this).apply {
            text = "One-handed keyboard"
            isChecked = preferences.getBoolean("one_handed", false)
            setOnCheckedChangeListener { _, checked -> preferences.edit().putBoolean("one_handed", checked).apply() }
        })
        setContentView(ScrollView(this).apply { addView(content) })
    }

    private fun label(value: String) = TextView(this).apply {
        text = value
        textSize = 14f
        setPadding(0, dp(16), 0, dp(4))
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun onProgressChanged(save: (Int) -> Unit) = object : SeekBar.OnSeekBarChangeListener {
        override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) = save(progress)
        override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
        override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
    }
}