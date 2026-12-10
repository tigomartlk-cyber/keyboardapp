package com.lankakeys.keyboard.ime

import android.content.Context
import android.inputmethodservice.InputMethodService
import android.media.AudioManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.KeyEvent
import android.view.Gravity
import android.view.View
import android.view.inputmethod.InputConnection
import android.widget.FrameLayout
import android.widget.Toast
import com.lankakeys.keyboard.core.ClipboardHistoryManager
import com.lankakeys.keyboard.core.FancyFontConverter
import com.lankakeys.keyboard.core.InputLanguage
import com.lankakeys.keyboard.core.SinglishTransliterator
import com.lankakeys.keyboard.ui.KeyboardSurface
import com.lankakeys.keyboard.ui.ThemeEffectManager

class CustomKeyboardService : InputMethodService(), KeyboardSurface.Listener {
    private lateinit var keyboard: KeyboardSurface
    private lateinit var clipboard: ClipboardHistoryManager
    private val transliterator = SinglishTransliterator()
    private var language = InputLanguage.ENGLISH
    private var romanWord = StringBuilder()
    private var selectedCandidate: String? = null
    private var fancyStyle = FancyFontConverter.Style.BOLD
    private var fancyEnabled = false
    private val themePreferenceListener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { preferences, key ->
        if (key in THEME_PREFERENCE_KEYS && ::keyboard.isInitialized) {
            keyboard.applyTheme(
                ThemeEffectManager.fromPreferences(preferences),
                preferences.getString(KEY_THEME, DEFAULT_THEME) ?: DEFAULT_THEME
            )
        }
    }

    override fun onCreate() {
        super.onCreate()
        clipboard = ClipboardHistoryManager(this)
        getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .registerOnSharedPreferenceChangeListener(themePreferenceListener)
    }

    override fun onDestroy() {
        getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .unregisterOnSharedPreferenceChangeListener(themePreferenceListener)
        super.onDestroy()
    }

    override fun onCreateInputView(): View {
        val prefs = getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val theme = ThemeEffectManager.fromPreferences(prefs)
        keyboard = KeyboardSurface(this, theme).apply {
            listener = this@CustomKeyboardService
            selectedThemeKey = theme.key
            selectedLanguage = language
            fancyEnabled = this@CustomKeyboardService.fancyEnabled
            selectedFancyStyle = this@CustomKeyboardService.fancyStyle
        }
        val heightDp = prefs.getInt(KEY_HEIGHT_DP, 270).coerceIn(220, 360)
        val oneHanded = prefs.getBoolean("one_handed", false)
        val widthPx = if (oneHanded) (resources.displayMetrics.widthPixels * 0.82f).toInt()
            else FrameLayout.LayoutParams.MATCH_PARENT
        return FrameLayout(this).apply {
            addView(keyboard, FrameLayout.LayoutParams(
                widthPx,
                (heightDp * resources.displayMetrics.density).toInt(),
                if (oneHanded) Gravity.END or Gravity.BOTTOM else Gravity.BOTTOM
            ))
        }
    }

    override fun onStartInputView(info: android.view.inputmethod.EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        if (::keyboard.isInitialized) keyboard.setAnimationsAllowed(true)
        romanWord.clear()
        selectedCandidate = null
        clipboard.startWatching()
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        if (::keyboard.isInitialized) keyboard.setAnimationsAllowed(false)
        clipboard.stopWatching()
        super.onFinishInputView(finishingInput)
    }

    override fun onCharacter(value: String) {
        feedback()
        keyboard.panel = KeyboardSurface.Panel.KEYS
        when (language) {
            InputLanguage.ENGLISH -> commitEnglish(value)
            InputLanguage.SINGLISH -> updateSinglish(value)
            InputLanguage.WIJESEKARA -> currentInputConnection?.commitText(
                WijesekaraKeyMap.convert(value), 1
            )
        }
        refreshSuggestions()
    }

    override fun onAction(action: KeyboardSurface.Action) {
        feedback()
        when (action) {
            KeyboardSurface.Action.SWITCH_LANGUAGE -> {
                onLanguageSelected(InputLanguage.entries[(language.ordinal + 1) % InputLanguage.entries.size])
            }
            KeyboardSurface.Action.EMOJI -> keyboard.panel = KeyboardSurface.Panel.EMOJI
            KeyboardSurface.Action.CLIPBOARD -> {
                keyboard.panel = KeyboardSurface.Panel.CLIPBOARD
                keyboard.clipboardItems = clipboard.items()
            }
            KeyboardSurface.Action.STYLE -> keyboard.panel = KeyboardSurface.Panel.FONTS
            KeyboardSurface.Action.THEMES -> keyboard.panel = KeyboardSurface.Panel.THEMES
            KeyboardSurface.Action.SHIFT -> keyboard.shifted = !keyboard.shifted
            KeyboardSurface.Action.SPACE -> commitSpace()
            KeyboardSurface.Action.BACKSPACE -> deleteBeforeCursor()
            KeyboardSurface.Action.ENTER -> sendEnter()
            KeyboardSurface.Action.NUMBERS -> keyboard.showNumberRow = !keyboard.showNumberRow
        }
    }

