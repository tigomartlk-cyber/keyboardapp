package com.lankakeys.keyboard

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.transition.AutoTransition
import android.transition.TransitionManager
import android.view.inputmethod.InputMethodManager
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Spinner
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.setPadding
import com.lankakeys.keyboard.core.FancyFontConverter
import com.lankakeys.keyboard.ui.BackgroundMotion
import com.lankakeys.keyboard.ui.KeyboardTheme
import com.lankakeys.keyboard.ui.ThemeEffectManager
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.Executors

class MainActivity : ComponentActivity() {
    private val preferences by lazy { getSharedPreferences(PREFS, Context.MODE_PRIVATE) }
    private val imageExecutor = Executors.newSingleThreadExecutor()
    private lateinit var screenHost: FrameLayout
    private lateinit var navButtons: List<TextView>
    private var activeTab = Tab.THEME
    private var activeCategory = "All / Hot"
    private var selectedFontStyle = FancyFontConverter.Style.BOLD
    private var fontInput: EditText? = null
    private var fontOutput: TextView? = null
    private var diyPreview: ThemePreviewView? = null

    private val imagePicker = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) savePickedImage(uri)
    }

    private enum class Tab(val title: String, val icon: String) {
        THEME("Theme", "◈"), FONTS("Fonts & Stickers", "Aa"), SETTINGS("Settings", "⚙")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildRoot()
        showTab(Tab.THEME)
    }

    override fun onDestroy() {
        imageExecutor.shutdown()
        super.onDestroy()
    }

    private fun buildRoot() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(246, 248, 245))
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(15), dp(20), dp(12))
            setBackgroundColor(Color.rgb(249, 251, 248))
        }
        header.addView(TextView(this).apply {
            text = "LANKAKEYS  /  STUDIO"
            textSize = 10f
            setTextColor(Color.rgb(35, 112, 88))
        })
        header.addView(TextView(this).apply {
            text = getString(R.string.app_name)
            textSize = 24f
            setTextColor(Color.rgb(32, 46, 41))
        })
        root.addView(header)

        screenHost = FrameLayout(this)
        root.addView(screenHost, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
        ))

        val navigation = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(8), dp(6), dp(8), dp(8))
            setBackgroundColor(Color.WHITE)
        }
        navButtons = Tab.entries.map { tab ->
            TextView(this).apply {
                gravity = Gravity.CENTER
                textSize = 11f
                setPadding(dp(3), dp(8), dp(3), dp(8))
                setOnClickListener { showTab(tab) }
                navigation.addView(this, LinearLayout.LayoutParams(0, dp(48), 1f))
            }
        }
        root.addView(navigation)
        setContentView(root)
        updateNavigation()
    }

    private fun showTab(tab: Tab) {
        activeTab = tab
        TransitionManager.beginDelayedTransition(screenHost, AutoTransition().apply { duration = 150L })
        screenHost.removeAllViews()
        screenHost.addView(when (tab) {
            Tab.THEME -> buildThemeTab()
            Tab.FONTS -> buildFontsTab()
            Tab.SETTINGS -> buildSettingsTab()
        })
        updateNavigation()
    }

    private fun updateNavigation() {
        Tab.entries.forEachIndexed { index, tab ->
            val button = navButtons[index]
            button.text = "${tab.icon}\n${tab.title}"
            button.setTextColor(if (tab == activeTab) Color.rgb(20, 112, 91) else Color.rgb(107, 116, 111))
            button.background = roundedBackground(
                if (tab == activeTab) Color.rgb(229, 241, 234) else Color.TRANSPARENT, 8
            )
        }
    }

    private fun buildThemeTab(): View {
        val content = pageColumn()
        content.addView(sectionTitle("Theme store", "Find a look for your keyboard"))

        val categoryScroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false }
        val categoryRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        ThemeEffectManager.categories().forEach { category ->
            val chip = TextView(this).apply {
                text = category
                textSize = 12f
                gravity = Gravity.CENTER
                setPadding(dp(13), dp(8), dp(13), dp(8))
                background = roundedBackground(
                    if (category == activeCategory) Color.rgb(34, 111, 89) else Color.WHITE, 20
                )
                setTextColor(if (category == activeCategory) Color.WHITE else Color.rgb(55, 67, 61))
                setOnClickListener {
                    activeCategory = category
                    showTab(Tab.THEME)
                }
            }
            categoryRow.addView(chip, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, dp(38)
            ).apply { setMargins(0, 0, dp(7), 0) })
        }
        categoryScroll.addView(categoryRow)
        content.addView(categoryScroll)

        val activeTheme = ThemeEffectManager.fromPreferences(preferences)
        addSectionLabel(content, "ACTIVE  ·  ${activeTheme.title.uppercase()}", 10f, Color.rgb(38, 112, 88), 14)
        content.addView(ThemePreviewView(this, activeTheme, true), LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, dp(126)
        ).apply { setMargins(0, dp(4), 0, dp(12)) })

        val themeGrid = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        ThemeEffectManager.themesForCategory(activeCategory).chunked(2).forEach { themes ->
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            themes.forEach { theme ->
                val preview = ThemePreviewView(this, theme, activeTheme.key == theme.key)
                preview.setOnClickListener {
                    activateTheme(theme.key)
                    showTab(Tab.THEME)
                }
                row.addView(preview, LinearLayout.LayoutParams(0, dp(112), 1f).apply {
                    setMargins(0, dp(4), dp(8), dp(4))
                })
            }
            if (themes.size == 1) row.addView(View(this), LinearLayout.LayoutParams(0, dp(112), 1f))
            themeGrid.addView(row)
        }
        content.addView(themeGrid)
        addSectionLabel(content, "CREATE YOUR OWN THEME", 10f, Color.rgb(103, 116, 107), 18)
        content.addView(buildDiyCard())
        return ScrollView(this).apply { isFillViewport = true; addView(content) }
    }

    private fun buildDiyCard(): View {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(15))
            background = roundedBackground(Color.WHITE, 9)
            elevation = dp(2).toFloat()
        }
        card.addView(TextView(this).apply {
            text = "DIY Theme"
            textSize = 18f
            setTextColor(Color.rgb(38, 53, 46))
        })
        card.addView(TextView(this).apply {
            text = "Use a photo and tune your keycaps"
            textSize = 13f
            setTextColor(Color.rgb(101, 111, 105))
        })
        diyPreview = ThemePreviewView(this, ThemeEffectManager.fromPreferences(preferences), false)
        card.addView(diyPreview, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, dp(92)
        ).apply { setMargins(0, dp(10), 0, dp(7)) })
        card.addView(Button(this).apply {
            text = "Choose background photo"
            setOnClickListener { imagePicker.launch("image/*") }
        })

        addSectionLabel(card, "Key background opacity", 13f, Color.rgb(55, 67, 61), 8)
        card.addView(SeekBar(this).apply {
            max = 75
            progress = preferences.getInt(KEY_DIY_OPACITY, 92) - 25
            setOnSeekBarChangeListener(onProgressChanged { saveDiyInt(KEY_DIY_OPACITY, it + 25) })
        })
        addSectionLabel(card, "Key corner radius", 13f, Color.rgb(55, 67, 61), 3)
        card.addView(SeekBar(this).apply {
            max = 20
            progress = preferences.getInt(KEY_DIY_RADIUS, 7)
            setOnSeekBarChangeListener(onProgressChanged { saveDiyInt(KEY_DIY_RADIUS, it) })
        })
        addSectionLabel(card, "Key label color", 13f, Color.rgb(55, 67, 61), 3)
        val swatches = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        LABEL_COLORS.forEach { (name, color) ->
            swatches.addView(Button(this).apply {
                text = name
                setTextColor(contrastText(color))
                background = roundedBackground(color, 18)
                setOnClickListener { saveDiyInt(KEY_DIY_LABEL_COLOR, color) }
            }, LinearLayout.LayoutParams(0, dp(40), 1f).apply { setMargins(dp(2), 0, dp(2), 0) })
        }
        card.addView(swatches)

        addSectionLabel(card, "Animated overlay", 13f, Color.rgb(55, 67, 61), 3)
        val overlayNames = listOf("None", "Snowflakes", "Butterflies", "Neon Glow", "Floating Sparkles")
        val overlayKeys = listOf("none", "snowflakes", "butterflies", "neon", "sparkles")
        card.addView(Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, overlayNames)
            setSelection(overlayKeys.indexOf(preferences.getString(KEY_DIY_OVERLAY, "none")).coerceAtLeast(0))
            var selectionReady = false
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onNothingSelected(parent: AdapterView<*>?) = Unit
                override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                    if (selectionReady && position in overlayKeys.indices) saveDiyString(KEY_DIY_OVERLAY, overlayKeys[position])
                    selectionReady = true
                }
            }
        })
        card.addView(Button(this).apply {
            text = "Use DIY theme"
            setOnClickListener { activateTheme(KEY_THEME_DIY) }
        })
        return card
    }

    private fun buildFontsTab(): View {
        val content = pageColumn()
        content.addView(sectionTitle("Fonts & Stickers", "Style a sample or add a quick reaction"))
        addSectionLabel(content, "LIVE FANCY FONT TESTER", 10f, Color.rgb(103, 116, 107), 8)
        val styles = FancyFontConverter.Style.entries
        content.addView(Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item,
                styles.map { it.name.lowercase().replace('_', ' ').replaceFirstChar(Char::uppercase) })
            setSelection(styles.indexOf(selectedFontStyle).coerceAtLeast(0))
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onNothingSelected(parent: AdapterView<*>?) = Unit
                override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                    if (position in styles.indices) {
                        selectedFontStyle = styles[position]
                        refreshFontOutput()
                    }
                }
            }
        })
        fontInput = EditText(this).apply {
            setText("Hello from Sri Lanka")
            hint = "Type a message to preview"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            setPadding(dp(12))
            background = roundedBackground(Color.WHITE, 7)
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = refreshFontOutput()
                override fun afterTextChanged(s: Editable?) = Unit
            })
        }
        content.addView(fontInput, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, dp(54)
        ))
        fontOutput = TextView(this).apply {
            textSize = 19f
            setTextColor(Color.rgb(44, 63, 54))
            setPadding(dp(12))
            background = roundedBackground(Color.rgb(235, 243, 237), 7)
        }
        content.addView(fontOutput, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, dp(66)
        ).apply { setMargins(0, dp(8), 0, dp(10)) })
        refreshFontOutput()

        addSectionLabel(content, "QUICK REACTIONS", 10f, Color.rgb(103, 116, 107), 8)
        val reactions = listOf("😀", "🥹", "😍", "🙏", "❤️", "🇱🇰", "(｡♥‿♥｡)", "(╯°□°）╯")
        val reactionGrid = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        reactions.chunked(4).forEach { entries ->
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            entries.forEach { reaction ->
                row.addView(Button(this).apply {
                    text = reaction
                    textSize = 17f
                    setOnClickListener {
                        val field = fontInput ?: return@setOnClickListener
                        field.text?.insert(field.selectionStart.coerceAtLeast(0), reaction)
                    }
                }, LinearLayout.LayoutParams(0, dp(50), 1f).apply { setMargins(dp(2), dp(2), dp(2), dp(2)) })
            }
            reactionGrid.addView(row)
        }
        content.addView(reactionGrid)

        addSectionLabel(content, "SRI LANKAN INPUT GUIDE", 10f, Color.rgb(103, 116, 107), 14)
        content.addView(infoBlock("Sinhala Phonetic", "Type Singlish such as amma, ayya, or kohomada, then select a Sinhala suggestion."))
        content.addView(infoBlock("Wijesekara", "Choose විජ from the keyboard toolbar for the Sinhala keyboard layout."))
        content.addView(infoBlock("Stickers", "Emoji and kaomoji are available offline from the keyboard smiley panel."))
        return ScrollView(this).apply { addView(content) }
    }

    private fun buildSettingsTab(): View {
        val content = pageColumn()
        content.addView(sectionTitle("Keyboard settings", "Input, feedback and comfort"))
        content.addView(Button(this).apply {
            text = "Enable LankaKeys"
            setOnClickListener { startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)) }
        })
        content.addView(Button(this).apply {
            text = "Choose active keyboard"
            setOnClickListener {
                (getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager).showInputMethodPicker()
            }
        })
        addSectionLabel(content, "TRY THE KEYBOARD", 10f, Color.rgb(103, 116, 107), 14)
        val testField = EditText(this).apply {
            hint = "Type amma, ayya, or kohomada"
            minLines = 2
            maxLines = 4
            gravity = Gravity.TOP or Gravity.START
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            setPadding(dp(12))
            background = roundedBackground(Color.WHITE, 7)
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
        content.addView(Switch(this).apply {
            text = "One-handed keyboard"
            isChecked = preferences.getBoolean("one_handed", false)
            setOnCheckedChangeListener { _, checked -> preferences.edit().putBoolean("one_handed", checked).apply() }
        })
        return ScrollView(this).apply { addView(content) }
    }

    private fun activateTheme(key: String) {
        preferences.edit().putString(KEY_THEME, key).apply()
        diyPreview?.theme = ThemeEffectManager.fromPreferences(preferences)
    }

    private fun saveDiyInt(key: String, value: Int) {
        preferences.edit().putString(KEY_THEME, KEY_THEME_DIY).putInt(key, value).apply()
        refreshDiyPreview()
    }

    private fun saveDiyString(key: String, value: String) {
        preferences.edit().putString(KEY_THEME, KEY_THEME_DIY).putString(key, value).apply()
        refreshDiyPreview()
    }

    private fun refreshDiyPreview() {
        diyPreview?.theme = ThemeEffectManager.fromPreferences(preferences)
    }

    private fun savePickedImage(uri: Uri) {
        imageExecutor.execute {
            val result = runCatching {
                val folder = File(filesDir, "custom-themes").apply { mkdirs() }
                val destination = File(folder, "diy-background.jpg")
                contentResolver.openInputStream(uri).use { input ->
                    requireNotNull(input) { "Could not open selected image" }
                    FileOutputStream(destination).use { output ->
                        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                        var copied = 0L
                        while (true) {
                            val count = input.read(buffer)
                            if (count < 0) break
                            copied += count
                            require(copied <= MAX_IMAGE_BYTES) { "Choose an image smaller than 12 MB" }
                            output.write(buffer, 0, count)
                        }
                    }
                }
                destination.absolutePath
            }
            runOnUiThread {
                result.onSuccess { path ->
                    saveDiyString(KEY_DIY_IMAGE, path)
                    activateTheme(KEY_THEME_DIY)
                    showTab(Tab.THEME)
                }.onFailure { error ->
                    Toast.makeText(this, error.message ?: "Unable to use this image", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun refreshFontOutput() {
        val source = fontInput?.text?.toString().orEmpty()
        fontOutput?.text = FancyFontConverter.convert(source, selectedFontStyle)
    }

    private fun pageColumn(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(18), dp(12), dp(18), dp(24))
    }

    private fun sectionTitle(title: String, subtitle: String): View = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        addView(TextView(this@MainActivity).apply {
            text = title
            textSize = 22f
            setTextColor(Color.rgb(35, 51, 43))
        })
        addView(TextView(this@MainActivity).apply {
            text = subtitle
            textSize = 13f
            setTextColor(Color.rgb(105, 117, 109))
            setPadding(0, dp(3), 0, dp(10))
        })
    }

    private fun infoBlock(title: String, body: String): View = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(12))
        background = roundedBackground(Color.WHITE, 7)
        addView(TextView(this@MainActivity).apply {
            text = title
            textSize = 14f
            setTextColor(Color.rgb(36, 83, 67))
        })
        addView(TextView(this@MainActivity).apply {
            text = body
            textSize = 13f
            setTextColor(Color.rgb(91, 103, 96))
            setPadding(0, dp(4), 0, 0)
        })
    }.also { view ->
        view.layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { setMargins(0, dp(3), 0, dp(3)) }
    }

    private fun label(value: String, size: Float = 14f, color: Int = Color.rgb(55, 67, 61)): TextView = TextView(this).apply {
        text = value
        textSize = size
        setTextColor(color)
        setPadding(0, dp(13), 0, dp(4))
    }

    private fun addSectionLabel(container: LinearLayout, value: String, size: Float, color: Int, topMarginDp: Int) {
        container.addView(label(value, size, color), LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(topMarginDp) })
    }

    private fun roundedBackground(color: Int, radiusDp: Int): GradientDrawable = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radiusDp).toFloat()
    }

    private fun contrastText(color: Int): Int = if (
        Color.red(color) + Color.green(color) + Color.blue(color) > 400
    ) Color.rgb(35, 42, 38) else Color.WHITE

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun onProgressChanged(save: (Int) -> Unit): SeekBar.OnSeekBarChangeListener =
        object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) = save(progress)
            override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
            override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
        }

    private inner class ThemePreviewView(
        context: Context,
        initialTheme: KeyboardTheme,
        var previewSelected: Boolean
    ) : View(context) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val keyRect = RectF()
        private var shader: LinearGradient? = null
        private var bitmap: Bitmap? = null
        var theme: KeyboardTheme = initialTheme
            set(value) {
                if (field.backgroundImagePath != value.backgroundImagePath) releaseBitmap()
                field = value
                rebuildShader()
                loadBitmapIfNeeded()
                invalidate()
            }

        init {
            isClickable = true
            isFocusable = true
            contentDescription = "${initialTheme.title} theme preview"
            elevation = dp(1).toFloat()
            background = GradientDrawable().apply {
                setColor(Color.WHITE)
                setStroke(dp(1), Color.rgb(223, 230, 224))
                cornerRadius = dp(8).toFloat()
            }
        }

        override fun onSizeChanged(width: Int, height: Int, oldWidth: Int, oldHeight: Int) {
            super.onSizeChanged(width, height, oldWidth, oldHeight)
            rebuildShader()
            loadBitmapIfNeeded()
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            paint.shader = shader
            canvas.drawRoundRect(0f, 0f, width.toFloat(), height.toFloat(), dp(8).toFloat(), dp(8).toFloat(), paint)
            paint.shader = null
            bitmap?.let { image ->
                paint.alpha = 120
                canvas.drawBitmap(image, null, RectF(0f, 0f, width.toFloat(), height.toFloat()), paint)
                paint.alpha = 255
            }
            paint.color = theme.keyColor
            val capTop = height * 0.46f
            for (index in 0..2) {
                val left = width * (0.12f + index * 0.27f)
                keyRect.set(left, capTop, left + width * 0.2f, capTop + height * 0.2f)
                val radius = theme.keyRadiusDp * resources.displayMetrics.density
                canvas.drawRoundRect(keyRect, radius, radius, paint)
            }
            paint.color = theme.foreground
            paint.textSize = dp(12).toFloat()
            paint.textAlign = Paint.Align.LEFT
            canvas.drawText(theme.title, dp(9).toFloat(), dp(18).toFloat(), paint)
            paint.color = theme.accent
            paint.textSize = dp(9).toFloat()
            val subtitle = if (theme.motion == BackgroundMotion.STATIC) theme.category.uppercase()
                else "${theme.category.uppercase()}  ·  ANIMATED"
            canvas.drawText(subtitle, dp(9).toFloat(), height - dp(8).toFloat(), paint)
            paint.color = if (previewSelected) theme.accent else Color.argb(110, 255, 255, 255)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = if (previewSelected) dp(2).toFloat() else dp(1).toFloat()
            canvas.drawRoundRect(1f, 1f, width - 1f, height - 1f, dp(8).toFloat(), dp(8).toFloat(), paint)
            paint.style = Paint.Style.FILL
        }

        override fun onAttachedToWindow() {
            super.onAttachedToWindow()
            loadBitmapIfNeeded()
        }

        override fun onDetachedFromWindow() {
            releaseBitmap()
            super.onDetachedFromWindow()
        }

        private fun rebuildShader() {
            shader = if (width > 0 && height > 0) LinearGradient(
                0f, 0f, width.toFloat(), height.toFloat(),
                theme.backgroundStart, theme.backgroundEnd, Shader.TileMode.CLAMP
            ) else null
        }

        private fun loadBitmapIfNeeded() {
            if (bitmap != null || width <= 0 || height <= 0) return
            val path = theme.backgroundImagePath ?: return
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return
            var sample = 1
            while (bounds.outWidth / (sample * 2) >= width && bounds.outHeight / (sample * 2) >= height) {
                sample *= 2
            }
            bitmap = BitmapFactory.decodeFile(path, BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.RGB_565
            })
        }

        private fun releaseBitmap() {
            bitmap?.takeIf { !it.isRecycled }?.recycle()
            bitmap = null
        }
    }

    companion object {
        private const val PREFS = "keyboard_preferences"
        private const val KEY_THEME = "keyboard_theme"
        private const val KEY_THEME_DIY = "diy"
        private const val KEY_DIY_OPACITY = "diy_key_opacity"
        private const val KEY_DIY_RADIUS = "diy_key_radius"
        private const val KEY_DIY_LABEL_COLOR = "diy_label_color"
        private const val KEY_DIY_OVERLAY = "diy_overlay"
        private const val KEY_DIY_IMAGE = "diy_background_path"
        private const val MAX_IMAGE_BYTES = 12L * 1024 * 1024
        private val LABEL_COLORS = listOf(
            "Ink" to Color.rgb(45, 54, 51),
            "Snow" to Color.WHITE,
            "Moss" to Color.rgb(39, 92, 63),
            "Berry" to Color.rgb(133, 52, 83)
        )
    }
}