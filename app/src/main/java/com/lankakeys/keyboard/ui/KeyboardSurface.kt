package com.lankakeys.keyboard.ui

import android.content.Context
import android.animation.ValueAnimator
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Path
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.view.Choreographer
import android.view.MotionEvent
import android.view.View
import com.lankakeys.keyboard.core.ClipboardHistoryManager
import com.lankakeys.keyboard.core.FancyFontConverter
import com.lankakeys.keyboard.core.InputLanguage
import kotlin.math.abs
import kotlin.math.max

class KeyboardSurface(context: Context, theme: KeyboardTheme) : View(context) {
    enum class Action { SWITCH_LANGUAGE, EMOJI, CLIPBOARD, STYLE, THEMES, SHIFT, SPACE, BACKSPACE, ENTER, NUMBERS }
    enum class Panel { KEYS, FONTS, THEMES, CLIPBOARD, EMOJI }
    enum class ClipboardAction { PASTE, TOGGLE_PIN, DELETE }
    interface Listener {
        fun onCharacter(value: String)
        fun onAction(action: Action)
        fun onSuggestionSelected(index: Int)
        fun onCursorMove(direction: Int)
        fun onSwipeDelete(count: Int)
        fun onLanguageSelected(language: InputLanguage)
        fun onThemeSelected(themeKey: String)
        fun onFancyStyleSelected(style: FancyFontConverter.Style?)
        fun onWrapperSelected(index: Int)
        fun onClipboardItemAction(index: Int, action: ClipboardAction)
    }

