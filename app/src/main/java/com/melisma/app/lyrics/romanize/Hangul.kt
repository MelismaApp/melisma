package com.melisma.app.lyrics.romanize

/**
 * Korean in the Revised Romanization, the spelling a reader expects.
 *
 * Android's ICU has `Hangul-Latin`, but that is a *transliteration*: reversible, letter for letter,
 * and not what anyone writes. It gave 좋아 as `joh-a` where it is read *joa*, 같이 as `gat-i` where
 * it is *gachi*, and 사랑해 as `salanghae` — ㄹ is `l` to it always, where it is `r` at the start of
 * a syllable. Its syllable hyphens also land inside words.
 *
 * What makes this more than a table is that a syllable's spelling depends on the next one: the
 * consonant closing 좋 is silent because 아 opens with a vowel, and the ㅌ closing 같 is read with
 * the ㅣ that follows it. So a line is read whole and each syllable then takes its own piece, the
 * way the Chinese word tables are read here.
 *
 * Implemented from the Revised Romanization's own rules: linking across a syllable boundary,
 * palatalization of ㄷ and ㅌ before ㅣ, nasalization before ㄴ and ㅁ, the ㄹ and ㄴ assimilations,
 * and aspiration after a final ㅎ. Not implemented: tensing, which the Romanization does not write
 * either; the noun exception that keeps 묵호 as *Mukho*, since nothing here can tell a noun; vowel
 * length, which nothing writes; and which consonant of a two-part close is sounded before another
 * consonant beyond the two regular cases below, which is irregular. Nor does the context reach into
 * a line whose syllables are read by the Hokkien or Cantonese path, or one that arrives with some
 * syllables already romanized, where Korean is read a syllable at a time. Whether ㄴ meeting ㄹ is read
 * *ll* or *nn* — 신라 is *Silla*, 생산량 *saengsannyang* — depends on where the words were joined,
 * which the text does not say; the regular *ll* is what is written. A jamo standing on its own is
 * left for ICU, which still reads those.
 */
internal object Hangul {

    private const val FIRST = 0xAC00
    private const val LAST = 0xD7A3
    private const val MEDIALS = 21
    private const val FINALS = 28

    /** The initial consonants, as the Romanization writes them at the start of a syllable. */
    private val ONSETS = listOf(
        "g", "kk", "n", "d", "tt", "r", "m", "b", "pp", "s",
        "ss", "", "j", "jj", "ch", "k", "t", "p", "h",
    )

    private val VOWELS = listOf(
        "a", "ae", "ya", "yae", "eo", "e", "yeo", "ye", "o", "wa",
        "wae", "oe", "yo", "u", "wo", "we", "wi", "yu", "eu", "ui", "i",
    )

    /** The final consonants, as they are written when the syllable closes on them. */
    private val CODAS = listOf(
        "", "k", "k", "k", "n", "n", "n", "t", "l", "k",
        "m", "l", "t", "t", "p", "l", "m", "p", "p", "t",
        "t", "ng", "t", "t", "k", "t", "p", "t",
    )

    /**
     * What a final does when the next syllable opens with a vowel: what stays behind, and what
     * moves across to begin it. A two-consonant final splits, one part each way.
     *
     * ㅇ is absent on purpose — it stays put, which is why 강아지 is *gangaji*. An ㅎ disappears and
     * lets whatever shares the close move instead: 좋아 is *joa*, 싫어 *sireo*, 많아 *mana*.
     */
    private val LINKED: Map<Int, Pair<String, String>> = mapOf(
        1 to ("" to "g"), 2 to ("" to "kk"), 3 to ("k" to "s"),
        4 to ("" to "n"), 5 to ("n" to "j"), 6 to ("" to "n"),
        7 to ("" to "d"), 8 to ("" to "r"),
        9 to ("l" to "g"), 10 to ("l" to "m"), 11 to ("l" to "b"), 12 to ("l" to "s"),
        13 to ("l" to "t"), 14 to ("l" to "p"), 15 to ("" to "r"),
        16 to ("" to "m"), 17 to ("" to "b"), 18 to ("p" to "s"),
        19 to ("" to "s"), 20 to ("" to "ss"),
        22 to ("" to "j"), 23 to ("" to "ch"), 24 to ("" to "k"),
        25 to ("" to "t"), 26 to ("" to "p"), 27 to ("" to ""),
    )

    /** Finals read as a ㄱ sound, which becomes ㅇ before a nasal: 한국말 is *Hangungmal*. */
    private val K_FINALS = setOf(1, 2, 3, 9, 24)

    /** Finals read as a ㄷ sound. */
    private val T_FINALS = setOf(7, 12, 13, 19, 20, 22, 23, 25, 27)

    /** Finals read as a ㅂ sound. */
    private val P_FINALS = setOf(11, 14, 17, 18, 26)

    /** Finals carrying an ㅎ, and what is left of them once it has aspirated what follows. */
    private val H_FINALS = mapOf(6 to "n", 15 to "l", 27 to "")

    /**
     * What an ㅎ at the close turns the next syllable's opening into: 좋고 is *joko*.
     *
     * ㅅ is here because the ㅎ disappears before it as well, leaving the plain `s` the
     * Romanization writes: 좋습니다 is *joseumnida*, not *jotseumnida*.
     */
    private val ASPIRATED = mapOf(0 to "k", 3 to "t", 9 to "s", 12 to "ch")

    /** And what an ㅎ opening the next syllable turns this one's close into: 잡혀 is *japyeo*. */
    private val ASPIRATED_BY_H = mapOf(1 to "k", 7 to "t", 17 to "p", 22 to "ch")

