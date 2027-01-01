package com.melisma.app.lyrics.romanize

/**
 * Japanese words the analyser's dictionary does not have, or reads as nothing any dictionary has.
 *
 * IPADIC has no 檸檬, no 噓 and no 嗤う, and a word it does not have it hands back as it came, kanji and
 * all. It also reads by the smallest pieces, which is how 一本 became *ichi hon* and 中々 *naka 々*. The
 * tables are what it got wrong of JMdict's words, and KANJIDIC2's readings for the kanji it has no
 * entry for: see `tools/japanese/build_tables.py`.
 */
internal object JapaneseWords {

    /** A word the analyser found, what it says for it in hiragana, null when it could not, and whether it is a name. */
    class Found(val start: Int, val end: Int, val reading: String?, val name: Boolean = false)

    class Word(val start: Int, val end: Int, val reading: String)

    private class Tables(val missing: Map<String, String>, val corrected: Map<String, String>, val kanji: Map<Char, Kanji>)

    /** [on], and [kun] with a dot where the okurigana begin. */
    private class Kanji(val on: List<String>, val kun: List<String>)

    private val tables: Tables by Table {
        fun words(name: String) = HashMap<String, String>().also { out ->
            eachTableRow(JapaneseWords::class.java, "/japanese/$name.txt") { text, start, tab, end ->
                if (tab > start) out[text.substring(start, tab)] = text.substring(tab + 1, end)
            }
        }
        val kanji = HashMap<Char, Kanji>()
        eachTableRow(JapaneseWords::class.java, "/japanese/kanji.txt") { text, start, tab, end ->
            if (tab == start + 1) {
                val (on, kun) = text.substring(tab + 1, end).split('\t').map { it.split(' ').filter(String::isNotEmpty) } + listOf(emptyList())
                kanji[text[start]] = Kanji(on, kun)
            }
        }
        Tables(words("missing"), words("corrected"), kanji)
    }

    /** No word in the tables is longer. */
    private const val LONGEST = 10

    private const val NUMERALS = "〇一二三四五六七八九十百千万億"

    /** How the numerals begin when they are not the native ones, ひと and みっ. */
    private val sino = listOf("いっ", "いち", "に", "さん", "ろっ", "はっ", "じゅ", "ひゃ")

    /** What may follow a noun, and says nothing of a verb. */
    private const val PARTICLES = "はがをにのとでもへやかよねな"

    /** What the last kana of a word that inflects can turn into: 嗤う, 嗤って, 嗤わない. */
    private val inflected = mapOf(
        'う' to "わいえおっ", 'く' to "かきけこい", 'ぐ' to "がぎげごい", 'す' to "さしせそ", 'つ' to "ちてとたっ",
        'ぬ' to "なにねのん", 'ぶ' to "ばびべぼん", 'む' to "まみめもん", 'る' to "らりれろっ", 'い' to "かくけきさ",
    )

    /** The words of [text] to read from here instead of as the analyser [found] them. */
    fun of(text: String, found: List<Found>): List<Word> {
        val out = ArrayList<Word>()
        fun free(start: Int, end: Int) = out.none { it.start < end && it.end > start }

        val starts = found.mapTo(HashSet()) { it.start }
        val ends = found.mapTo(HashSet()) { it.end }
        for (start in text.indices) {
            // Only where the analyser too sees a word begin and end: 一本 is not in 十一本気.
            if (start !in starts || !free(start, start + 1)) continue
            // 三日 is mikka, and 十三日 is not juu mikka.
            if ((text[start] in NUMERALS || text[start].isDigit()) && start > 0 && (text[start - 1] in NUMERALS || text[start - 1].isDigit())) continue
            val word = longest(text, start, tables.corrected) { it in ends } ?: continue
            // Read so already, as one word, in the form it has here.
            if (found.filter { it.start >= word.start && it.end <= word.end }.singleOrNull()?.reading == word.reading) continue
            // And 超え with られる after it: nothing to add but the ら.
            if (found.any { it.start == word.start && it.end == word.end - 1 && it.reading + text[it.end] == word.reading }) continue
            // 第三日 counts in Chinese numerals: san, not mikka.
            if (text.getOrNull(start - 1) == '第' && text[start] in NUMERALS && sino.none(word.reading::startsWith)) continue
            out += word
        }
        for ((i, word) in found.withIndex()) {
            if (free(word.start, word.end)) besideOthers(text, word, found.getOrNull(i - 1))?.let { out += it }
        }

        for (word in found) {
            if (word.reading != null) continue
            for (at in word.start until word.end) {
                if (!isKanji(text[at]) || !free(at, at + 1)) continue
                // By itself with its ending after it, a kanji is its verb before it is a noun: 抱して is not hoo.
                val verb = alone(text, at, out)?.takeIf { text.getOrNull(at + 1) in 'ぁ'..'ゖ' && at + 1 != text.length && isVerb(text, at) }
                val best = (maxOf(0, at - LONGEST + 1)..at)
                    .mapNotNull { start -> longest(text, start, tables.missing) { it > at }?.takeIf { free(it.start, it.end) } }
                    .maxByOrNull { it.end - it.start }
                (best?.takeIf { it.end - it.start > 1 || verb == null } ?: verb ?: alone(text, at, out))?.takeIf { free(it.start, it.end) }?.let { out += it }
            }
        }
        return out
    }

