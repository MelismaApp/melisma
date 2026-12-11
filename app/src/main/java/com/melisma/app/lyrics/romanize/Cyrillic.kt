package com.melisma.app.lyrics.romanize

/**
 * Cyrillic spelled the way a lyric page writes it, rather than the way a library catalogue does.
 *
 * ICU's `Cyrillic-Latin` is scientific transliteration: it answers х with `h`, ж with `ž`, ш with
 * `š` and щ with `ŝ`, so хорошо came out `horošo` where a reader wants *khorosho*. This maps that
 * output to the practical romanization — the one used for names on passports and for song titles
 * everywhere — and is applied to ICU's answer rather than replacing it, because ICU is right about
 * the other thirty letters.
 *
 * Read in one pass, so a letter this introduces is never re-read: the `h` in the `sh` standing for
 * ш is not then taken for an х.
 */
internal object Cyrillic {

    /** ICU's letter, and what it is written as here. */
    private val POPULAR = mapOf(
        'ž' to "zh", // ж
        'š' to "sh", // ш
        'ŝ' to "shch", // щ
        'č' to "ch", // ч
        'c' to "ts", // ц
        'h' to "kh", // х
        'j' to "y", // й
        'ë' to "yo", // ё
        'é' to "e", // э
        'û' to "yu", // ю
        'â' to "ya", // я
    )

    /** ICU's letters that are respelled with a y of their own, so a sign before one adds nothing. */
    private val ALREADY_GLIDED = setOf('ë', 'û', 'â')

    /** The soft and hard signs, which are not written — except as a glide before a vowel. */
    private const val SOFT = 'ʹ'
    private const val HARD = 'ʺ'

    private const val VOWELS = "aeiouyäëéâûœ"

    /**
     * Whether the letter at [index] sits in a word written in capitals throughout.
     *
     * Decided inside that word alone: looking past the space would let "МАЛЫШ, привет" take its
     * casing from the next word.
     */
    private fun shouting(text: String, index: Int): Boolean {
        fun cased(range: IntProgression): Char? {
            for (at in range) {
                val char = text[at]
                if (!char.isLetter()) return null
                if (char.isUpperCase() || char.isLowerCase()) return char
            }
            return null
        }
        val neighbour = cased(index + 1 until text.length) ?: cased(index - 1 downTo 0)
        return neighbour?.isUpperCase() == true
    }

    fun popular(text: String): String {
        if (text.none { it.lowercaseChar() in POPULAR || it == SOFT || it == HARD }) return text
        val out = StringBuilder(text.length + 8)
        var afterSign = false
        for ((index, char) in text.withIndex()) {
            // ICU marks an upper-case sign with a combining mark after it, which belongs to the
            // sign that is being dropped rather than to the letter before it.
            if (afterSign && Character.getType(char) == Character.NON_SPACING_MARK.toInt()) continue
            afterSign = false
            if (char == SOFT || char == HARD) {
                // Either sign before a vowel is the glide a singer sings: счастье is *schastye*,
                // подъезд *podyezd*. Nothing before a vowel that already brings its own y, or
                // семья would come out *semyya*.
                val next = (index + 1 until text.length)
                    .firstOrNull { Character.getType(text[it]) != Character.NON_SPACING_MARK.toInt() }
                    ?.let { text[it] }
                val vowel = next?.lowercaseChar()
                if (vowel != null && vowel in VOWELS && vowel !in ALREADY_GLIDED) {
                    // Cased with the vowel it glides into, so ПОДЪЕЗД is not PODyEZD.
                    out.append(if (next.isUpperCase()) 'Y' else 'y')
                }
                afterSign = true
                continue
            }
            val replacement = POPULAR[char.lowercaseChar()]
            if (replacement == null) {
                out.append(char)
            } else if (!char.isUpperCase()) {
                out.append(replacement)
            } else if (shouting(text, index)) {
                // ХОРОШО is KHOROSHO, not KhOROShO.
                out.append(replacement.uppercase())
            } else {
                out.append(replacement.replaceFirstChar { it.uppercaseChar() })
            }
        }
        return out.toString()
    }
}