    private const val ONSET_N = 2
    private const val ONSET_R = 5
    private const val ONSET_M = 6
    private const val ONSET_VOWEL = 11
    private const val FINAL_N = 4
    private const val FINAL_L = 8
    private const val FINAL_M = 16
    private const val FINAL_NG = 21

    /** ㅀ: an ㄹ closing with an ㅎ behind it, which behaves as ㄹ for the assimilations. */
    private const val FINAL_LH = 15

    /** ㄺ, written `k` on its own but read as its ㄹ before a ㄱ: 읽고 is *ilgo*. */
    private const val FINAL_LK = 9

    private const val ONSET_G = 0
    private const val ONSET_H = 18
    private const val MEDIAL_I = 20

    private fun isSyllable(char: Char) = char.code in FIRST..LAST

    private class Block(val onset: Int, val medial: Int, val final: Int) {
        var coda: String = CODAS[final]
        var head: String = ONSETS[onset]
        val vowel: String get() = VOWELS[medial]
        fun piece() = head + vowel + coda
    }

    private fun decompose(char: Char): Block {
        val index = char.code - FIRST
        return Block(
            onset = index / (MEDIALS * FINALS),
            medial = (index / FINALS) % MEDIALS,
            final = index % FINALS,
        )
    }

    /**
     * Rewrite a syllable's close and the next one's opening where they meet, which is where the
     * Romanization differs from a letter-for-letter reading.
     */
    private fun join(left: Block, right: Block) {
        val final = left.final
        if (final == 0) return

        // The next syllable opens with a vowel, so the closing consonant is read with it.
        if (right.onset == ONSET_VOWEL) {
            val linked = LINKED[final] ?: return
            left.coda = linked.first
            // ㄷ and ㅌ before ㅣ are read as ㅈ and ㅊ: 같이 is *gachi*, 굳이 *guji*.
            right.head = palatalized(linked.second, right.medial)
            return
        }

        // ㄺ keeps its ㄹ before a ㄱ: 읽고 is *ilgo* where 읽다 is *ikda*. ㄼ is always its ㄹ, which
        // the table already says. The other clusters are left as written; which of the two is
        // sounded is irregular enough that a rule would be wrong more often than the table is.
        if (final == FINAL_LK && right.onset == ONSET_G) left.coda = "l"

        H_FINALS[final]?.let { stays ->
            // An ㅎ at the close aspirates what follows, and is not written itself.
            ASPIRATED[right.onset]?.let { aspirated ->
                left.coda = stays
                right.head = aspirated
                return
            }
        }

        // And the other way about: an ㅎ opening the next syllable aspirates this one's close and
        // is not written either, so 잡혀 is *japyeo*. The Romanization keeps the two apart in nouns
        // — 묵호 is *Mukho* — which nothing here can tell from a verb, so the rule wins.
        if (right.onset == ONSET_H) {
            ASPIRATED_BY_H[final]?.let { aspirated ->
                left.coda = ""
                right.head = palatalized(aspirated, right.medial)
                return
            }
        }

        when (right.onset) {
            // ㄹ closing before ㄴ opening is read as a doubled l: 설날 is *seollal*.
            ONSET_N -> if (final == FINAL_L || final == FINAL_LH) {
                right.head = "l"
            } else {
                left.coda = nasalized(final, left.coda)
            }

            ONSET_M -> left.coda = nasalized(final, left.coda)

            ONSET_R -> when (final) {
                FINAL_N -> {
                    left.coda = "l"
                    right.head = "l"
                }
                FINAL_L, FINAL_LH -> right.head = "l"
                in K_FINALS -> {
                    left.coda = "ng"
                    right.head = "n"
                }
                in P_FINALS -> {
                    left.coda = "m"
                    right.head = "n"
                }
                FINAL_M, FINAL_NG -> right.head = "n"
                else -> Unit
            }
        }
    }

    /** ㄷ and ㅌ opening a syllable on ㅣ are read as ㅈ and ㅊ: 같이 is *gachi*, 굳히다 *guchida*. */
    private fun palatalized(head: String, medial: Int): String = when {
        medial != MEDIAL_I -> head
        head == "d" -> "j"
        head == "t" -> "ch"
        else -> head
    }

    /** A closing consonant read as its own nasal before ㄴ or ㅁ: 한국말 is *Hangungmal*. */
    private fun nasalized(final: Int, coda: String): String = when (final) {
        in K_FINALS -> "ng"
        in T_FINALS -> "n"
        in P_FINALS -> "m"
        else -> coda
    }

    /**
     * A reading for each character of [text], or null where it is not a Korean syllable. Null
     * altogether when there is no Korean in it at all.
     */
    fun readings(text: String): Array<String?>? {
        if (text.none { isSyllable(it) }) return null
        val out = arrayOfNulls<String>(text.length)
        var index = 0
        while (index < text.length) {
            if (!isSyllable(text[index])) {
                index++
                continue
            }
            // A run of syllables is read together: the rules reach across the boundaries inside it.
            var end = index
            while (end < text.length && isSyllable(text[end])) end++
            val blocks = (index until end).map { decompose(text[it]) }
            for (at in 0 until blocks.size - 1) join(blocks[at], blocks[at + 1])
            for ((offset, block) in blocks.withIndex()) out[index + offset] = block.piece()
            index = end
        }
        return out
    }

    /** [text] romanized, with everything that is not Korean left exactly as it is. Null when none is. */
    fun romanize(text: String): String? {
        val byChar = readings(text) ?: return null
        val out = StringBuilder(text.length * 3)
        for (index in text.indices) out.append(byChar[index] ?: text[index].toString())
        return out.toString()
    }
}
