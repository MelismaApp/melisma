package com.melisma.app.lyrics.romanize

import com.melisma.app.settings.ChineseReading

/**
 * Whether a song's Chinese is written Cantonese.
 *
 * Only the colloquial kind can be told: 我哋, 嘅, 咗 and 喺 are words Mandarin does not write. Most
 * Cantonese songs are written in standard Chinese and sung in Cantonese, which looks the same as a
 * Mandarin lyric on the page; those are for *This track → Read as*, or a cache server's tag.
 *
 * Built to rather miss a Cantonese song than misread a Mandarin one, like [HokkienDetector].
 */
object CantoneseDetector {

    /** Written by Cantonese and by no other Chinese a lyric is likely to be in. Folded to Simplified. */
    private const val STRONG = "嘅咗喺哋嚟啲嘢噉咁睇谂嗰㗎瞓揾"

    /** Cantonese more often than not, but Hakka and older Hokkien lyrics write them too. */
    private const val WEAK = "唔佢冇乜咩喎"

    private const val MIN_CHARACTERS = 20
    private const val DISTINCT_NEEDED = 2
    private const val MARKERS_NEEDED = 4

    /** "作词 : …", "编曲：…" — credits, in standard Chinese whatever the song is in. */
    private val credit = Regex("^\\s*[^:：\\s]{1,16}\\s*[:：]")

    fun isCantonese(lines: List<String>): Boolean {
        val text = HanFold.fold(lines.filterNot { credit.containsMatchIn(it) }.joinToString("\n"))
        val han = text.filter(HanFold::isHan)
        if (han.length < MIN_CHARACTERS) return false
        val otherScripts = text.count {
            it.isLetter() && !HanFold.isHan(it) && Character.UnicodeScript.of(it.code) != Character.UnicodeScript.LATIN
        }
        if (otherScripts > han.length) return false

        val strong = han.filter { it in STRONG }
        if (strong.toSet().size < DISTINCT_NEEDED) return false
        val markers = strong.length + han.count { it in WEAK }
        // One marker in a hundred characters at the least: a Mandarin song that quotes a line of
        // Cantonese is still a Mandarin song.
        return markers >= maxOf(MARKERS_NEEDED, han.length / 100)
    }
}

/**
 * Which language [lines] of Chinese are in, as far as the page can say: Cantonese or Hokkien where
 * the writing gives it away, Mandarin otherwise.
 *
 * Each detector is asked before its tables: asking whether they are there loads them, which a song
 * that is not in that language should not pay for.
 */
fun detectChineseReading(lines: List<String>): ChineseReading = when {
    CantoneseDetector.isCantonese(lines) && CantoneseWords.isAvailable -> ChineseReading.CANTONESE
    HokkienDetector.isHokkien(lines) && HokkienWords.isAvailable -> ChineseReading.HOKKIEN
    else -> ChineseReading.MANDARIN
}