    var listener: Listener? = null
    var theme: KeyboardTheme = theme
        private set
    var panel = Panel.KEYS
        set(value) { field = value; invalidate() }
    var selectedLanguage = InputLanguage.ENGLISH
        set(value) { field = value; invalidate() }
    var selectedThemeKey = "island"
        set(value) { field = value; invalidate() }
    var selectedFancyStyle = FancyFontConverter.Style.BOLD
        set(value) { field = value; invalidate() }
    var fancyEnabled = false
        set(value) { field = value; invalidate() }
    var clipboardItems: List<ClipboardHistoryManager.Item> = emptyList()
        set(value) { field = value; clipboardScrollOffset = clipboardScrollOffset.coerceAtMost(maxClipboardOffset()); invalidate() }
    var suggestions: List<String> = emptyList()
        set(value) { field = value; invalidate() }
    var selectedSuggestionIndex: Int = 0
        set(value) { field = value.coerceIn(0, (suggestions.size - 1).coerceAtLeast(0)); invalidate() }
    var showNumberRow = false
        set(value) { field = value; invalidate() }
    var shifted = false
        set(value) { field = value; invalidate() }

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val backgroundPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val effectPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val effectRect = RectF()
    private val auroraPath = Path()
    private val imageMatrix = Matrix()
    private var backgroundShader: LinearGradient? = null
    private var themeBitmap: Bitmap? = null
    private var themeBitmapShader: BitmapShader? = null
    private var loadedThemeImagePath: String? = null
    private val themePreviewShaders = mutableMapOf<String, LinearGradient>()
    private var shaderWidth = 0
    private var shaderHeight = 0
    private val particles: Array<MotionParticle> = Array(18) { index ->
        MotionParticle(
            x = ((index * 37) % 97 + 1) / 100f,
            y = ((index * 61) % 93 + 3) / 100f,
            speed = 0.035f + (index % 5) * 0.012f,
            size = 0.55f + (index % 4) * 0.16f,
            phase = index * 0.71f
        )
    }
    private var animationTimeSeconds = 0f
    private var lastFrameNanos = 0L
    private var animationPosted = false
    private var animationsAllowed = true
    private val frameCallback: Choreographer.FrameCallback = Choreographer.FrameCallback { frameTimeNanos ->
        if (!shouldAnimate()) {
            animationPosted = false
            lastFrameNanos = 0L
        } else {
            if (lastFrameNanos != 0L) {
                val delta = ((frameTimeNanos - lastFrameNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                animationTimeSeconds += delta
            }
            lastFrameNanos = frameTimeNanos
            invalidate()
            Choreographer.getInstance().postFrameCallback(frameCallback)
        }
    }
    private val bounds = mutableListOf<KeyBounds>()
    private var downKey: KeyBounds? = null
    private var downX = 0f
    private var downY = 0f
    private var swipeSteps = 0
    private var rippleX = 0f
    private var rippleY = 0f
    private var rippleProgress = 1f
    private var rippleAnimator: ValueAnimator? = null
    private var clipboardScrollOffset = 0
    private var initialClipboardOffset = 0
    private var scrollingClipboard = false
    private val density = resources.displayMetrics.density
    private val toolbarHeight = 42f * density
    private val suggestionHeight = 34f * density
    private val gap = 4f * density
    private val radius: Float get() = theme.keyRadiusDp * density
    private val toolbarLabels = arrayOf("Aa", "◐", "▤", "☺")
    private val toolbarPanels = arrayOf(Panel.FONTS, Panel.THEMES, Panel.CLIPBOARD, Panel.EMOJI)
    private val toolbarActions = arrayOf(Action.STYLE, Action.THEMES, Action.CLIPBOARD, Action.EMOJI)
    private val fontStyleLabels = arrayOf(
        "Bold", "Italic", "Bold Italic", "Script", "Bold Script", "Gothic", "Double Struck",
        "Sans Serif", "Sans Bold", "Sans Italic", "Sans Bold Italic", "Monospace", "Bubble",
        "Squared", "Small Caps"
    )
    private val fontPickerChoices: List<PickerChoice> = buildList {
        add(PickerChoice("Text Off", { !fancyEnabled }, { listener?.onFancyStyleSelected(null) }))
        FancyFontConverter.Style.entries.forEachIndexed { index, style ->
            add(PickerChoice(fontStyleLabels[index], { selectedFancyStyle == style }, {
                listener?.onFancyStyleSelected(style)
            }))
        }
        listOf("★ Wrapper", "Floral", "Quote").forEachIndexed { index, label ->
            add(PickerChoice(label, { false }, { listener?.onWrapperSelected(index) }))
        }
    }
    private val themePickerChoices: List<PickerChoice> = ThemeEffectManager.catalog().map { choice ->
        PickerChoice(choice.title, { selectedThemeKey == choice.key }, {
            listener?.onThemeSelected(choice.key)
        }, theme = choice)
    }

    private data class KeyBounds(
        val rect: RectF,
        val label: String,
        val value: String? = null,
        val action: Action? = null,
        val suggestionIndex: Int? = null,
        val onTap: (() -> Unit)? = null
    )

    init { isFocusable = true }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        ensureBackgroundShader()
        backgroundPaint.shader = themeBitmapShader ?: backgroundShader
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), backgroundPaint)
        if (themeBitmapShader != null) {
            effectPaint.color = Color.argb(46, Color.red(theme.backgroundStart), Color.green(theme.backgroundStart), Color.blue(theme.backgroundStart))
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), effectPaint)
        }
        drawAnimatedBackground(canvas)
        if (theme.neonBorder) drawNeonBorder(canvas)
        bounds.clear()
        drawToolbar(canvas)
        when (panel) {
            Panel.KEYS -> {
                drawSuggestions(canvas, toolbarHeight)
                drawLetterKeys(canvas, toolbarHeight + suggestionHeight)
                drawKeyPreview(canvas)
            }
            Panel.FONTS -> drawFontPicker(canvas)
            Panel.THEMES -> drawThemePicker(canvas)
            Panel.CLIPBOARD -> drawClipboardHistory(canvas)
            Panel.EMOJI -> drawEmojiKeys(canvas, toolbarHeight)
        }
        if (rippleProgress < 1f) {
            paint.color = theme.accent
            paint.alpha = ((1f - rippleProgress) * 55).toInt()
            canvas.drawCircle(rippleX, rippleY, (8f + rippleProgress * 38f) * density, paint)
            paint.alpha = 255
        }
    }

    fun applyTheme(theme: KeyboardTheme, key: String) {
        this.theme = theme
        selectedThemeKey = key
        backgroundShader = null
        releaseThemeBitmap()
        loadThemeBitmapIfNeeded()
        invalidate()
        updateAnimationState()
    }

    fun setAnimationsAllowed(allowed: Boolean) {
        animationsAllowed = allowed
        updateAnimationState()
    }

    private data class MotionParticle(val x: Float, val y: Float, val speed: Float, val size: Float, val phase: Float)

    private fun ensureBackgroundShader() {
        if (width <= 0 || height <= 0) return
        if (backgroundShader == null || shaderWidth != width || shaderHeight != height) {
            shaderWidth = width
            shaderHeight = height
            backgroundShader = LinearGradient(0f, 0f, width.toFloat(), height.toFloat(),
                theme.backgroundStart, theme.backgroundEnd, Shader.TileMode.CLAMP)
        }
    }

    private fun shouldAnimate(): Boolean = animationsAllowed && isAttachedToWindow && isShown &&
        theme.motion != BackgroundMotion.STATIC

    private fun updateAnimationState() {
        val needsFrames = shouldAnimate()
        if (needsFrames && !animationPosted) {
            animationPosted = true
            lastFrameNanos = 0L
            Choreographer.getInstance().postFrameCallback(frameCallback)
        } else if (!needsFrames && animationPosted) {
            Choreographer.getInstance().removeFrameCallback(frameCallback)
            animationPosted = false
            lastFrameNanos = 0L
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        loadThemeBitmapIfNeeded()
        updateAnimationState()
    }

    override fun onDetachedFromWindow() {
        Choreographer.getInstance().removeFrameCallback(frameCallback)
        animationPosted = false
        lastFrameNanos = 0L
        rippleAnimator?.cancel()
        rippleAnimator = null
        releaseThemeBitmap()
        super.onDetachedFromWindow()
    }

    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        super.onVisibilityChanged(changedView, visibility)
        updateAnimationState()
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        updateAnimationState()
    }

    override fun onSizeChanged(width: Int, height: Int, oldWidth: Int, oldHeight: Int) {
        super.onSizeChanged(width, height, oldWidth, oldHeight)
        backgroundShader = null
        themePreviewShaders.clear()
        ensureBackgroundShader()
        loadThemeBitmapIfNeeded()
    }

    private fun drawAnimatedBackground(canvas: Canvas) {
        when (theme.motion) {
            BackgroundMotion.STATIC -> Unit
            BackgroundMotion.BUTTERFLY -> drawButterflies(canvas)
            BackgroundMotion.ANIMALS -> drawPawsAndFireflies(canvas)
            BackgroundMotion.SNOW -> drawSnow(canvas)
            BackgroundMotion.AURORA -> drawAurora(canvas)
            BackgroundMotion.SPARKLES -> drawSparkles(canvas)
        }
    }

    private fun drawSparkles(canvas: Canvas) {
        val time = animationTimeSeconds
        for (particle in particles) {
            val x = (particle.x + kotlin.math.sin(time * 0.32f + particle.phase) * 0.03f) * width
            val y = wrapped(particle.y + time * particle.speed * 0.5f, 1.08f) * height
            val pulse = 0.25f + 0.75f * kotlin.math.abs(kotlin.math.sin(time * 2.4f + particle.phase))
            val radius = (0.8f + particle.size * pulse * 1.7f) * density
            effectPaint.color = theme.accent
            effectPaint.alpha = (35 + pulse * 105).toInt()
            canvas.drawCircle(x, y, radius, effectPaint)
            if (pulse > 0.78f) {
                canvas.drawLine(x - radius * 2.2f, y, x + radius * 2.2f, y, effectPaint)
                canvas.drawLine(x, y - radius * 2.2f, x, y + radius * 2.2f, effectPaint)
            }
        }
        effectPaint.alpha = 255
    }

    private fun loadThemeBitmapIfNeeded() {
        val path = theme.backgroundImagePath?.takeIf { it.isNotBlank() && width > 0 && height > 0 }
        if (path == loadedThemeImagePath && themeBitmapShader != null) return
        releaseThemeBitmap()
        loadedThemeImagePath = path
        if (path == null) return
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return
        val options = BitmapFactory.Options().apply {
            inSampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, width, height)
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        val decoded = runCatching { BitmapFactory.decodeFile(path, options) }.getOrNull() ?: return
        themeBitmap = decoded
        themeBitmapShader = BitmapShader(decoded, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).also { shader ->
            imageMatrix.setScale(width.toFloat() / decoded.width, height.toFloat() / decoded.height)
            shader.setLocalMatrix(imageMatrix)
        }
    }

    private fun releaseThemeBitmap() {
        themeBitmapShader = null
        themeBitmap?.takeIf { !it.isRecycled }?.recycle()
        themeBitmap = null
        loadedThemeImagePath = null
    }

    private fun calculateInSampleSize(sourceWidth: Int, sourceHeight: Int, targetWidth: Int, targetHeight: Int): Int {
        var sampleSize = 1
        while (sourceWidth / (sampleSize * 2) >= targetWidth &&
            sourceHeight / (sampleSize * 2) >= targetHeight) sampleSize *= 2
        return sampleSize
    }

    private fun drawButterflies(canvas: Canvas) {
        val time = animationTimeSeconds
        for (particle in particles) {
            val x = (particle.x + kotlin.math.sin(time * 0.55f + particle.phase) * 0.045f) * width
            val y = wrapped(particle.y + time * particle.speed, 1.12f) * height
            val size = particle.size * density * 7f
            val flap = 0.42f + kotlin.math.abs(kotlin.math.sin(time * 5.2f + particle.phase)) * 0.58f
            effectPaint.color = if (particle.phase.toInt() % 2 == 0) theme.accent else Color.rgb(249, 235, 190)
            effectPaint.alpha = 92
            effectPaint.style = Paint.Style.FILL
            canvas.save()
            canvas.scale(flap, 1f, x, y)
            effectRect.set(x - size * 1.7f, y - size, x - size * 0.1f, y + size * 0.8f)
            canvas.drawOval(effectRect, effectPaint)
            effectRect.set(x + size * 0.1f, y - size, x + size * 1.7f, y + size * 0.8f)
            canvas.drawOval(effectRect, effectPaint)
            effectPaint.color = theme.foreground
            effectPaint.alpha = 90
            effectPaint.strokeWidth = density
            canvas.drawLine(x, y - size * 0.7f, x, y + size, effectPaint)
            canvas.restore()
        }
    }

    private fun drawPawsAndFireflies(canvas: Canvas) {
        val time = animationTimeSeconds
        for (index in particles.indices) {
            val particle = particles[index]
            val x = (particle.x + kotlin.math.sin(time * 0.28f + particle.phase) * 0.025f) * width
            val y = wrapped(particle.y + time * particle.speed * 0.38f, 1.08f) * height
            val size = (4f + particle.size * 5f) * density
            if (index % 3 == 0) {
                effectPaint.color = Color.rgb(247, 218, 183)
                effectPaint.alpha = 42
                canvas.drawCircle(x, y + size * 0.35f, size * 0.62f, effectPaint)
                canvas.drawCircle(x - size * 0.68f, y - size * 0.52f, size * 0.3f, effectPaint)
                canvas.drawCircle(x - size * 0.22f, y - size * 0.87f, size * 0.3f, effectPaint)
                canvas.drawCircle(x + size * 0.28f, y - size * 0.87f, size * 0.3f, effectPaint)
                canvas.drawCircle(x + size * 0.72f, y - size * 0.48f, size * 0.3f, effectPaint)
            } else {
                val pulse = 0.4f + 0.6f * kotlin.math.abs(kotlin.math.sin(time * 2.2f + particle.phase))
                effectPaint.color = Color.rgb(255, 227, 145)
                effectPaint.alpha = (28 + pulse * 48).toInt()
                canvas.drawCircle(x, y, size * (0.25f + pulse * 0.15f), effectPaint)
            }
        }
    }

    private fun drawSnow(canvas: Canvas) {
        val time = animationTimeSeconds
        effectPaint.color = Color.WHITE
        effectPaint.style = Paint.Style.STROKE
        effectPaint.strokeWidth = 1.2f * density
        for (index in particles.indices) {
            val particle = particles[index]
            val drift = kotlin.math.sin(time * 0.65f + particle.phase) * 0.035f
            val x = (particle.x + drift) * width
            val y = wrapped(particle.y + time * (particle.speed + 0.025f), 1.08f) * height
            val radius = (1.2f + particle.size * 1.4f) * density
            effectPaint.alpha = (75 + particle.size * 70).toInt().coerceAtMost(170)
            canvas.drawCircle(x, y, radius, effectPaint)
            if (index % 3 == 0) {
                canvas.drawLine(x - radius, y, x + radius, y, effectPaint)
                canvas.drawLine(x, y - radius, x, y + radius, effectPaint)
            }
        }
        effectPaint.style = Paint.Style.FILL
        for (index in 0 until 7) {
            val x = (index + 0.5f) * width / 7f
            val pulse = 0.55f + 0.45f * kotlin.math.sin(time * 1.8f + index * 0.9f)
            effectPaint.color = if (index % 2 == 0) Color.rgb(255, 218, 126) else Color.rgb(255, 137, 116)
            effectPaint.alpha = (85 + pulse * 120).toInt()
            canvas.drawCircle(x, toolbarHeight * 0.25f, (2f + pulse * 2f) * density, effectPaint)
        }
        effectPaint.alpha = 255
    }

    private fun drawAurora(canvas: Canvas) {
        val time = animationTimeSeconds
        effectPaint.style = Paint.Style.STROKE
        effectPaint.strokeWidth = 15f * density
        effectPaint.strokeCap = Paint.Cap.ROUND
        for (index in 0..2) {
            val baseline = height * (0.32f + index * 0.24f)
            val wave = kotlin.math.sin(time * 0.38f + index) * height * 0.055f
            auroraPath.reset()
            auroraPath.moveTo(-width * 0.1f, baseline + wave)
            auroraPath.cubicTo(width * 0.25f, baseline - wave, width * 0.55f,
                baseline + wave * 1.5f, width * 1.1f, baseline - wave * 0.6f)
            effectPaint.color = when (index) {
                0 -> theme.accent
                1 -> Color.rgb(65, 220, 196)
                else -> Color.rgb(128, 113, 241)
            }
            effectPaint.alpha = 30
            canvas.drawPath(auroraPath, effectPaint)
            effectPaint.strokeWidth = 2f * density
            effectPaint.alpha = 56
            canvas.drawPath(auroraPath, effectPaint)
            effectPaint.strokeWidth = 15f * density
        }
        effectPaint.style = Paint.Style.FILL
        effectPaint.strokeCap = Paint.Cap.BUTT

        if (rippleProgress < 1f) {
            effectPaint.color = theme.accent
            effectPaint.alpha = ((1f - rippleProgress) * 125).toInt()
            for (spark in 0..5) {
                val angle = spark * (Math.PI.toFloat() / 3f)
                val distance = (10f + rippleProgress * 27f) * density
                canvas.drawCircle(rippleX + kotlin.math.cos(angle) * distance,
                    rippleY + kotlin.math.sin(angle) * distance, (1.2f + (1f - rippleProgress)) * density, effectPaint)
            }
            effectPaint.alpha = 255
        }
    }

    private fun wrapped(value: Float, limit: Float): Float {
        val result = value % limit
        return if (result < 0f) result + limit else result
    }

    private fun drawToolbar(canvas: Canvas) {
        val languageSegmentWidth = width * 0.51f / 3f
        InputLanguage.entries.forEachIndexed { index, language ->
            val rect = RectF(index * languageSegmentWidth + gap, gap / 2,
                (index + 1) * languageSegmentWidth - gap / 2, toolbarHeight - gap / 2)
            drawKey(canvas, rect, language.shortLabel, highlighted = language == selectedLanguage)
            bounds += KeyBounds(rect, language.shortLabel, onTap = { listener?.onLanguageSelected(language) })
        }
        val toolWidth = width * 0.49f / toolbarLabels.size
        toolbarLabels.indices.forEach { index ->
            val left = width * 0.51f + index * toolWidth
            val rect = RectF(left + gap / 2, gap / 2, left + toolWidth - gap / 2, toolbarHeight - gap / 2)
            drawKey(canvas, rect, toolbarLabels[index], highlighted = panel == toolbarPanels[index])
            val action = toolbarActions[index]
            bounds += KeyBounds(rect, toolbarLabels[index], action = action,
                onTap = { listener?.onAction(action) })
        }
    }

    private fun drawSuggestions(canvas: Canvas, top: Float) {
        paint.color = Color.argb(224, Color.red(theme.keyColor), Color.green(theme.keyColor), Color.blue(theme.keyColor))
        canvas.drawRect(0f, top, width.toFloat(), top + suggestionHeight, paint)
        if (suggestions.isEmpty()) {
            paint.color = theme.foreground
            paint.alpha = 145
            paint.textSize = 12f * density
            paint.textAlign = Paint.Align.CENTER
            canvas.drawText("English   ·   Sinhala   ·   Wijesekara", width / 2f, top + suggestionHeight * 0.68f, paint)
            paint.alpha = 255
            return
        }
        val visible = suggestions.take(3)
        val cell = width / max(1, visible.size).toFloat()
        visible.forEachIndexed { index, value ->
            val rect = RectF(index * cell + gap, top + gap / 2, (index + 1) * cell - gap, top + suggestionHeight - gap / 2)
            val selected = index == selectedSuggestionIndex
            paint.color = if (selected) theme.keyPressed else Color.argb(82,
                Color.red(theme.foreground), Color.green(theme.foreground), Color.blue(theme.foreground))
            canvas.drawRoundRect(rect, radius, radius, paint)
            paint.color = theme.foreground
            paint.textSize = 14f * density
            paint.textAlign = Paint.Align.CENTER
            val maxWidth = rect.width() - 10f * density
            var display = value
            while (display.isNotEmpty() && paint.measureText(display) > maxWidth) display = display.dropLast(1)
            if (display != value && display.isNotEmpty()) display = display.dropLast(1) + "…"
            canvas.drawText(display, rect.centerX(), rect.centerY() - (paint.ascent() + paint.descent()) / 2, paint)
            bounds += KeyBounds(rect, value, suggestionIndex = index)
        }
    }

    private fun drawLetterKeys(canvas: Canvas, top: Float) {
        val bottom = height.toFloat() - gap
        val rows: List<List<KeyBoundsSpec>> = if (showNumberRow) listOf(
            "1234567890".map { KeyBoundsSpec(it.toString(), value = it.toString()) },
            alphaRow("qwertyuiop"),
            alphaRow("asdfghjkl"),
            listOf(KeyBoundsSpec("⇧", action = Action.SHIFT)) + alphaRow("zxcvbnm") + KeyBoundsSpec("⌫", action = Action.BACKSPACE),
            listOf(KeyBoundsSpec("ABC", action = Action.NUMBERS), KeyBoundsSpec(",", value = ","), KeyBoundsSpec("space", action = Action.SPACE), KeyBoundsSpec(".", value = "."), KeyBoundsSpec("↵", action = Action.ENTER))
        ) else listOf(
            alphaRow("qwertyuiop"),
            alphaRow("asdfghjkl"),
            listOf(KeyBoundsSpec("⇧", action = Action.SHIFT)) + alphaRow("zxcvbnm") + KeyBoundsSpec("⌫", action = Action.BACKSPACE),
            listOf(KeyBoundsSpec("?123", action = Action.NUMBERS), KeyBoundsSpec(",", value = ","), KeyBoundsSpec("space", action = Action.SPACE), KeyBoundsSpec(".", value = "."), KeyBoundsSpec("↵", action = Action.ENTER))
        )
        val rowHeight = (bottom - top - gap * (rows.size - 1)) / rows.size
        rows.forEachIndexed { rowIndex, row ->
            val keys = row
            val weights = keys.map { if (it.action == Action.SPACE) 4f else if (it.action != null) 1.35f else 1f }
            val totalWeight = weights.sum()
            var x = 0f
            val y = top + rowIndex * (rowHeight + gap)
            keys.forEachIndexed { index, spec ->
                val keyWidth = (width - gap * (keys.size + 1)) * weights[index] / totalWeight
                val rect = RectF(x + gap, y, x + gap + keyWidth, y + rowHeight)
                drawKey(canvas, rect, spec.label, highlighted = spec.action == Action.SPACE)
                bounds += KeyBounds(rect, spec.label, spec.value, spec.action)
                x += keyWidth + gap
            }
        }
    }

    private data class KeyBoundsSpec(val label: String, val value: String? = null, val action: Action? = null)

    private fun alphaRow(chars: String) = chars.map { char ->
        val letter = if (shifted) char.uppercaseChar() else char
        KeyBoundsSpec(letter.toString(), value = letter.toString())
    }

    private data class PickerChoice(
        val label: String,
        val isSelected: () -> Boolean,
        val onTap: () -> Unit,
        val theme: KeyboardTheme? = null
    )

    private fun drawFontPicker(canvas: Canvas) {
        drawPickerGrid(canvas, fontPickerChoices, columns = 4)
    }

    private fun drawThemePicker(canvas: Canvas) {
        val columns = 2
        val top = toolbarHeight + gap
        val cellWidth = width / columns.toFloat()
        val cellHeight = (height - top - gap) / ((themePickerChoices.size + columns - 1) / columns)
        themePickerChoices.forEachIndexed { index, choice ->
            val themeChoice = choice.theme ?: return@forEachIndexed
            val column = index % columns
            val row = index / columns
            val rect = RectF(column * cellWidth + gap, top + row * cellHeight + gap,
                (column + 1) * cellWidth - gap, top + (row + 1) * cellHeight - gap)
            drawThemePreview(canvas, rect, themeChoice, choice.isSelected())
            bounds += KeyBounds(rect, choice.label, onTap = choice.onTap)
        }
    }

    private fun drawThemePreview(canvas: Canvas, rect: RectF, choice: KeyboardTheme, selected: Boolean) {
        effectPaint.shader = themePreviewShaders[choice.key] ?: LinearGradient(
            rect.left, rect.top, rect.right, rect.bottom,
            choice.backgroundStart, choice.backgroundEnd, Shader.TileMode.CLAMP
        ).also { themePreviewShaders[choice.key] = it }
        canvas.drawRoundRect(rect, radius, radius, effectPaint)
        effectPaint.shader = null
        val capTop = rect.top + rect.height() * 0.43f
        effectPaint.color = choice.keyColor
        for (index in 0..2) {
            val left = rect.left + rect.width() * (0.12f + index * 0.27f)
            effectRect.set(left, capTop, left + rect.width() * 0.21f, capTop + rect.height() * 0.24f)
            canvas.drawRoundRect(effectRect, radius * 0.55f, radius * 0.55f, effectPaint)
        }
        paint.color = choice.foreground
        paint.textAlign = Paint.Align.LEFT
        paint.textSize = 11f * density
        canvas.drawText(choice.title, rect.left + 8f * density, rect.top + 16f * density, paint)
        paint.textSize = 8f * density
        val subtitle = if (choice.motion == BackgroundMotion.STATIC) "STATIC" else "ANIMATED"
        paint.color = choice.accent
        canvas.drawText(subtitle, rect.left + 8f * density, rect.bottom - 7f * density, paint)
        paint.color = if (selected) choice.accent else Color.argb(110, 255, 255, 255)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = if (selected) 2f * density else density
        canvas.drawRoundRect(rect, radius, radius, paint)
        paint.style = Paint.Style.FILL
    }

    private fun drawPickerGrid(canvas: Canvas, choices: List<PickerChoice>, columns: Int) {
        val top = toolbarHeight + gap
        val bottom = height.toFloat() - gap
        val rows = (choices.size + columns - 1) / columns
        val cellWidth = width / columns.toFloat()
        val cellHeight = (bottom - top) / rows
        choices.forEachIndexed { index, choice ->
            val column = index % columns
            val row = index / columns
            val rect = RectF(column * cellWidth + gap, top + row * cellHeight + gap,
                (column + 1) * cellWidth - gap, top + (row + 1) * cellHeight - gap)
            drawKey(canvas, rect, choice.label, highlighted = choice.isSelected())
            bounds += KeyBounds(rect, choice.label, onTap = choice.onTap)
        }
    }

    private fun drawClipboardHistory(canvas: Canvas) {
        val top = toolbarHeight + gap
        val rowHeight = 48f * density
        val visibleRows = ((height - top - gap) / rowHeight).toInt().coerceAtLeast(1)
        if (clipboardItems.isEmpty()) {
            drawCenteredLabel(canvas, "Clipboard is empty", width / 2f, top + 36f * density)
            return
        }
        clipboardItems.drop(clipboardScrollOffset).take(visibleRows).forEachIndexed { visibleIndex, item ->
            val index = clipboardScrollOffset + visibleIndex
            val rowTop = top + visibleIndex * rowHeight
            val row = RectF(gap, rowTop, width - gap, rowTop + rowHeight - gap)
            paint.color = theme.keyColor
            canvas.drawRoundRect(row, radius, radius, paint)
            val textRect = RectF(row.left + 9f * density, row.top, row.right - 150f * density, row.bottom)
            paint.color = theme.foreground
            paint.textSize = 12f * density
            paint.textAlign = Paint.Align.LEFT
            val preview = item.text.replace('\n', ' ').take(34)
            canvas.drawText(preview, textRect.left, textRect.centerY() - (paint.ascent() + paint.descent()) / 2, paint)
            bounds += KeyBounds(textRect, preview, onTap = {
                listener?.onClipboardItemAction(index, ClipboardAction.PASTE)
            })

            val paste = RectF(row.right - 144f * density, row.top + 3f * density, row.right - 92f * density, row.bottom - 3f * density)
            val pin = RectF(row.right - 88f * density, row.top + 3f * density, row.right - 48f * density, row.bottom - 3f * density)
            val delete = RectF(row.right - 44f * density, row.top + 3f * density, row.right - 4f * density, row.bottom - 3f * density)
            drawKey(canvas, paste, "Paste")
            drawKey(canvas, pin, if (item.pinned) "★" else "☆", highlighted = item.pinned)
            drawKey(canvas, delete, "×")
            bounds += KeyBounds(paste, "Paste", onTap = { listener?.onClipboardItemAction(index, ClipboardAction.PASTE) })
            bounds += KeyBounds(pin, "Pin", onTap = { listener?.onClipboardItemAction(index, ClipboardAction.TOGGLE_PIN) })
            bounds += KeyBounds(delete, "Delete", onTap = { listener?.onClipboardItemAction(index, ClipboardAction.DELETE) })
        }
    }

    private fun maxClipboardOffset(): Int {
        val visibleRows = ((height - toolbarHeight - 2 * gap) / (48f * density)).toInt().coerceAtLeast(1)
        return (clipboardItems.size - visibleRows).coerceAtLeast(0)
    }

    private fun drawCenteredLabel(canvas: Canvas, label: String, x: Float, y: Float) {
        paint.color = theme.foreground
        paint.alpha = 180
        paint.textSize = 14f * density
        paint.textAlign = Paint.Align.CENTER
        canvas.drawText(label, x, y, paint)
        paint.alpha = 255
    }

    private fun drawEmojiKeys(canvas: Canvas, top: Float) {
        val emojis = listOf("😀", "😂", "🥹", "😍", "😊", "🙏", "❤️", "👍", "🎉", "🌸", "🇱🇰", "☕", "(╯°□°）╯", "(｡♥‿♥｡)")
        val columns = 5
        val cellWidth = width / columns.toFloat()
        val cellHeight = (height - top - gap) / 4f
        emojis.forEachIndexed { index, emoji ->
            val column = index % columns
            val row = index / columns
            val rect = RectF(column * cellWidth + gap, top + row * cellHeight, (column + 1) * cellWidth - gap, top + (row + 1) * cellHeight - gap)
            drawKey(canvas, rect, emoji)
            bounds += KeyBounds(rect, emoji, value = emoji)
        }
    }

    private fun drawKey(canvas: Canvas, rect: RectF, label: String, highlighted: Boolean = false) {
        paint.color = if (highlighted) theme.keyPressed else theme.keyColor
        paint.style = Paint.Style.FILL
        canvas.drawRoundRect(rect, radius, radius, paint)
        paint.color = theme.foreground
        paint.textAlign = Paint.Align.CENTER
        paint.textSize = when {
            label.length > 8 -> 11f * density
            label.length > 3 -> 13f * density
            else -> 18f * density
        }
        val baseline = rect.centerY() - (paint.ascent() + paint.descent()) / 2
        canvas.drawText(label, rect.centerX(), baseline, paint)
    }

    private fun drawNeonBorder(canvas: Canvas) {
        paint.style = Paint.Style.STROKE
        for (index in neonAlphas.indices) {
            paint.color = theme.accent
            paint.alpha = neonAlphas[index]
            paint.strokeWidth = (7 - index * 1.5f) * density
            val inset = (index * 1.4f + 1f) * density
            canvas.drawRoundRect(inset, inset, width - inset, height - inset, radius, radius, paint)
        }
        paint.alpha = 255
        paint.style = Paint.Style.FILL
    }

    private companion object {
        val neonAlphas = intArrayOf(12, 28, 62, 255)
    }

    private fun drawKeyPreview(canvas: Canvas) {
        val key = downKey ?: return
        val previewText = key.value ?: return
        if (previewText.length != 1) return
        val preview = RectF(key.rect.centerX() - 24f * density, key.rect.top - 48f * density,
            key.rect.centerX() + 24f * density, key.rect.top - 4f * density)
        if (preview.top < toolbarHeight + suggestionHeight) preview.offset(0f, toolbarHeight + suggestionHeight - preview.top)
        canvas.save()
        canvas.scale(0.88f + rippleProgress * 0.12f, 0.88f + rippleProgress * 0.12f, preview.centerX(), preview.centerY())
        paint.color = theme.keyPressed
        canvas.drawRoundRect(preview, radius, radius, paint)
        paint.color = theme.foreground
        paint.textSize = 25f * density
        paint.textAlign = Paint.Align.CENTER
        canvas.drawText(previewText, preview.centerX(), preview.centerY() - (paint.ascent() + paint.descent()) / 2, paint)
        canvas.restore()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x
                downY = event.y
                swipeSteps = 0
                initialClipboardOffset = clipboardScrollOffset
                scrollingClipboard = false
                downKey = bounds.firstOrNull { it.rect.contains(event.x, event.y) }
                rippleX = event.x
                rippleY = event.y
                rippleProgress = 0f
                rippleAnimator?.cancel()
                rippleAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
                    duration = 190L
                    addUpdateListener {
                        rippleProgress = it.animatedValue as Float
                        invalidate()
                    }
                    start()
                }
                invalidate()
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (panel == Panel.CLIPBOARD && abs(event.y - downY) > 10f * density) {
                    scrollingClipboard = true
                    val delta = ((event.y - downY) / (48f * density)).toInt()
                    clipboardScrollOffset = (initialClipboardOffset - delta).coerceIn(0, maxClipboardOffset())
                    invalidate()
                    return true
                }
                val key = downKey
                if (key?.action == Action.BACKSPACE && downX - event.x > 40f * density) {
                    val steps = ((downX - event.x) / (28f * density)).toInt()
                    if (steps > swipeSteps) {
                        listener?.onSwipeDelete(steps - swipeSteps)
                        swipeSteps = steps
                    }
                }
                return true
            }
            MotionEvent.ACTION_UP -> {
                val key = downKey
                if (scrollingClipboard) {
                    downKey = null
                } else if (key?.action == Action.SPACE && abs(event.x - downX) > 30f * density) {
                    listener?.onCursorMove(if (event.x < downX) -1 else 1)
                } else if (key?.action == Action.BACKSPACE && swipeSteps > 0) {
                } else if (key != null && key.rect.contains(event.x, event.y)) {
                    when {
                        key.onTap != null -> key.onTap.invoke()
                        key.suggestionIndex != null -> listener?.onSuggestionSelected(key.suggestionIndex)
                        key.action != null -> listener?.onAction(key.action)
                        key.value != null -> {
                            listener?.onCharacter(key.value)
                            if (shifted) shifted = false
                        }
                    }
                }
                downKey = null
                invalidate()
                performClick()
                return true
            }
            MotionEvent.ACTION_CANCEL -> { downKey = null; scrollingClipboard = false; invalidate(); return true }
        }
        return true
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }
}