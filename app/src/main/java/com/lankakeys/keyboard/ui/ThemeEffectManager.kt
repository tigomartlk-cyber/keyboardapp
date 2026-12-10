package com.lankakeys.keyboard.ui

import android.content.SharedPreferences
import android.graphics.Color

data class KeyboardTheme(
    val key: String,
    val title: String,
    val category: String,
    val backgroundStart: Int,
    val backgroundEnd: Int,
    val keyColor: Int,
    val keyPressed: Int,
    val foreground: Int,
    val accent: Int,
    val neonBorder: Boolean,
    val motion: BackgroundMotion,
    val keyRadiusDp: Float = 7f,
    val backgroundImagePath: String? = null
)

enum class BackgroundMotion { STATIC, BUTTERFLY, ANIMALS, SNOW, AURORA, SPARKLES }

object ThemeEffectManager {
    private val themes = listOf(
        KeyboardTheme("autumn", "Autumn Harvest", "Nature", Color.rgb(126, 67, 45), Color.rgb(190, 117, 62),
            Color.argb(242, 255, 243, 224), Color.rgb(248, 218, 183), Color.rgb(67, 43, 34), Color.rgb(255, 196, 112), false, BackgroundMotion.ANIMALS),
        KeyboardTheme("purple-neon", "Purple Neon", "Neon", Color.rgb(22, 16, 48), Color.rgb(94, 31, 106),
            Color.argb(239, 33, 28, 57), Color.rgb(68, 43, 92), Color.WHITE, Color.rgb(255, 92, 207), true, BackgroundMotion.AURORA),
        KeyboardTheme("teacup-cat", "Teacup Cat", "Cute", Color.rgb(227, 205, 184), Color.rgb(184, 209, 199),
            Color.argb(244, 255, 250, 241), Color.rgb(242, 220, 212), Color.rgb(64, 59, 55), Color.rgb(194, 124, 129), false, BackgroundMotion.ANIMALS),
        KeyboardTheme("avo-cute", "Avo Cute", "Cute", Color.rgb(114, 153, 111), Color.rgb(213, 197, 138),
            Color.argb(244, 248, 251, 229), Color.rgb(222, 237, 199), Color.rgb(47, 67, 45), Color.rgb(238, 166, 113), false, BackgroundMotion.SPARKLES),
        KeyboardTheme("butterfly", "Butterfly Garden", "Nature", Color.rgb(174, 211, 191), Color.rgb(228, 213, 203),
            Color.argb(242, 255, 250, 244), Color.rgb(236, 218, 222), Color.rgb(45, 54, 51), Color.rgb(209, 113, 147), false, BackgroundMotion.BUTTERFLY),
        KeyboardTheme("christmas", "Christmas Snow", "Festive", Color.rgb(107, 34, 47), Color.rgb(23, 80, 65),
            Color.argb(244, 255, 246, 232), Color.rgb(244, 221, 193), Color.rgb(57, 43, 39), Color.rgb(246, 200, 101), false, BackgroundMotion.SNOW),
        KeyboardTheme("dark", "Midnight Minimal", "Minimal", Color.rgb(27, 31, 39), Color.rgb(15, 18, 24),
            Color.argb(246, 48, 54, 64), Color.rgb(71, 81, 91), Color.WHITE, Color.rgb(104, 194, 171), false, BackgroundMotion.STATIC),
        KeyboardTheme("pastel-soft", "Pastel Soft", "Cute", Color.rgb(214, 203, 226), Color.rgb(192, 220, 216),
            Color.argb(244, 255, 251, 246), Color.rgb(238, 220, 229), Color.rgb(58, 52, 65), Color.rgb(137, 113, 168), false, BackgroundMotion.BUTTERFLY)
    )

    fun catalog(): List<KeyboardTheme> = themes
    fun categories(): List<String> = listOf("All / Hot", "Cute", "Neon", "Nature", "Minimal", "Festive")
    fun themesForCategory(category: String): List<KeyboardTheme> = when (category) {
        "All / Hot" -> themes
        else -> themes.filter { it.category == category }
    }

    fun canonicalKey(key: String?): String = when (key) {
        "island", "aurora" -> "butterfly"
        "jade" -> "autumn"
        "midnight" -> "dark"
        "neon", "purple-neon" -> "purple-neon"
        "diy" -> "diy"
        else -> key?.takeIf { candidate -> themes.any { it.key == candidate } } ?: "butterfly"
    }

    fun fromKey(key: String?): KeyboardTheme {
        val canonical = canonicalKey(key)
        if (canonical == "diy") return diyTheme
        return themes.first { it.key == canonical }
    }

    fun fromPreferences(preferences: SharedPreferences): KeyboardTheme {
        val selected = preferences.getString("keyboard_theme", "butterfly")
        if (canonicalKey(selected) != "diy") return fromKey(selected)
        val overlay = when (preferences.getString("diy_overlay", "none")) {
            "snowflakes" -> BackgroundMotion.SNOW
            "butterflies" -> BackgroundMotion.BUTTERFLY
            "neon" -> BackgroundMotion.AURORA
            "sparkles" -> BackgroundMotion.SPARKLES
            else -> BackgroundMotion.STATIC
        }
        val alpha = preferences.getInt("diy_key_opacity", 92).coerceIn(25, 100) * 255 / 100
        val color = preferences.getInt("diy_key_color", Color.rgb(255, 250, 242))
        return diyTheme.copy(
            keyColor = Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color)),
            foreground = preferences.getInt("diy_label_color", Color.rgb(45, 54, 51)),
            motion = overlay,
            keyRadiusDp = preferences.getInt("diy_key_radius", 7).coerceIn(0, 20).toFloat(),
            backgroundImagePath = preferences.getString("diy_background_path", null)
        )
    }

    private val diyTheme = KeyboardTheme(
        "diy", "Your Theme", "Minimal", Color.rgb(50, 79, 75), Color.rgb(31, 42, 52),
        Color.argb(235, 255, 250, 242), Color.rgb(225, 233, 226), Color.rgb(45, 54, 51),
        Color.rgb(209, 113, 147), false, BackgroundMotion.STATIC
    )
}
