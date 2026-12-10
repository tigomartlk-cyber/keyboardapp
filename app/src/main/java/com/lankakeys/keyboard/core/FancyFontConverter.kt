package com.lankakeys.keyboard.core

object FancyFontConverter {
    enum class Style { BOLD, ITALIC, BOLD_ITALIC, SCRIPT, BUBBLE, GOTHIC, SMALL_CAPS }

    private val wrappers = listOf("★·.·´¯`·.·★", "꧁༺", "༻꧂", "『", "』")

    fun convert(text: String, style: Style): String = buildString {
        text.forEach { char ->
            val base = char.code
            val mapped = when (style) {
                Style.BOLD -> mapLatin(base, 0x1D400, 0x1D41A)
                Style.ITALIC -> mapLatin(base, 0x1D434, 0x1D44E)
                Style.BOLD_ITALIC -> mapLatin(base, 0x1D468, 0x1D482)
                Style.SCRIPT -> mapLatin(base, 0x1D4D0, 0x1D4EA)
                Style.GOTHIC -> mapLatin(base, 0x1D56C, 0x1D586)
                Style.BUBBLE -> when {
                    char in 'A'..'Z' -> 0x1F130 + (base - 'A'.code)
                    char in 'a'..'z' -> 0x24D0 + (base - 'a'.code)
                    else -> base
                }
                Style.SMALL_CAPS -> when {
                    char in 'a'..'z' -> smallCaps[char] ?: base
                    else -> base
                }
            }
            appendCodePoint(mapped)
        }
    }

    fun wrap(text: String, wrapper: Int = 0): String {
        val safe = wrapper.coerceIn(0, 2)
        return when (safe) {
            0 -> "${wrappers[0]} $text ${wrappers[0]}"
            1 -> "${wrappers[1]}$text${wrappers[2]}"
            else -> "${wrappers[3]}$text${wrappers[4]}"
        }
    }

    private fun mapLatin(code: Int, upperStart: Int, lowerStart: Int): Int = when (code) {
        in 'A'.code..'Z'.code -> upperStart + code - 'A'.code
        in 'a'.code..'z'.code -> lowerStart + code - 'a'.code
        else -> code
    }

    private val smallCaps: Map<Char, Int> = mapOf(
        'a' to 'ᴀ', 'b' to 'ʙ', 'c' to 'ᴄ', 'd' to 'ᴅ', 'e' to 'ᴇ',
        'f' to 'ꜰ', 'g' to 'ɢ', 'h' to 'ʜ', 'i' to 'ɪ', 'j' to 'ᴊ',
        'k' to 'ᴋ', 'l' to 'ʟ', 'm' to 'ᴍ', 'n' to 'ɴ', 'o' to 'ᴏ',
        'p' to 'ᴘ', 'q' to 'ǫ', 'r' to 'ʀ', 's' to 'ꜱ', 't' to 'ᴛ',
        'u' to 'ᴜ', 'v' to 'ᴠ', 'w' to 'ᴡ', 'x' to 'x', 'y' to 'ʏ', 'z' to 'ᴢ'
    ).mapValues { (_, value) -> value.code }
}