    override fun onSuggestionSelected(index: Int) {
        val candidate = transliterator.candidates(romanWord.toString()).getOrNull(index) ?: return
        val connection = currentInputConnection ?: return
        connection.setComposingText(candidate, 1)
        connection.commitText("$candidate ", 1)
        connection.finishComposingText()
        romanWord.clear()
        selectedCandidate = null
        keyboard.suggestions = emptyList()
    }

    override fun onLanguageSelected(language: InputLanguage) {
        feedback()
        if (this.language == InputLanguage.SINGLISH) commitCurrentComposition()
        currentInputConnection?.finishComposingText()
        this.language = language
        romanWord.clear()
        selectedCandidate = null
        keyboard.selectedLanguage = language
        keyboard.panel = KeyboardSurface.Panel.KEYS
        refreshSuggestions()
    }

    override fun onThemeSelected(themeKey: String) {
        feedback()
        getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString("keyboard_theme", themeKey).apply()
        keyboard.applyTheme(ThemeEffectManager.fromPreferences(getSharedPreferences(PREFS, Context.MODE_PRIVATE)), themeKey)
        keyboard.panel = KeyboardSurface.Panel.KEYS
    }

    override fun onFancyStyleSelected(style: FancyFontConverter.Style?) {
        feedback()
        fancyEnabled = style != null
        keyboard.fancyEnabled = fancyEnabled
        if (style != null) {
            fancyStyle = style
            keyboard.selectedFancyStyle = style
        }
        keyboard.panel = KeyboardSurface.Panel.KEYS
        val message = style?.name?.lowercase()?.replace('_', ' ')?.plus(" text on") ?: "Fancy text off"
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    override fun onWrapperSelected(index: Int) {
        feedback()
        val connection = currentInputConnection ?: return
        val selected = connection.getSelectedText(0)?.toString()
        if (!selected.isNullOrEmpty()) {
            connection.commitText(FancyFontConverter.wrap(selected, index), 1)
        } else {
            val beforeCursor = connection.getTextBeforeCursor(500, 0)?.toString().orEmpty()
            val word = beforeCursor.takeLastWhile { !it.isWhitespace() }
            if (word.isEmpty()) connection.commitText(FancyFontConverter.wrap("text", index), 1)
            else {
                connection.deleteSurroundingText(word.length, 0)
                connection.commitText(FancyFontConverter.wrap(word, index), 1)
            }
        }
        keyboard.panel = KeyboardSurface.Panel.KEYS
    }

    override fun onClipboardItemAction(index: Int, action: KeyboardSurface.ClipboardAction) {
        feedback()
        val item = clipboard.items().getOrNull(index) ?: return
        when (action) {
            KeyboardSurface.ClipboardAction.PASTE -> currentInputConnection?.commitText(item.text, 1)
            KeyboardSurface.ClipboardAction.TOGGLE_PIN -> clipboard.pin(item.id, !item.pinned)
            KeyboardSurface.ClipboardAction.DELETE -> clipboard.delete(item.id)
        }
        keyboard.clipboardItems = clipboard.items()
    }

    override fun onCursorMove(direction: Int) {
        val keyCode = if (direction < 0) KeyEvent.KEYCODE_DPAD_LEFT else KeyEvent.KEYCODE_DPAD_RIGHT
        sendKey(keyCode)
    }

    override fun onSwipeDelete(count: Int) {
        repeat(count.coerceIn(1, 24)) { deleteBeforeCursor() }
    }

    private fun commitEnglish(value: String) {
        val output = if (fancyEnabled && value.length == 1) {
            FancyFontConverter.convert(value, fancyStyle)
        } else value
        currentInputConnection?.commitText(output, 1)
    }

    private fun updateSinglish(value: String) {
        if (value.isEmpty() || value.any { !it.isLetter() }) {
            commitCurrentComposition()
            currentInputConnection?.commitText(value, 1)
            return
        }
        romanWord.append(value.lowercase())
        val options = transliterator.candidates(romanWord.toString())
        selectedCandidate = options.firstOrNull()
        currentInputConnection?.setComposingText(options.firstOrNull().orEmpty(), 1)
        keyboard.suggestions = options
    }

    private fun commitSpace() {
        if (language == InputLanguage.SINGLISH) commitCurrentComposition()
        currentInputConnection?.commitText(" ", 1)
        refreshSuggestions()
    }

    private fun commitCurrentComposition() {
        val connection = currentInputConnection ?: run {
            romanWord.clear()
            selectedCandidate = null
            return
        }
        if (romanWord.isNotEmpty()) {
            connection.setComposingText(selectedCandidate ?: transliterator.transliterate(romanWord.toString()), 1)
            connection.finishComposingText()
            romanWord.clear()
            selectedCandidate = null
        }
    }

    private fun deleteBeforeCursor() {
        if (language == InputLanguage.SINGLISH && romanWord.isNotEmpty()) {
            romanWord.deleteCharAt(romanWord.lastIndex)
            val candidate = transliterator.transliterate(romanWord.toString())
            selectedCandidate = candidate
            currentInputConnection?.setComposingText(candidate, 1)
            keyboard.suggestions = transliterator.candidates(romanWord.toString())
        } else {
            currentInputConnection?.deleteSurroundingText(1, 0)
        }
    }

    private fun sendEnter() {
        commitCurrentComposition()
        val action = currentInputEditorInfo?.imeOptions?.and(android.view.inputmethod.EditorInfo.IME_MASK_ACTION)
        val handled = action != null && action != android.view.inputmethod.EditorInfo.IME_ACTION_NONE &&
            action != android.view.inputmethod.EditorInfo.IME_ACTION_UNSPECIFIED &&
            currentInputConnection?.performEditorAction(action) == true
        if (!handled) currentInputConnection?.commitText("\n", 1)
    }

    private fun sendKey(keyCode: Int) {
        val now = android.os.SystemClock.uptimeMillis()
        currentInputConnection?.sendKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0))
        currentInputConnection?.sendKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0))
    }

    private fun refreshSuggestions() {
        if (::keyboard.isInitialized && keyboard.panel == KeyboardSurface.Panel.KEYS) {
            keyboard.suggestions = if (romanWord.isEmpty()) emptyList()
            else transliterator.candidates(romanWord.toString())
        }
    }

    private fun feedback() {
        val prefs = getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getBoolean(KEY_SOUND, false)) {
            (getSystemService(AUDIO_SERVICE) as AudioManager)
                .playSoundEffect(AudioManager.FX_KEYPRESS_STANDARD, 0.35f)
        }
        val intensity = prefs.getInt(KEY_HAPTIC, 35).coerceIn(0, 100)
        if (intensity == 0) return
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (getSystemService(VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
        } else @Suppress("DEPRECATION") (getSystemService(VIBRATOR_SERVICE) as Vibrator)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator.vibrate(VibrationEffect.createOneShot((4 + intensity / 12).toLong(), (intensity * 2.55f).toInt()))
        } else @Suppress("DEPRECATION") vibrator.vibrate(4)
    }

    companion object {
        private const val PREFS = "keyboard_preferences"
        private const val KEY_THEME = "keyboard_theme"
        private const val DEFAULT_THEME = "butterfly"
        private const val KEY_HEIGHT_DP = "keyboard_height_dp"
        private const val KEY_SOUND = "sound_enabled"
        private const val KEY_HAPTIC = "haptic_intensity"
        private val THEME_PREFERENCE_KEYS = setOf(
            KEY_THEME, "diy_key_opacity", "diy_key_radius", "diy_key_color",
            "diy_label_color", "diy_background_path", "diy_overlay"
        )
    }
}

