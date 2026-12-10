package com.lankakeys.keyboard.core

enum class InputLanguage(val shortLabel: String) {
    ENGLISH("EN"), SINGLISH("සිං"), WIJESEKARA("විජේ")
}

class SinglishTransliterator {
    private val consonants = linkedMapOf(
        "ksh" to "ක්ෂ", "shr" to "ශ්‍ර", "sri" to "ශ්‍රී", "kri" to "ක්‍රි",
        "kh" to "ඛ", "gh" to "ඝ", "ch" to "ච", "sh" to "ශ", "th" to "ත",
        "dh" to "ධ", "ph" to "ඵ", "bh" to "භ", "lh" to "ළ", "ng" to "ඟ",
        "gn" to "ඥ", "ny" to "ඤ", "nd" to "ඳ", "mb" to "ඹ",
        "k" to "ක", "g" to "ග", "c" to "ච", "j" to "ජ", "t" to "ට",
        "d" to "ද", "n" to "න", "p" to "ප", "b" to "බ", "m" to "ම",
        "y" to "ය", "r" to "ර", "l" to "ල", "v" to "ව", "w" to "ව",
        "s" to "ස", "h" to "හ", "f" to "ෆ", "q" to "ක", "x" to "ක්ස"
    )

    private val vowelSigns = linkedMapOf(
        "aae" to "ෑ", "aee" to "ෑ", "aa" to "ා", "ae" to "ැ",
        "ii" to "ී", "ee" to "ේ", "uu" to "ූ", "oo" to "ෝ",
        "ou" to "ෞ", "au" to "ෞ", "ai" to "ෛ", "ruu" to "ෲ", "ru" to "ෘ",
        "a" to "", "i" to "ි", "u" to "ු", "e" to "ෙ", "o" to "ො"
    )

    private val independentVowels = mapOf(
        "aae" to "ඈ", "aee" to "ඈ", "aa" to "ආ", "ae" to "ඇ",
        "ii" to "ඊ", "ee" to "ඒ", "uu" to "ඌ", "oo" to "ඕ",
        "ou" to "ඖ", "au" to "ඖ", "ai" to "ඓ", "ruu" to "ඎ", "ru" to "ඍ",
        "a" to "අ", "i" to "ඉ", "u" to "උ", "e" to "එ", "o" to "ඔ"
    )

    private val consonantTokens = consonants.keys.sortedByDescending(String::length)
    private val vowelTokens = vowelSigns.keys.sortedByDescending(String::length)
    private val virama = "්"

    private val words = linkedMapOf(
        "amma" to listOf("අම්මා", "අම්ම"), "ammi" to listOf("අම්මි"),
        "thaththa" to listOf("තාත්තා", "තාත්ත"), "thatha" to listOf("තාත්තා"),
        "ayya" to listOf("අයියා", "අය්යා"), "akka" to listOf("අක්කා", "අක්ක"),
        "nangi" to listOf("නංගි"), "malli" to listOf("මල්ලි"),
        "mama" to listOf("මම"), "api" to listOf("අපි"), "oba" to listOf("ඔබ"),
        "oya" to listOf("ඔයා"), "oyata" to listOf("ඔයාට"), "oyala" to listOf("ඔයාලා"),
        "kohomada" to listOf("කොහොමද"), "kohomadha" to listOf("කොහොමද"),
        "mokakda" to listOf("මොකක්ද"), "monawada" to listOf("මොනවාද"),
        "ayubowan" to listOf("ආයුබෝවන්"), "sinhala" to listOf("සිංහල"),
        "srilanka" to listOf("ශ්‍රී ලංකා"), "sri lanka" to listOf("ශ්‍රී ලංකා"),
        "istuti" to listOf("ස්තුතියි", "ඉස්තුති"), "sthuthi" to listOf("ස්තුතියි"),
        "bohoma" to listOf("බොහොම"), "hari" to listOf("හරි"),
        "hariyata" to listOf("හරියට"), "nae" to listOf("නෑ"), "ne" to listOf("නේ"),
        "watura" to listOf("වතුර"), "gedara" to listOf("ගෙදර"),
        "kanna" to listOf("කන්න"), "bonna" to listOf("බොන්න"),
        "lassanai" to listOf("ලස්සනයි"), "lassanayi" to listOf("ලස්සනයි"),
        "ada" to listOf("අද"), "heta" to listOf("හෙට"), "kaema" to listOf("කෑම"),
        "bath" to listOf("බත්"), "paana" to listOf("පාන්"), "rata" to listOf("රට"),
        "lanka" to listOf("ලංකා"), "mage" to listOf("මගේ"), "suba" to listOf("සුබ"),
        "dawasak" to listOf("දවසක්"), "karanna" to listOf("කරන්න"),
        "denna" to listOf("දෙන්න"), "ganna" to listOf("ගන්න"), "ehema" to listOf("එහෙම"),
        "kiyada" to listOf("කීයද"), "enawa" to listOf("එනවා"), "yanawa" to listOf("යනවා"),
        "inne" to listOf("ඉන්නේ"), "podi" to listOf("පොඩි"), "loku" to listOf("ලොකු"),
        "pin" to listOf("පින්"), "koheda" to listOf("කොහෙද"), "eka" to listOf("එක"),
        "ekka" to listOf("එක්ක"), "mata" to listOf("මට"), "oyage" to listOf("ඔයාගේ"),
        "neda" to listOf("නේද"), "kri" to listOf("ක්‍රි"), "sri" to listOf("ශ්‍රී")
    )

