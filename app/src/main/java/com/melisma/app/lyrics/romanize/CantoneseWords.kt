package com.melisma.app.lyrics.romanize

import com.melisma.app.settings.CantoneseSpelling
import java.text.Normalizer

/**
 * Cantonese readings for Chinese text, by word where the word decides.
 *
 * Android's ICU reads Han as Mandarin and has nothing for Cantonese, so both halves are tables: a
 * default syllable per character, and the words, which settle a character with several readings —
 * 音樂 is *jam1 ngok6* where 樂 alone is *lok6* — and say where one word ends so a neighbour cannot
 * take its characters. Built by `tools/cantonese/build_tables.py` from rime-cantonese (CC BY 4.0)
 * and Unihan; see `docs/ROMANIZATION.md`.
 *
 * Stored as Jyutping; [spell] turns a syllable into Yale. Words are keyed folded to Simplified,
 * because the dictionary writes 爲 and 裏 where a lyric writes 為 and 裡, or 为 and 里.
 *
 * Classpath resources, loaded on the first Cantonese line and never on the main thread.
 */
object CantoneseWords {

    private class Tables(val chars: Map<String, String>, val words: Map<String, List<String>?>, val longest: Int)

    private val tables: Tables by lazy { load() }

    private fun lines(resource: String, each: (String) -> Unit) {
        val stream = CantoneseWords::class.java.getResourceAsStream(resource) ?: return
        runCatching { stream.bufferedReader().use { reader -> reader.forEachLine(each) } }
    }

    private fun load(): Tables {
        val chars = HashMap<String, String>(1 shl 16)
        lines("/cantonese/chars.txt") { line ->
            val tab = line.indexOf('\t')
            if (tab > 0 && tab < line.length - 1) chars[line.substring(0, tab)] = line.substring(tab + 1)
        }
        val words = HashMap<String, List<String>?>(1 shl 18)
        var longest = 2
        lines("/cantonese/words.txt") { line ->
            val tab = line.indexOf('\t')
            val word = if (tab < 0) line else line.substring(0, tab)
            if (word.isEmpty()) return@lines
            val reading = if (tab < 0) null else line.substring(tab + 1).split(' ')
            // One syllable per character, or the line is malformed and would shift every reading
            // after it onto the wrong character.
            if (reading != null && reading.size != word.codePointCount(0, word.length)) return@lines
            words[word] = reading
            if (word.length > longest) longest = word.length
        }
        return Tables(chars, words, longest)
    }

    /** Whether the tables loaded at all. Without them a song stays in pinyin rather than failing. */
    val isAvailable: Boolean get() = tables.chars.isNotEmpty()

    /**
     * A Jyutping syllable for each character of [text], at the index the character starts at, or
     * null when nothing in it has a reading. Longest match forward for the words, the character's
     * default for the rest. [fixes] are syllables to use instead, by index.
     */
    fun readings(text: String, fixes: Map<Int, String> = emptyMap()): Array<String?>? {
        val own = tableReadings(text)
        if (fixes.isEmpty()) return own
        val out = own ?: arrayOfNulls(text.length)
        for ((index, syllable) in fixes) out[index] = syllable
        return out
    }

    /** The readings [char] has in the tables, its default first and then the commonest. */
    fun alternatives(char: Char): List<String> {
        val t = tables
        val key = HanFold.fold(char.toString())
        val counts = LinkedHashMap<String, Int>()
        (t.chars[char.toString()] ?: t.chars[key])?.let { counts[it] = Int.MAX_VALUE }
        for ((word, reading) in t.words) {
            val at = word.indexOf(key)
            if (at < 0 || reading == null) continue
            val syllable = reading.getOrNull(word.codePointCount(0, at)) ?: continue
            if (counts[syllable] != Int.MAX_VALUE) counts.merge(syllable, 1, Int::plus)
        }
        return counts.entries.sortedByDescending { it.value }.map { it.key }
    }

    private fun tableReadings(text: String): Array<String?>? {
        val t = tables
        if (t.chars.isEmpty() || text.isEmpty()) return null
        val key = HanFold.fold(text)

        val out = arrayOfNulls<String>(text.length)
        var found = false
        var index = 0
        while (index < text.length) {
            var size = minOf(t.longest, text.length - index)
            var matched = 0
            while (size >= 2) {
                val word = key.substring(index, index + size)
                if (t.words.containsKey(word)) {
                    val reading = t.words[word]
                    var at = index
                    var syllable = 0
                    while (at < index + size) {
                        val width = Character.charCount(text.codePointAt(at))
                        out[at] = reading?.get(syllable) ?: default(text, key, at, width, t)
                        if (out[at] != null) found = true
                        at += width
                        syllable++
                    }
                    matched = size
                    break
                }
                size--
            }
            if (matched > 0) {
                index += matched
                continue
            }
            val width = Character.charCount(text.codePointAt(index))
            default(text, key, index, width, t)?.let {
                out[index] = it
                found = true
            }
            index += width
        }
        return if (found) out else null
    }

