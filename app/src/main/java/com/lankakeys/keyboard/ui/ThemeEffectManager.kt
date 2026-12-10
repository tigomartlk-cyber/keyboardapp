package com.lankakeys.keyboard.ui

import android.content.SharedPreferences
import android.graphics.Color

data class KeyboardTheme(
    val backgroundStart: Int,
    val backgroundEnd: Int,
    val keyColor: Int,
    val keyPressed: Int,
    val foreground: Int,
    val accent: Int,
    val neonBorder: Boolean
)

object ThemeEffectManager {
    fun fromPreferences(preferences: SharedPreferences): KeyboardTheme {
        val theme = preferences.getString("keyboard_theme", "island")
        return when (theme) {
            "jade" -> KeyboardTheme(Color.rgb(12, 72, 81), Color.rgb(27, 128, 112),
                Color.rgb(231, 247, 239), Color.rgb(188, 231, 214), Color.rgb(18, 53, 49), Color.rgb(255, 196, 102), false)
            "midnight" -> KeyboardTheme(Color.rgb(20, 25, 34), Color.rgb(10, 15, 23),
                Color.rgb(42, 51, 65), Color.rgb(55, 96, 91), Color.WHITE, Color.rgb(79, 220, 186), true)
            "neon" -> KeyboardTheme(Color.rgb(20, 12, 28), Color.rgb(9, 15, 26),
                Color.rgb(36, 31, 51), Color.rgb(72, 43, 82), Color.WHITE, Color.rgb(255, 67, 174), true)
            "aurora" -> KeyboardTheme(Color.rgb(11, 67, 84), Color.rgb(112, 62, 94),
                Color.rgb(240, 244, 234), Color.rgb(209, 229, 217), Color.rgb(35, 44, 49), Color.rgb(249, 195, 120), true)
            "light" -> KeyboardTheme(Color.rgb(236, 244, 238), Color.rgb(218, 233, 227),
                Color.WHITE, Color.rgb(208, 229, 219), Color.rgb(29, 42, 40), Color.rgb(23, 107, 91), false)
            else -> KeyboardTheme(Color.rgb(17, 91, 77), Color.rgb(24, 126, 101),
                Color.rgb(247, 248, 238), Color.rgb(221, 239, 226), Color.rgb(25, 47, 42), Color.rgb(246, 190, 96), false)
        }
    }
}