    fun candidates(input: String): List<String> {
        val normalized = input.trim().lowercase()
        if (normalized.isEmpty()) return emptyList()
        val exact = words[normalized].orEmpty()
        val prefix = words.entries.asSequence()
            .filter { (roman, _) -> roman.startsWith(normalized) && roman != normalized }
            .take(8)
            .flatMap { it.value.asSequence() }
            .toList()
        val generated = transliterate(input)
        return (exact + listOf(generated) + prefix).distinct().take(MAX_CANDIDATES)
    }

    fun transliterate(input: String): String {
        if (input.isEmpty()) return ""
        val output = StringBuilder(input.length * 2)
        val parts = Regex("[A-Za-z]+|[^A-Za-z]+")
        parts.findAll(input).forEach { match ->
            val part = match.value
            if (part.firstOrNull()?.isAsciiLetter() == true) {
                val normalized = part.lowercase()
                val known = words[normalized]?.firstOrNull()
                output.append(known ?: transliterateWord(normalized))
            } else {
                output.append(part)
            }
        }
        return applySinhalaJoiners(output.toString())
    }

    private fun transliterateWord(text: String): String {
        val output = StringBuilder(text.length * 2)
        var index = 0
        var pendingConsonant: String? = null

        while (index < text.length) {
            val consonant = consonantTokens.firstOrNull { text.startsWith(it, index) }
            val vowel = vowelTokens.firstOrNull { text.startsWith(it, index) }
            if (consonant != null && (vowel == null || consonant.length >= vowel.length)) {
                if (pendingConsonant != null) output.append(pendingConsonant).append(virama)
                pendingConsonant = consonants.getValue(consonant)
                index += consonant.length
                continue
            }
            if (vowel != null) {
                val sign = vowelSigns.getValue(vowel)
                if (pendingConsonant == null) {
                    output.append(independentVowels.getValue(vowel))
                } else {
                    output.append(pendingConsonant).append(sign)
                    pendingConsonant = null
                }
                index += vowel.length
                continue
            }

            if (pendingConsonant != null) {
                output.append(pendingConsonant)
                pendingConsonant = null
            }
            output.append(text[index])
            index++
        }
        pendingConsonant?.let(output::append)
        return output.toString()
    }

    private fun applySinhalaJoiners(text: String): String = text
        .replace("${virama}ර", "${virama}\u200Dර")
        .replace("${virama}ය", "${virama}\u200Dය")

    private fun Char.isAsciiLetter(): Boolean = this in 'A'..'Z' || this in 'a'..'z'

    companion object {
        const val MAX_CANDIDATES = 3
    }
}