private object WijesekaraKeyMap {
    private val base = mapOf(
        'q' to "ඹ", 'w' to "ය", 'e' to "ඩ", 'r' to "අ", 't' to "ර",
        'y' to "එ", 'u' to "හ", 'i' to "ම", 'o' to "ස", 'p' to "ද",
        '[' to "ච", ']' to "ඤ", 'a' to "ු", 's' to "ි", 'd' to "ා",
        'f' to "ෙ", 'g' to "ට", 'h' to "්", 'j' to "න", 'k' to "ක",
        'l' to "ත", ';' to "ං", 'z' to "ූ", 'x' to "ී", 'c' to "ැ",
        'v' to "ෑ", 'b' to "බ", 'n' to "ප", 'm' to "ල", ',' to "ග",
        '.' to "ව", '/' to "ෆ"
    )

    private val shifted = mapOf(
        'Q' to "ඖ", 'W' to "ඊ", 'E' to "ඪ", 'R' to "ආ", 'T' to "ඍ",
        'Y' to "ඒ", 'U' to "ශ", 'I' to "ඹ", 'O' to "ෂ", 'P' to "ධ",
        '{' to "ඡ", '}' to "ඥ", 'A' to "උ", 'S' to "ඉ", 'D' to "ආ",
        'F' to "ඒ", 'G' to "ඨ", 'H' to "ඃ", 'J' to "ණ", 'K' to "ඛ",
        'L' to "ථ", ':' to "ඃ", 'Z' to "ඌ", 'X' to "ඊ", 'C' to "ඇ",
        'V' to "ඈ", 'B' to "භ", 'N' to "ඵ", 'M' to "ළ", '<' to "ඝ",
        '>' to "ධ", '?' to "ඵ"
    )

    fun convert(value: String): String = buildString {
        value.forEach { char -> append(shifted[char] ?: base[char.lowercaseChar()] ?: char) }
    }
}