package com.lankakeys.keyboard.ui

import android.content.Context
import android.animation.ValueAnimator
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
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
    var showNumberRow = false
        set(value) { field = value; invalidate() }
    var shifted = false
        set(value) { field = value; invalidate() }

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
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
    private val radius = 7f * density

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
        val background = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, width.toFloat(), height.toFloat(),
                theme.backgroundStart, theme.backgroundEnd, Shader.TileMode.CLAMP)
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), background)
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
        invalidate()
    }

    private fun drawToolbar(canvas: Canvas) {
        val languageWidth = width * 0.48f / 3f
        InputLanguage.entries.forEachIndexed { index, language ->
            val rect = RectF(index * languageWidth + gap, gap / 2,
                (index + 1) * languageWidth - gap / 2, toolbarHeight - gap / 2)
            drawKey(canvas, rect, language.shortLabel, highlighted = language == selectedLanguage)
            bounds += KeyBounds(rect, language.shortLabel, onTap = { listener?.onLanguageSelected(language) })
        }
        val tools = listOf(
            Triple("Aa", Panel.FONTS, Action.STYLE),
            Triple("◐", Panel.THEMES, Action.THEMES),
            Triple("▤", Panel.CLIPBOARD, Action.CLIPBOARD),
            Triple("☺", Panel.EMOJI, Action.EMOJI)
        )
        val toolWidth = width * 0.52f / tools.size
        tools.forEachIndexed { index, (label, toolPanel, action) ->
            val left = width * 0.48f + index * toolWidth
            val rect = RectF(left + gap / 2, gap / 2, left + toolWidth - gap / 2, toolbarHeight - gap / 2)
            drawKey(canvas, rect, label, highlighted = panel == toolPanel)
            bounds += KeyBounds(rect, label, action = action, onTap = { listener?.onAction(action) })
        }
    }

    private fun drawSuggestions(canvas: Canvas, top: Float) {
        if (suggestions.isEmpty()) {
            paint.color = theme.foreground
            paint.alpha = 145
            paint.textSize = 12f * density
            paint.textAlign = Paint.Align.CENTER
            canvas.drawText("English   ·   Sinhala   ·   Wijesekara", width / 2f, top + suggestionHeight * 0.68f, paint)
            paint.alpha = 255
            return
        }
        val cell = width / max(1, suggestions.size).toFloat()
        suggestions.take(3).forEachIndexed { index, value ->
            val rect = RectF(index * cell + gap, top + gap / 2, (index + 1) * cell - gap, top + suggestionHeight - gap / 2)
            drawKey(canvas, rect, value, highlighted = index == 0)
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

    private data class PickerChoice(val label: String, val selected: Boolean, val onTap: () -> Unit)

    private fun drawFontPicker(canvas: Canvas) {
        val styles = FancyFontConverter.Style.entries
        val styleLabels = listOf("Bold", "Italic", "Bold Italic", "Script", "Bubble", "Gothic", "Small Caps")
        val choices = listOf(PickerChoice("Text Off", !fancyEnabled) {
            listener?.onFancyStyleSelected(null)
        }) + styles.mapIndexed { index, style ->
            PickerChoice(styleLabels[index], selectedFancyStyle == style) {
                listener?.onFancyStyleSelected(style)
            }
        } + listOf("★ Wrapper", "Floral", "Quote").mapIndexed { index, label ->
            PickerChoice(label, false) { listener?.onWrapperSelected(index) }
        }
        drawPickerGrid(canvas, choices, columns = 3)
    }

    private fun drawThemePicker(canvas: Canvas) {
        val themes = listOf(
            "island" to "Island", "jade" to "Jade", "light" to "Light",
            "midnight" to "Midnight", "neon" to "Neon", "aurora" to "Aurora"
        )
        drawPickerGrid(canvas, themes.map { (key, label) ->
            PickerChoice(label, selectedThemeKey == key) { listener?.onThemeSelected(key) }
        }, columns = 2)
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
            drawKey(canvas, rect, choice.label, highlighted = choice.selected)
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
        listOf(12, 28, 62, 255).forEachIndexed { index, alpha ->
            paint.color = theme.accent
            paint.alpha = alpha
            paint.strokeWidth = (7 - index * 1.5f) * density
            val inset = (index * 1.4f + 1f) * density
            canvas.drawRoundRect(inset, inset, width - inset, height - inset, radius, radius, paint)
        }
        paint.alpha = 255
        paint.style = Paint.Style.FILL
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

    override fun onDetachedFromWindow() {
        rippleAnimator?.cancel()
        rippleAnimator = null
        super.onDetachedFromWindow()
    }
}