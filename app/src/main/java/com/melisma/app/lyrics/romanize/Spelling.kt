package com.melisma.app.lyrics.romanize

import com.melisma.app.lyrics.SpokenLanguage
import java.text.Normalizer

/**
 * Turns a reading someone typed into the way that language's readings are stored: tone marks for
 * pinyin and Tâi-lô, a number for Jyutping, hiragana for Japanese (see [Kana]). *liao3* and *liǎo* are the same answer, and the first is
 * the one a phone keyboard can type.
 */
internal object Spelling {

    /** [typed] with one syllable for each of [count] characters, or null when it cannot be read as that. */
    fun parse(typed: String, language: SpokenLanguage, count: Int): String? {
        if (language == SpokenLanguage.JAPANESE) return Kana.parse(typed)
        val syllables = Normalizer.normalize(typed.trim().lowercase(), Normalizer.Form.NFC)
            .split(' ', '-', '\'').filter { it.isNotEmpty() }
        if (syllables.size != count) return null
        val out = syllables.map { syllable ->
            when (language) {
                SpokenLanguage.CANTONESE -> syllable.takeIf { jyutping.matches(it) }
                SpokenLanguage.HOKKIEN -> marked(syllable, TAILO, ::tailoVowel)
                else -> marked(syllable.replace("u:", "ü").replace('v', 'ü'), PINYIN, ::pinyinVowel)
            } ?: return null
        }
        return out.joinToString(" ")
    }

    private val jyutping = Regex("[a-z]{1,6}[1-6]")

    private val PINYIN = mapOf(1 to '\u0304', 2 to '\u0301', 3 to '\u030c', 4 to '\u0300', 5 to null)
    private val TAILO = mapOf(
        1 to null, 2 to '\u0301', 3 to '\u0300', 4 to null, 5 to '\u0302', 6 to '\u030c', 7 to '\u0304', 8 to '\u030d', 9 to '\u030b',
    )

    private fun marked(syllable: String, tones: Map<Int, Char?>, vowel: (String) -> Int): String? {
        val tone = syllable.last().digitToIntOrNull()
        val letters = if (tone == null) syllable else syllable.dropLast(1)
        val plain = Normalizer.normalize(letters, Normalizer.Form.NFD).filterNot { it in tones.values }
        if (plain.isEmpty() || Normalizer.normalize(plain, Normalizer.Form.NFC).any { it !in 'a'..'z' && it != 'ü' && it != '\u0358' }) return null
        // Already marked, or a tone that has no mark.
        if (tone == null) return letters
        if (tone !in tones || plain.length != Normalizer.normalize(letters, Normalizer.Form.NFD).length) return null
        val mark = tones[tone] ?: return letters
        val at = vowel(letters).takeIf { it >= 0 } ?: return null
        return Normalizer.normalize(letters.substring(0, at + 1) + mark + letters.substring(at + 1), Normalizer.Form.NFC)
    }

    /** a or e, the o of ou, and otherwise the last vowel. */
    private fun pinyinVowel(syllable: String): Int {
        syllable.indexOfFirst { it == 'a' || it == 'e' }.takeIf { it >= 0 }?.let { return it }
        syllable.indexOf("ou").takeIf { it >= 0 }?.let { return it }
        return syllable.indexOfLast { it in "iouü" }.takeIf { it >= 0 } ?: syllable.indexOfFirst { it in "mn" }
    }

    /** a, then oo's first, then e or o, then the last of i and u; a syllabic m or ng carries its own. */
    private fun tailoVowel(syllable: String): Int {
        for (vowel in listOf("a", "oo", "e", "o")) {
            syllable.indexOf(vowel).takeIf { it >= 0 }?.let { return it }
        }
        return syllable.indexOfLast { it == 'i' || it == 'u' }.takeIf { it >= 0 } ?: syllable.indexOfFirst { it in "mn" }
    }
}
