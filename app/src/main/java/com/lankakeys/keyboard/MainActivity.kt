package com.lankakeys.keyboard

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.inputmethod.InputMethodManager
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.GradientDrawable
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.text.InputType
import android.view.View
import androidx.core.view.setPadding
import com.lankakeys.keyboard.ui.BackgroundMotion
import com.lankakeys.keyboard.ui.KeyboardTheme
import com.lankakeys.keyboard.ui.ThemeEffectManager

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
        val selectedTheme = ThemeEffectManager.canonicalKey(preferences.getString("keyboard_theme", "butterfly"))
        val themeTiles = mutableListOf<ThemePreviewView>()
        val themeGrid = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        ThemeEffectManager.catalog().chunked(2).forEach { themeRow ->
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            themeRow.forEach { theme ->
                val tile = ThemePreviewView(this, theme).apply {
                    previewSelected = selectedTheme == theme.key
                    setOnClickListener {
                        preferences.edit().putString("keyboard_theme", theme.key).apply()
                        themeTiles.forEach { it.previewSelected = it === this }
                    }
                }
                themeTiles += tile
                row.addView(tile, LinearLayout.LayoutParams(0, dp(96), 1f).apply {
                    setMargins(dp(3), dp(3), dp(3), dp(3))
                })
            }
            if (themeRow.size == 1) row.addView(View(this), LinearLayout.LayoutParams(0, dp(96), 1f))
            themeGrid.addView(row)
        }
        content.addView(themeGrid)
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

    private inner class ThemePreviewView(context: Context, private val theme: KeyboardTheme) : View(context) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val keyRect = RectF()
        private var shader: LinearGradient? = null
        var previewSelected = false
            set(value) { field = value; invalidate() }

        init {
            isClickable = true
            isFocusable = true
            contentDescription = "${theme.title}, ${if (theme.motion == BackgroundMotion.STATIC) "static" else "animated"} background"
        }

        override fun onSizeChanged(width: Int, height: Int, oldWidth: Int, oldHeight: Int) {
            super.onSizeChanged(width, height, oldWidth, oldHeight)
            if (width <= 0 || height <= 0) return
            shader = LinearGradient(0f, 0f, width.toFloat(), height.toFloat(),
                theme.backgroundStart, theme.backgroundEnd, Shader.TileMode.CLAMP)
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            paint.shader = shader
            canvas.drawRoundRect(0f, 0f, width.toFloat(), height.toFloat(), dp(7).toFloat(), dp(7).toFloat(), paint)
            paint.shader = null
            val capTop = height * 0.43f
            paint.color = theme.keyColor
            for (index in 0..2) {
                val left = width * (0.12f + index * 0.27f)
                keyRect.set(left, capTop, left + width * 0.2f, capTop + height * 0.22f)
                canvas.drawRoundRect(keyRect, dp(4).toFloat(), dp(4).toFloat(), paint)
            }
            paint.color = theme.foreground
            paint.textSize = dp(12).toFloat()
            paint.textAlign = Paint.Align.LEFT
            canvas.drawText(theme.title, dp(8).toFloat(), dp(19).toFloat(), paint)
            paint.color = theme.accent
            paint.textSize = dp(9).toFloat()
            val status = if (theme.motion == BackgroundMotion.STATIC) "STATIC" else "ANIMATED"
            canvas.drawText(status, dp(8).toFloat(), height - dp(7).toFloat(), paint)
            paint.color = if (previewSelected) theme.accent else Color.argb(110, 255, 255, 255)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = if (previewSelected) dp(2).toFloat() else dp(1).toFloat()
            canvas.drawRoundRect(1f, 1f, width - 1f, height - 1f, dp(7).toFloat(), dp(7).toFloat(), paint)
            paint.style = Paint.Style.FILL
        }
    }

    private fun onProgressChanged(save: (Int) -> Unit) = object : SeekBar.OnSeekBarChangeListener {
        override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) = save(progress)
        override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
        override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
    }
}