    /**
     * A word whose reading is in what is beside it, where the analyser takes the one songs mean less: 君
     * is *kun* only after a name, and 街 is *gai*, 手 *shu* and 家 *ka* only at the end of a longer word.
     */
    private fun besideOthers(text: String, word: Found, before: Found?): Word? {
        val joined = before?.takeIf { it.end == word.start && text[it.end - 1].isLetterOrDigit() }
        val next = text.getOrNull(word.end)
        val apart = (joined == null || text[word.start - 1] in 'ぁ'..'ゖ') && (next == null || !isKanji(next))
        val reading = when (text.substring(word.start, word.end) + word.reading) {
            "君くん" -> "きみ".takeIf { joined?.let { it.name || text.substring(it.start, it.end).all { c -> c in 'ァ'..'ー' } } != true }
            "側がわ" -> "そば".takeIf { joined == null || text[word.start - 1] in "のもとはがをにで" }
            // 傍から見れば is the other one: how it looks from outside.
            "傍はた" -> "そば".takeIf { !text.startsWith("から", word.end) && next != '目' }
            "街がい" -> "まち".takeIf { apart }
            // いつの日も.
            "日び" -> "ひ".takeIf { apart }
            "手しゅ" -> "て".takeIf { apart }
            "家か", "家け" -> "いえ".takeIf { apart }
            "鏡きょう" -> "かがみ".takeIf { apart }
            "幸こう" -> "さち".takeIf { apart && next != 'か' }
            "今こん" -> "いま".takeIf { next == null || next !in "世夏秋冬春期年度回" }
            "他た" -> "ほか".takeIf { joined == null && next != null && next in "のにはとで" }
            "皆みな" -> "みんな".takeIf { next != '様' && next != 'さ' }
            "風かぜ" -> "ふう".takeIf { listOf("こんな", "そんな", "あんな", "どんな").any { text.startsWith(it, word.start - 3) } }
            "何なに" -> "なん".takeIf { next != null && next in "のだで" }
            "露あらわ" -> "つゆ".takeIf { next != 'に' && next != 'な' }
            "愛しいとし" -> "あいし".takeIf { next != null && next in "てたあ方合続" }
            "獣しし" -> "けもの"
            "罰ばち" -> "ばつ"
            "柄え" -> "がら"
            "仏ふつ" -> "ほとけ"
            else -> null
        }
        return reading?.let { Word(word.start, word.end, it) }
    }

    /** Kanji of verbs in う, which were written with ひ and ふ: 想ひ, 笑ふ. */
    private const val ONCE_HA = "想思願言云歌唄謡謳詠舞笑嗤会逢遭遇合追負買誘匂違失救拾酔祝習吸争払問拭喰食洗纏惑慕恋迷漂憩憂狂叶従語縫結飼這揃補整沿添疑伴潤競奪厭"

    /**
     * [text] with the old spelling of such a verb in today's, which is the only one the analyser knows,
     * and the same length. Only where it found no word in the kana: 歌ひとつ is 歌 and ひとつ.
     */
    fun respelled(text: String, found: List<Found>): String {
        val out = StringBuilder(text)
        for (word in found) {
            val modern = when (text[word.start]) { 'ひ' -> 'い'; 'ふ' -> 'う'; else -> continue }
            if (word.start == 0 || text[word.start - 1] !in ONCE_HA) continue
            // 会ひたい is not a forehead.
            if (word.end == word.start + 1 || text.substring(word.start, word.end) in setOf("ひた", "ひたい", "ひたく")) out[word.start] = modern
        }
        return out.toString()
    }

