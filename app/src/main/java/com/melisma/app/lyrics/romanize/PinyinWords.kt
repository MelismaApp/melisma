package com.melisma.app.lyrics.romanize

import com.melisma.app.util.HanCanonical


/**
 * Pinyin for whole words, because a reading per character is not enough to be right.
 *
 * ICU's `Han-Latin` gives every character one fixed reading with no regard for the word it sits in.
 * Measured over 264,677 words containing a character that has more than one reading, it is wrong for
 * **31,710** of them — 音乐 as `yin le` where it is *yinyue*, 了解 as `le jie` where it is *liaojie*,
 * 地方 as `de fang` where it is *difang*. Those 31,710 are what this table holds, and nothing else:
 * where ICU already agrees with the dictionary there is nothing to store.
 *
 * It also picks up the tone sandhi of 一 and 不, which are rules rather than exceptions but come out
 * of the same lookup: 不要 is *bú yào* and 一起 is *yì qǐ*, neither of which a per-character table can
 * produce.
 *
 * The data is the non-CC-CEDICT half of
 * [phrase-pinyin-data](https://github.com/mozillazg/phrase-pinyin-data) (MIT) — its own `pinyin.txt`,
 * `overwrite.txt`, `di.txt` and the two 汉典 files. Its combined `large_pinyin.txt` folds in
 * CC-CEDICT, which is CC-BY-SA, and an upstream relicence does not travel; those entries are left
 * out rather than relied on. See `docs/ROMANIZATION.md`.
 *
 * The table is in Simplified characters, so a line is looked up folded: 音樂 is 音乐 to it.
 *
 * Held as a classpath resource rather than an asset so it needs no `Context`, which is how Kuromoji's
 * dictionary already arrives. Loaded on the first Chinese line of the session and never on the main
 * thread; 295 KB in the APK, a few megabytes of heap, against the tens of megabytes Kuromoji costs
 * for the same job in Japanese.
 */
object PinyinWords {

    private const val RESOURCE = "/pinyin/words.txt"

    /** The longest word in the table; the segmenter never needs to look further ahead than this. */
    private const val LONGEST_WORD = 14

    /**
     * Two-letter words are longest match's weak spot: 的真 *dí zhēn* read 愛你的真心 as *dí zhēn xīn*. The
     * ones that would take a particle are left out by `tools/pinyin/build_words.py`, which also keys the
     * table folded, as lines are looked up.
     */
    private val table: Map<String, String> by Table { SortedRows.of(PinyinWords::class.java, RESOURCE) }

    /**
     * Characters ICU reads wrongly on their own: 妳 is 你 said to a woman, and ICU has its rare *nǎi*.
     * 著 (着 once folded) depends on the ICU a phone came with, and newer ones have the *zhù* of 著名,
     * which would be 等著 read *děng zhù*. The words it is *zhù* or *zhuó* in are in the table.
     */
    private val single = mapOf('妳' to "nǐ", '着' to "zhe")

    /** Each character by itself, as ICU has it, from U+2E80: the first of a reading's place in [spoken], plus one. */
    private class Chars(val at: ShortArray, val spoken: List<String>)

    private val chars: Chars by Table {
        val at = ShortArray(CHARS_END - CHARS_START)
        val spoken = ArrayList<String>(1 shl 11)
        eachTableRow(PinyinWords::class.java, "/pinyin/chars.txt") { text, start, tab, end ->
            if (tab <= start) return@eachTableRow
            spoken += text.substring(start, tab)
            for (i in tab + 1 until end) {
                val slot = text[i].code - CHARS_START
                if (slot in at.indices) at[slot] = spoken.size.toShort()
            }
        }
        // Where Android's versions disagree, the one a lyric means: dry, sign, clear, overcome, mix.
        for ((char, reading) in listOf('乾' to "gān", '徵' to "zhēng", '瞭' to "liǎo", '剋' to "kè", '摻' to "chān")) {
            spoken += reading
            at[char.code - CHARS_START] = spoken.size.toShort()
        }
        Chars(at, spoken)
    }

    private const val CHARS_START = 0x2E80
    private const val CHARS_END = 0xFB00

    /** How [char] is read by itself, or null for one with no reading. */
    fun alone(char: Char): String? {
        val slot = char.code - CHARS_START
        // A radical that depicts a character is read as it.
        if (slot !in 0 until CHARS_END - CHARS_START) {
            return HanCanonical.of(char.toString()).singleOrNull()?.takeIf { it != char }?.let(::alone)
        }
        return chars.spoken.getOrNull(chars.at[slot] - 1)
    }

    /** The particle reading of each character a lyric almost always means as one. */
    private val particles = mapOf('的' to "de", '了' to "le", '着' to "zhe")

    /** Whether the table loaded at all. A missing resource degrades to ICU rather than failing. */
    val isAvailable: Boolean get() = table.isNotEmpty()

    /**
     * A reading per character of [text], or null where no word covered it.
     *
     * Longest match forward, which is the standard way to segment a script with no spaces and is
     * enough here: the table only holds words ICU gets wrong, so an unmatched stretch is one ICU was
     * already right about. The caller fills those from ICU, so a line is a mix of the two — which is
     * the point, since replacing ICU wholesale would mean shipping a reading for every word in the
     * language rather than the ones that were broken.
     *
     * [fixes] are syllables to use instead, by index.
     */
    fun readings(text: String, fixes: Map<Int, String> = emptyMap()): Array<String?>? {
        val own = tableReadings(text)
        if (fixes.isEmpty()) return own
        val out = own ?: arrayOfNulls(text.length)
        for ((index, syllable) in fixes) out[index] = syllable
        return out
    }

    /** The readings [char] has in words and as a particle, commonest first. */
    fun alternatives(char: Char): List<String> {
        val key = HanFold.fold(char.toString())[0]
        val counts = LinkedHashMap<String, Int>()
        particles[key]?.let { counts[it] = Int.MAX_VALUE }
        single[key]?.let { counts[it] = Int.MAX_VALUE }
        for ((word, reading) in table) {
            val at = word.indexOf(key)
            if (at < 0) continue
            val syllable = reading.split(' ').getOrNull(at) ?: continue
            if (counts[syllable] != Int.MAX_VALUE) counts.merge(syllable, 1, Int::plus)
        }
        return counts.entries.sortedByDescending { it.value }.map { it.key }
    }

    private fun tableReadings(text: String): Array<String?>? {
        val words = table
        if (words.isEmpty() || text.isEmpty()) return null
        val key = HanFold.fold(text)

        val out = arrayOfNulls<String>(key.length)
        var found = false
        var index = 0
        while (index < key.length) {
            var matched = 0
            var size = minOf(LONGEST_WORD, key.length - index)
            while (size >= 2) {
                val reading = words[key.substring(index, index + size)]
                if (reading != null) {
                    val syllables = reading.split(' ')
                    // The generator keeps only entries with one syllable per character, so this
                    // holds; checking anyway, because a malformed line must not shift every reading
                    // after it onto the wrong character.
                    if (syllables.size == size) {
                        for (offset in 0 until size) out[index + offset] = syllables[offset]
                        matched = size
                        found = true
                    }
                    break
                }
                size--
            }
            if (matched == 0) {
                single[key[index]]?.let {
                    out[index] = it
                    found = true
                }
            }
            index += if (matched > 0) matched else 1
        }
        return if (found) out else null
    }
}
