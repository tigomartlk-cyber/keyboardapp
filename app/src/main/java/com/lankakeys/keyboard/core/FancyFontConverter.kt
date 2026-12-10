package com.lankakeys.keyboard.core

import android.graphics.Paint

object FancyFontConverter {
    enum class Style {
        BOLD, ITALIC, BOLD_ITALIC, SCRIPT, BOLD_SCRIPT, GOTHIC, DOUBLE_STRUCK,
        SANS_SERIF, SANS_SERIF_BOLD, SANS_SERIF_ITALIC, SANS_SERIF_BOLD_ITALIC,
        MONOSPACE, BUBBLE, SQUARED, SMALL_CAPS
    }

    private val wrappers = listOf("★·.·´¯`·.·★", "꧁༺", "༻꧂", "『", "』")
    private val glyphCheckPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val glyphAvailability = mutableMapOf<Int, Boolean>()

    fun convert(text: String, style: Style): String = buildString(text.length) {
        var index = 0
        while (index < text.length) {
            val codePoint = text.codePointAt(index)
            appendCodePoint(mappedCodePoint(codePoint, style))
            index += Character.charCount(codePoint)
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

    private fun mappedCodePoint(codePoint: Int, style: Style): Int {
        val candidate = when {
            codePoint in 'A'.code..'Z'.code -> mapUppercase(codePoint, style)
            codePoint in 'a'.code..'z'.code -> mapLowercase(codePoint, style)
            codePoint in '0'.code..'9'.code && style == Style.BUBBLE -> mapBubbleDigit(codePoint)
            else -> codePoint
        }
        return candidate.takeIf(::hasSupportedGlyph) ?: codePoint
    }

    private fun mapUppercase(codePoint: Int, style: Style): Int {
        val offset = codePoint - 'A'.code
        return when (style) {
            Style.BOLD -> 0x1D400 + offset
            Style.ITALIC -> 0x1D434 + offset
            Style.BOLD_ITALIC -> 0x1D468 + offset
            Style.SCRIPT -> scriptUppercase[offset] ?: 0x1D49C + offset
            Style.BOLD_SCRIPT -> 0x1D4D0 + offset
            Style.GOTHIC -> gothicUppercase[offset] ?: 0x1D504 + offset
            Style.DOUBLE_STRUCK -> doubleStruckUppercase[offset] ?: 0x1D538 + offset
            Style.SANS_SERIF -> 0x1D5A0 + offset
            Style.SANS_SERIF_BOLD -> 0x1D5D4 + offset
            Style.SANS_SERIF_ITALIC -> 0x1D608 + offset
            Style.SANS_SERIF_BOLD_ITALIC -> 0x1D63C + offset
            Style.MONOSPACE -> 0x1D670 + offset
            Style.BUBBLE -> 0x24B6 + offset
            Style.SQUARED -> 0x1F130 + offset
            Style.SMALL_CAPS -> codePoint
        }
    }

    private fun mapLowercase(codePoint: Int, style: Style): Int {
        val offset = codePoint - 'a'.code
        return when (style) {
            Style.BOLD -> 0x1D41A + offset
            Style.ITALIC -> 0x1D44E + offset
            Style.BOLD_ITALIC -> 0x1D482 + offset
            Style.SCRIPT -> scriptLowercase[offset] ?: 0x1D4B6 + offset
            Style.BOLD_SCRIPT -> 0x1D4EA + offset
            Style.GOTHIC -> gothicLowercase[offset] ?: 0x1D51E + offset
            Style.DOUBLE_STRUCK -> 0x1D552 + offset
            Style.SANS_SERIF -> 0x1D5BA + offset
            Style.SANS_SERIF_BOLD -> 0x1D5EE + offset
            Style.SANS_SERIF_ITALIC -> 0x1D622 + offset
            Style.SANS_SERIF_BOLD_ITALIC -> 0x1D656 + offset
            Style.MONOSPACE -> 0x1D68A + offset
            Style.BUBBLE -> 0x24D0 + offset
            Style.SQUARED -> 0x1F150 + offset
            Style.SMALL_CAPS -> smallCaps[codePoint] ?: codePoint
        }
    }

    private fun mapBubbleDigit(codePoint: Int): Int = when (codePoint) {
        '0'.code -> 0x24EA
        else -> 0x2460 + codePoint - '1'.code
    }

    private fun isAssignedScalar(codePoint: Int): Boolean =
        Character.isValidCodePoint(codePoint) &&
            codePoint !in 0xD800..0xDFFF &&
            Character.getType(codePoint) != Character.UNASSIGNED.toInt() &&
            Character.getType(codePoint) != Character.SURROGATE.toInt()

    private fun hasSupportedGlyph(codePoint: Int): Boolean {
        if (!isAssignedScalar(codePoint)) return false
        return synchronized(glyphAvailability) {
            glyphAvailability.getOrPut(codePoint) {
                glyphCheckPaint.hasGlyph(String(Character.toChars(codePoint)))
            }
        }
    }

    private val scriptUppercase = mapOf(
        1 to 0x212C, 4 to 0x2130, 5 to 0x2131, 7 to 0x210B, 8 to 0x2110,
        11 to 0x2112, 12 to 0x2133, 17 to 0x211B
    )
    private val scriptLowercase = mapOf(
        4 to 0x212F, 6 to 0x210A, 14 to 0x2134
    )
    private val gothicUppercase = mapOf(2 to 0x212D, 7 to 0x210C, 8 to 0x2111)
    private val gothicLowercase = mapOf(7 to 0x210E)
    private val doubleStruckUppercase = mapOf(
        2 to 0x2102, 7 to 0x210D, 13 to 0x2115, 15 to 0x2119,
        16 to 0x211A, 17 to 0x211D, 25 to 0x2124
    )

    private val smallCaps = mapOf(
        'a'.code to 0x1D00, 'b'.code to 0x0299, 'c'.code to 0x1D04, 'd'.code to 0x1D05,
        'e'.code to 0x1D07, 'f'.code to 0xA730, 'g'.code to 0x0262, 'h'.code to 0x029C,
        'i'.code to 0x026A, 'j'.code to 0x1D0A, 'k'.code to 0x1D0B, 'l'.code to 0x029F,
        'm'.code to 0x1D0D, 'n'.code to 0x0274, 'o'.code to 0x1D0F, 'p'.code to 0x1D18,
        'q'.code to 0xA7AF, 'r'.code to 0x0280, 's'.code to 0xA731, 't'.code to 0x1D1B,
        'u'.code to 0x1D1C, 'v'.code to 0x1D20, 'w'.code to 0x1D21, 'y'.code to 0x028F
    )
}