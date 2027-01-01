package com.melisma.app.lyrics.romanize

/**
 * Which of the analyser's words are endings, and written with the one before them in romaji.
 *
 * It takes a verb to pieces, 苦しくて as 苦しく and て, and a space between each had *kurushiku te*. These
 * are where Apple Music has none, in the romaji of 21 songs: て after a verb in all 223 places, た in all
 * 104, and し|て|しまう as *shite shimau*.
 */
internal object WordEndings {

    /** What the analyser says a word is. [base] is its dictionary form, [form] how it is inflected here. */
    class Kind(val part: String, val detail: String, val base: String, val form: String)

    private val connecting = setOf("て", "で", "ば", "ちゃ", "じゃ", "ながら", "ど", "つつ", "たり", "だり")
    private val apart = setOf("です", "らしい", "みたい", "べし", "ごとし", "じゃ", "や", "ある")
    private val suffixesApart = setOf(
        "通り", "だらけ", "側", "君", "くん", "さん", "ちゃん", "様", "さま", "越し", "沿い", "いっぱい", "ごっこ", "好き", "明け",
    )
    private val questions = setOf("何", "誰", "なに", "だれ", "どこ", "何処", "どれ", "いつ", "なぜ")

    /** Words the analyser takes for two, in their dictionary form: 降り止む, 花明かり. */
    private val compounds: Map<String, String> by Table { SortedRows.of(WordEndings::class.java, "/japanese/compounds.txt") }

    /** Whether [word] is written with [before], the word right before it in the text. */
    fun joins(before: Kind, beforeText: String, word: Kind, text: String): Boolean {
        val inflects = before.part == "動詞" || before.part == "形容詞" || before.part == "助動詞"
        return when (word.part) {
            "助動詞" -> when (word.base) {
                in apart -> false
                // 望んだ and なんだ, but 空だ is two words, and so are 行けたなら and できるだろ.
                "だ" -> text != "なら" && (before.part == "動詞" && before.form.startsWith("連用") || beforeText == "ん")
                "ない" -> inflects || before.detail == "ナイ形容詞語幹"
                else -> inflects || before.detail == "接続助詞"
            }
            "助詞" -> when {
                word.detail == "接続助詞" || word.detail == "並立助詞" -> word.base in connecting && inflects
                word.base == "か" -> beforeText in questions
                else -> false
            }
            "動詞" -> when (word.detail) {
                "接尾" -> true
                // 歩き出す, and the く of 消えてく. 消えて いく is two.
                "非自立" -> before.part == "動詞" || word.base == "く"
                // 響き is as often a noun to the analyser.
                else -> beforeText + word.base in compounds || beforeText + plain(word.base) in compounds
            }
            // 終われない, and モテない.
            "形容詞" -> word.base == "ない" && (before.part == "動詞" || before.detail == "ナイ形容詞語幹" || beforeText.all { it in 'ァ'..'ー' })
            "名詞" -> when (word.detail) {
                // いつの日 is not a date.
                "接尾" -> word.base !in suffixesApart && before.part != "助詞" && (text != "日" || before.detail == "数")
                "非自立" -> text == "ん" && inflects && before.part != "形容詞"
                else -> before.part == "接頭詞" || before.part == "名詞" && beforeText + text in compounds
            }
            else -> false
        }
    }

    /** 渡れる, to be able to, as the 渡る it is from. */
    private fun plain(verb: String): String {
        val at = if (verb.endsWith('る') && verb.length > 1) "えけげせてねべめれ".indexOf(verb[verb.length - 2]) else -1
        return if (at < 0) verb else verb.dropLast(2) + "うくぐすつぬぶむる"[at]
    }
}