    /**
     * Where the ending that begins at [at] ends, as far as it has to be said with the word: 嗤わ of
     * 嗤わない, and 嗤って whole, because っ has no sound but the next kana's.
     */
    private fun pastEnding(text: String, at: Int): Int =
        if (text[at] in "っん" && text.getOrNull(at + 1)?.let { it in "てただで" } == true) at + 2 else at + 1

    private inline fun longest(text: String, start: Int, words: Map<String, String>, ends: (Int) -> Boolean): Word? {
        val exact = (minOf(text.length, start + LONGEST) downTo start + 1).firstNotNullOfOrNull { end ->
            if (ends(end)) words[text.substring(start, end)]?.let { Word(start, end, it) } else null
        }
        // 揺蕩 is also a noun, but with って after it, it is 揺蕩う.
        val ending = exact?.let { text.getOrNull(it.end) }
        if (exact != null && (ending == null || ending !in 'ぁ'..'ゖ' || ending in PARTICLES)) return exact
        // As it is written when it inflects.
        for (end in minOf(text.length - 1, start + LONGEST - 1) downTo start + 1) {
            val next = text[end]
            val stem = text.substring(start, end)
            for ((last, forms) in inflected) {
                if (next !in forms && !(last == 'る' && stem.last() in 'ぁ'..'ゖ')) continue
                val reading = words[stem + last] ?: continue
                if (reading.last() == last && (ends(end) || words === tables.corrected)) {
                    // The analyser's word goes on into the ending, 割れる or 歪み, and stays one word.
                    var rest = end
                    while (words === tables.corrected && rest < text.length && !ends(rest) && text[rest] in 'ぁ'..'ゖ') rest++
                    if (words === tables.corrected && !ends(rest)) continue
                    if (rest == end && next in forms) rest = pastEnding(text, end)
                    if (exact != null && exact.end > rest) return exact
                    return Word(start, rest, reading.dropLast(1) + text.substring(end, rest))
                }
            }
        }
        return exact
    }

    /** A kanji that is in no word here: kun with kana after it or by itself, on beside another kanji. */
    private fun alone(text: String, at: Int, sofar: List<Word>): Word? {
        val next = text.getOrNull(at + 1)
        val before = text.getOrNull(at - 1)
        // 々 says the one before it again.
        if (text[at] == '々') return sofar.lastOrNull { it.end == at && it.start == at - 1 }?.let { Word(at, at + 1, it.reading) }
        val kanji = tables.kanji[text[at]] ?: return null
        val inflecting = kanji.kun.filter { '.' in it }
        val whole = kanji.kun.filter { '.' !in it }
        if (next != null && next in 'ぁ'..'ゖ') {
            val kun = inflecting.firstOrNull { okurigana(it) == next } ?: inflecting.firstOrNull { inflected[okurigana(it)]?.contains(next) == true }
            if (kun != null) {
                val end = pastEnding(text, at + 1)
                return Word(at, end, kun.substringBefore('.') + text.substring(at + 1, end))
            }
        }
        val reading = when {
            next != null && next in 'ぁ'..'ゖ' && inflecting.isNotEmpty() -> whole.firstOrNull()
            next != null && isKanji(next) || before != null && isKanji(before) -> kanji.on.firstOrNull()
            else -> whole.firstOrNull()
        } ?: kanji.on.firstOrNull() ?: kanji.kun.first().substringBefore('.')
        return Word(at, at + 1, Kana.toHiragana(reading))
    }

    private fun isVerb(text: String, at: Int): Boolean = tables.kanji[text[at]]?.kun.orEmpty().any { kun ->
        '.' in kun && okurigana(kun).let { it == text[at + 1] || inflected[it]?.contains(text[at + 1]) == true }
    }

    private fun okurigana(kun: String): Char = kun.substringAfter('.').first()

    private fun isKanji(char: Char) = char in '\u4e00'..'\u9fff' || char in '\u3400'..'\u4dbf' || char == '々'
}
