package com.lankakeys.keyboard.ui

import android.content.SharedPreferences
import android.graphics.Color

data class KeyboardTheme(
    val key: String,
    val title: String,
    val backgroundStart: Int,
    val backgroundEnd: Int,
    val keyColor: Int,
    val keyPressed: Int,
    val foreground: Int,
    val accent: Int,
    val neonBorder: Boolean,
    val motion: BackgroundMotion
)

enum class BackgroundMotion { STATIC, BUTTERFLY, ANIMALS, SNOW, AURORA }

object ThemeEffectManager {
    private val themes = listOf(
        KeyboardTheme("butterfly", "Butterfly Garden", Color.rgb(174, 211, 191), Color.rgb(228, 213, 203),
            Color.argb(239, 255, 250, 244), Color.rgb(236, 218, 222), Color.rgb(45, 54, 51), Color.rgb(209, 113, 147), false, BackgroundMotion.BUTTERFLY),
        KeyboardTheme("animals", "Cute Animals", Color.rgb(177, 129, 83), Color.rgb(94, 139, 103),
            Color.argb(242, 255, 244, 224), Color.rgb(244, 216, 177), Color.rgb(60, 49, 39), Color.rgb(244, 192, 93), false, BackgroundMotion.ANIMALS),
        KeyboardTheme("christmas", "Christmas Snow", Color.rgb(107, 34, 47), Color.rgb(23, 80, 65),
            Color.argb(242, 255, 246, 232), Color.rgb(244, 221, 193), Color.rgb(57, 43, 39), Color.rgb(246, 200, 101), false, BackgroundMotion.SNOW),
        KeyboardTheme("neon", "Cyber Neon", Color.rgb(11, 19, 39), Color.rgb(51, 24, 58),
            Color.argb(238, 30, 36, 57), Color.rgb(59, 48, 80), Color.WHITE, Color.rgb(68, 238, 213), true, BackgroundMotion.AURORA),
        KeyboardTheme("dark", "Classic Dark", Color.rgb(27, 31, 39), Color.rgb(15, 18, 24),
            Color.argb(244, 48, 54, 64), Color.rgb(71, 81, 91), Color.WHITE, Color.rgb(104, 194, 171), false, BackgroundMotion.STATIC),
        KeyboardTheme("light", "Clean Light", Color.rgb(224, 238, 231), Color.rgb(200, 220, 213),
            Color.argb(245, 255, 255, 252), Color.rgb(215, 234, 224), Color.rgb(31, 46, 41), Color.rgb(23, 107, 91), false, BackgroundMotion.STATIC)
    )

    fun catalog(): List<KeyboardTheme> = themes

    fun canonicalKey(key: String?): String = when (key) {
        "island" -> "butterfly"
        "jade" -> "animals"
        "midnight" -> "dark"
        "aurora" -> "neon"
        else -> key?.takeIf { candidate -> themes.any { it.key == candidate } } ?: "butterfly"
    }

    fun fromKey(key: String?): KeyboardTheme {
        val canonical = canonicalKey(key)
        return themes.first { it.key == canonical }
    }

    fun fromPreferences(preferences: SharedPreferences): KeyboardTheme =
        fromKey(preferences.getString("keyboard_theme", "butterfly"))
}
