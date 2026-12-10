package com.lankakeys.keyboard.core

enum class InputLanguage(val shortLabel: String) {
    ENGLISH("EN"), SINGLISH("සිං"), WIJESEKARA("විජ")
}

class SinglishTransliterator {
    private val consonants = mapOf(
        "ksh" to "ක්ෂ", "shr" to "ශ්‍ර", "kh" to "ඛ", "gh" to "ඝ",
        "ch" to "ච", "sh" to "ශ", "th" to "ත", "dh" to "ධ",
        "ph" to "ඵ", "bh" to "භ", "lh" to "ළ", "ng" to "ඟ",
        "ny" to "ඤ", "gn" to "ඥ", "nd" to "ඳ", "mb" to "ඹ",
        "k" to "ක", "g" to "ග", "c" to "ච", "j" to "ජ", "t" to "ට",
        "d" to "ඩ", "n" to "න", "p" to "ප", "b" to "බ", "m" to "ම",
        "y" to "ය", "r" to "ර", "l" to "ල", "v" to "ව", "w" to "ව",
        "s" to "ස", "h" to "හ", "f" to "ෆ", "q" to "ක", "x" to "ක්ස"
    )
    private val vowels = mapOf(
        "aee" to "ෑ", "aa" to "ා", "ae" to "ෑ", "ii" to "ී", "ee" to "ේ",
        "uu" to "ූ", "oo" to "ෝ", "ai" to "ෛ", "au" to "ෞ", "ruu" to "ෲ",
        "ru" to "ෘ", "a" to "", "i" to "ි", "e" to "ෙ", "u" to "ු", "o" to "ො"
    )
    private val independentVowels = mapOf(
        "aee" to "ඈ", "aa" to "ආ", "ae" to "ඇ", "ii" to "ඊ", "ee" to "ඒ",
        "uu" to "ඌ", "oo" to "ඕ", "ai" to "ඓ", "au" to "ඖ", "ruu" to "ඎ",
        "ru" to "ඍ", "a" to "අ", "i" to "ඉ", "e" to "එ", "u" to "උ", "o" to "ඔ"
    )
    private val virama = "්"
    private val consonantTokens = consonants.keys.sortedByDescending(String::length)
    private val vowelTokens = vowels.keys.sortedByDescending(String::length)
    private val wordLexicon = linkedMapOf(
        "amma" to "අම්මා", "thaththa" to "තාත්තා", "ayya" to "අයියා", "akka" to "අක්කා",
        "nangi" to "නංගි", "malli" to "මල්ලි", "mama" to "මම", "api" to "අපි",
        "oba" to "ඔබ", "oya" to "ඔයා", "oyata" to "ඔයාට", "oyala" to "ඔයාලා",
        "kohomada" to "කොහොමද", "mokakda" to "මොකක්ද", "monawada" to "මොනවාද",
        "ayubowan" to "ආයුබෝවන්", "sinhala" to "සිංහල", "srilanka" to "ශ්‍රී ලංකා",
        "istuti" to "ස්තුතියි", "sthuthi" to "ස්තුතියි", "bohoma" to "බොහොම",
        "hari" to "හරි", "hariyata" to "හරියට", "nae" to "නෑ", "ne" to "නේ",
        "watura" to "වතුර", "gedara" to "ගෙදර", "kanna" to "කන්න", "bonna" to "බොන්න",
        "lassanai" to "ලස්සනයි", "ada" to "අද", "heta" to "හෙට", "kaema" to "කෑම",
        "bath" to "බත්", "paana" to "පාන්", "rata" to "රට", "lanka" to "ලංකා",
        "mage" to "මගේ", "suba" to "සුබ", "dawasak" to "දවසක්", "karanna" to "කරන්න",
        "denna" to "දෙන්න", "ganna" to "ගන්න", "ehema" to "එහෙම", "kiyada" to "කීයද",
        "enawa" to "එනවා", "yanawa" to "යනවා", "inne" to "ඉන්නේ", "podi" to "පොඩි",
        "loku" to "ලොකු", "pin" to "පින්", "koheda" to "කොහෙද", "eka" to "එක",
        "ekka" to "එක්ක", "mata" to "මට", "oyage" to "ඔයාගේ", "neda" to "නේද"
    )

    fun candidates(input: String): List<String> {
        if (input.isBlank()) return emptyList()
        val normalized = input.lowercase()
        val primary = wordLexicon[normalized] ?: transliterate(input)
        val completions = wordLexicon.entries.asSequence()
            .filter { it.key != normalized && it.key.startsWith(normalized) }
            .map { it.value }
            .toList()
        return (listOf(primary) + completions).distinct().take(3)
    }

    fun transliterate(input: String): String {
        val output = StringBuilder()
        Regex("[A-Za-z]+|[^A-Za-z]+").findAll(input).forEach { match ->
            val part = match.value
            if (part.all(Char::isLetter) && part.any(Char::isLetter)) {
                val normalized = part.lowercase()
                output.append(wordLexicon[normalized] ?: transliterateWord(normalized))
            } else output.append(part)
        }
        return applySinhalaJoiners(output.toString())
    }

    private fun transliterateWord(text: String): String {
        val output = StringBuilder()
        var index = 0
        var pendingConsonant: String? = null

        while (index < text.length) {
            val consonantToken = consonantTokens.firstOrNull { text.startsWith(it, index) }
            val vowelToken = vowelTokens.firstOrNull { text.startsWith(it, index) }
            if (consonantToken != null && (vowelToken == null || consonantToken.length >= vowelToken.length)) {
                val next = consonants.getValue(consonantToken)
                if (pendingConsonant != null) output.append(pendingConsonant).append(virama)
                pendingConsonant = next
                index += consonantToken.length
                continue
            }
            if (vowelToken != null) {
                val vowel = vowels.getValue(vowelToken)
                if (pendingConsonant != null) {
                    output.append(pendingConsonant).append(vowel)
                    pendingConsonant = null
                } else output.append(independentVowels.getValue(vowelToken))
                index += vowelToken.length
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
}