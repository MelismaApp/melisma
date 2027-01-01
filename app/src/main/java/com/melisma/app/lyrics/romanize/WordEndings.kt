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
    private val apart = setOf("です", "らしい", "みたい", "べし", "ごとし", "じゃ", "や")
    private val suffixesApart = setOf("通り", "だらけ", "側", "君", "くん", "さん", "ちゃん", "様", "さま")
    private val questions = setOf("何", "誰", "なに", "だれ", "どこ", "どれ", "いつ")

    /** Whether [word] is written with [before], the word right before it in the text. */
    fun joins(before: Kind, beforeText: String, word: Kind, text: String): Boolean {
        val inflects = before.part == "動詞" || before.part == "形容詞" || before.part == "助動詞"
        return when (word.part) {
            "助動詞" -> when (word.base) {
                in apart -> false
                // 望んだ and なんだ, but 空だ is two words, and so is 行けたなら.
                "だ" -> text != "なら" && (before.part == "動詞" || beforeText == "ん")
                "ない" -> inflects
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
                // 降り止まない: a verb straight after another's stem makes one of the two.
                else -> before.part == "動詞" && before.form == "連用形" && before.base != "する"
            }
            "名詞" -> when (word.detail) {
                "接尾" -> word.base !in suffixesApart && before.part != "助詞"
                "非自立" -> text == "ん" && inflects
                else -> before.part == "接頭詞"
            }
            else -> false
        }
    }
}