    /** The character as written, else as folded: a variant the tables lack reads as its Simplified form. */
    private fun default(text: String, key: String, index: Int, width: Int, t: Tables): String? =
        t.chars[text.substring(index, index + width)] ?: t.chars[key.substring(index, index + width)]

    /**
     * [text] romanized, syllables apart. Anything with no reading is left as it is and in one
     * piece: 2024 stays 2024. Null when nothing has a reading.
     */
    fun romanize(
        text: String,
        spelling: CantoneseSpelling,
        stripTones: Boolean = false,
        fixes: Map<Int, String> = emptyMap(),
    ): String? {
        val byChar = readings(text, fixes) ?: return null
        val out = StringBuilder(text.length * 5)
        var afterReading = false
        var index = 0
        while (index < text.length) {
            val codePoint = text.codePointAt(index)
            val width = Character.charCount(codePoint)
            val reading = byChar[index]
            if (reading != null) {
                if (out.isNotEmpty() && !out.last().isWhitespace() && out.last() !in OPENING) out.append(' ')
                out.append(spell(reading, spelling, stripTones))
            } else {
                if (afterReading && Character.isLetterOrDigit(codePoint)) out.append(' ')
                out.append(text, index, index + width)
            }
            afterReading = reading != null
            index += width
        }
        return out.toString()
    }

    /** What a reading follows without a space. */
    private const val OPENING = "([{「『（【《“‘"

    /** A Jyutping syllable as [spelling] writes it, with or without its tone. */
    fun spell(jyutping: String, spelling: CantoneseSpelling, stripTones: Boolean = false): String {
        val tone = jyutping.last().digitToIntOrNull()?.takeIf { it in 1..6 } ?: return jyutping
        val base = jyutping.dropLast(1)
        return when (spelling) {
            CantoneseSpelling.JYUTPING -> if (stripTones) base else jyutping
            CantoneseSpelling.YALE -> yale(base, if (stripTones) null else tone)
        }
    }

    private val initials = listOf("ng", "gw", "kw", "b", "p", "m", "f", "d", "t", "n", "l", "g", "k", "h", "w", "z", "c", "s", "j")
    private val codas = listOf("ng", "m", "n", "p", "t", "k")

    /**
     * Yale for a toneless Jyutping syllable. The low tones (4 to 6) are an *h* after the vowels, and
     * the contour a mark on the first of them: *nei5* is *néih*, *jan4* is *yàhn*, *sik6* is *sihk*.
     */
    private fun yale(base: String, tone: Int?): String {
        val mark = when (tone) {
            1 -> "\u0304"
            2, 5 -> "\u0301"
            4 -> "\u0300"
            else -> ""
        }
        val low = if (tone != null && tone >= 4) "h" else ""

        // 唔 and 五: a nasal on its own, which carries the tone itself.
        if (base == "m" || base == "ng") {
            return Normalizer.normalize(base.take(1) + mark + base.drop(1) + low, Normalizer.Form.NFC)
        }

        val initial = initials.firstOrNull { base.startsWith(it) && base.length > it.length }.orEmpty()
        val rest = base.substring(initial.length)
        val coda = codas.firstOrNull { rest.endsWith(it) && rest.length > it.length }.orEmpty()
        val nucleus = rest.dropLast(coda.length)

        val vowels = when {
            nucleus == "aa" && coda.isEmpty() -> "a"
            else -> nucleus.replace("oe", "eu").replace("eo", "eu")
        }
        val onset = when (initial) {
            "z" -> "j"
            "c" -> "ch"
            // 月 is yuht, not yyuht: the y of yu is the only one written.
            "j" -> if (vowels.startsWith("yu")) "" else "y"
            else -> initial
        }
        val at = vowels.indexOfFirst { it in "aeiou" }
        if (at < 0) return onset + vowels + low + coda
        val marked = vowels.substring(0, at + 1) + mark + vowels.substring(at + 1)
        return Normalizer.normalize(onset + marked + low + coda, Normalizer.Form.NFC)
    }
}
