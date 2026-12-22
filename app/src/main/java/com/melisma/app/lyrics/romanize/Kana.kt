package com.melisma.app.lyrics.romanize

import java.text.Normalizer

/**
 * Japanese readings as they are typed and as they are kept.
 *
 * Kept in hiragana. Typed in either kana, or in Roman letters, because someone who follows a song in
 * romaji may have no Japanese keyboard.
 */
internal object Kana {

    /** [typed] in hiragana, or null when it is not a reading. */
    fun parse(typed: String): String? {
        val text = Normalizer.normalize(typed.trim().lowercase(), Normalizer.Form.NFKC).filterNot { it.isWhitespace() }.replace('-', 'ー')
        if (text.isEmpty()) return null
        val out = if (text.any { it in 'a'..'z' || it in LONG }) fromRomaji(text) ?: return null else toHiragana(text)
        return out.takeIf { isReading(it) }
    }

    fun isReading(text: String): Boolean = text.length in 1..MAX_LENGTH && text.all { it in 'ぁ'..'ゖ' || it == 'ー' }

    fun toHiragana(text: String): String = buildString(text.length) {
        for (c in text) append(if (c in 'ァ'..'ヶ') c - 0x60 else c)
    }

    fun toKatakana(text: String): String = buildString(text.length) {
        for (c in text) append(if (c in 'ぁ'..'ゖ') c + 0x60 else c)
    }

    /**
     * How [reading] is said for [text], in katakana, with a long vowel as ー the way the dictionary
     * writes its own: とうきょう for 東京 is トーキョー, and comes out *tookyoo* like every other word.
     *
     * The kana [text] itself ends in is left as spelled. The う of 思う is a sound of its own.
     */
    fun pronounced(reading: String, text: String): String {
        val spoken = toKatakana(reading)
        val written = toKatakana(text)
        var tail = 0
        while (tail < spoken.length && tail < written.length && spoken[spoken.length - 1 - tail] == written[written.length - 1 - tail]) tail++
        val out = StringBuilder(spoken.length)
        for ((i, c) in spoken.withIndex()) {
            val long = c == 'ウ' && i in 1 until spoken.length - tail && (spoken[i - 1] in O_ROW || spoken[i - 1] in U_ROW)
            out.append(if (long) 'ー' else c)
        }
        return out.toString()
    }

    private const val O_ROW = "オコゴソゾトドノホボポモヨョロヲ"
    private const val U_ROW = "ウクグスズツヅヌフブプムユュル"

    /** A reading longer than this is not one word's. */
    const val MAX_LENGTH = 30

    private val LONG = mapOf('ā' to "aa", 'ī' to "ii", 'ū' to "uu", 'ē' to "ei", 'ō' to "ou", 'â' to "aa", 'î' to "ii", 'û' to "uu", 'ê' to "ei", 'ô' to "ou")

    /** Hepburn, and the other spellings a Japanese keyboard takes. Null when any of it is left over. */
    private fun fromRomaji(typed: String): String? {
        val text = typed.map { LONG[it] ?: it.toString() }.joinToString("")
        val out = StringBuilder()
        var i = 0
        while (i < text.length) {
            val c = text[i]
            val next = text.getOrNull(i + 1)
            when {
                c in 'ぁ'..'ゖ' || c == 'ー' -> { out.append(c); i++ }
                c in 'ァ'..'ヶ' -> { out.append(c - 0x60); i++ }
                // n before a consonant, at the end, or written n'.
                c == 'n' && (next == null || next !in "aiueoyn") -> { out.append('ん'); i += if (next == '\'') 2 else 1 }
                c == 'n' && next == 'n' -> { out.append('ん'); i += if (text.getOrNull(i + 2)?.let { it in "aiueoy" } == true) 1 else 2 }
                c == next && c in "kstpgzdbcfjr" || c == 't' && text.startsWith("tch", i) -> { out.append('っ'); i++ }
                else -> {
                    val size = (minOf(4, text.length - i) downTo 1).firstOrNull { text.substring(i, i + it) in table } ?: return null
                    out.append(table.getValue(text.substring(i, i + size)))
                    i += size
                }
            }
        }
        return out.toString()
    }

    private val table: Map<String, String> = buildMap {
        fun row(letters: String, kana: String) = letters.split(' ').zip(kana.split(' ')).forEach { (l, k) -> put(l, k) }
        row("a i u e o", "あ い う え お")
        row("ka ki ku ke ko ga gi gu ge go", "か き く け こ が ぎ ぐ げ ご")
        row("sa shi si su se so za ji zi zu ze zo", "さ し し す せ そ ざ じ じ ず ぜ ぞ")
        row("ta chi ti tsu tu te to da di du de do dzu", "た ち ち つ つ て と だ ぢ づ で ど づ")
        row("na ni nu ne no ha hi fu hu he ho", "な に ぬ ね の は ひ ふ ふ へ ほ")
        row("ba bi bu be bo pa pi pu pe po", "ば び ぶ べ ぼ ぱ ぴ ぷ ぺ ぽ")
        row("ma mi mu me mo ya yu yo", "ま み む め も や ゆ よ")
        row("ra ri ru re ro wa wo vu", "ら り る れ ろ わ を ゔ")
        for ((letters, kana) in listOf("ky" to "き", "gy" to "ぎ", "sh" to "し", "sy" to "し", "j" to "じ", "jy" to "じ", "zy" to "じ", "ch" to "ち", "ty" to "ち", "cy" to "ち", "ny" to "に", "hy" to "ひ", "by" to "び", "py" to "ぴ", "my" to "み", "ry" to "り")) {
            put(letters + "a", kana + "ゃ")
            put(letters + "u", kana + "ゅ")
            put(letters + "o", kana + "ょ")
        }
        row("she je che fa fi fe fo wi we va vi ve vo", "しぇ じぇ ちぇ ふぁ ふぃ ふぇ ふぉ うぃ うぇ ゔぁ ゔぃ ゔぇ ゔぉ")
    }
}
