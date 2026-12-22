package com.melisma.app.lyrics.romanize

/**
 * Japanese words that songs sing as something other than the dictionary's first reading.
 *
 * A lyric may write 宇宙 and have it sung *sora*, which nothing on the page says, so these are offered
 * when someone changes a reading and never used by themselves. The common ones; the rest are typed.
 */
internal object SungReadings {

    fun of(word: String): List<String> = table[word].orEmpty()

    private val table: Map<String, List<String>> = """
        宇宙 そら うちゅう
        地球 ほし ちきゅう
        運命 さだめ うんめい
        宿命 さだめ しゅくめい
        理由 わけ りゆう
        本気 まじ ほんき
        真剣 まじ しんけん
        永遠 とわ えいえん
        永久 とわ えいきゅう
        瞬間 とき しゅんかん
        時間 とき じかん
        時代 とき じだい
        季節 とき きせつ
        刻 とき
        瞬 とき またたき
        未来 あした みらい あす
        明日 あした あす みょうにち
        今日 きょう こんにち
        昨日 きのう さくじつ
        昨夜 ゆうべ さくや
        今宵 こよい
        現在 いま げんざい
        現実 いま げんじつ りある
        過去 むかし かこ
        生命 いのち せいめい
        人生 みち じんせい
        身体 からだ しんたい
        躰 からだ
        心臓 むね しんぞう こころ
        感情 こころ かんじょう
        精神 こころ せいしん
        想い おもい
        瞳 め ひとみ
        眼 め まなこ
        掌 てのひら て
        他人 ひと たにん
        女性 ひと じょせい
        男性 ひと だんせい
        女 ひと おんな
        男 ひと おとこ
        恋人 ひと こいびと
        貴方 あなた
        貴女 あなた
        彼方 かなた あなた
        仲間 とも なかま
        友達 とも ともだち
        親友 とも しんゆう
        家族 うち かぞく
        家 うち いえ
        故郷 ふるさと こきょう
        場所 とこ ばしょ
        世界 せかい よ
        太陽 ひ たいよう
        月光 つきあかり げっこう
        夜空 そら よぞら
        青空 そら あおぞら
        蒼穹 そら そうきゅう
        天空 そら てんくう
        大地 だいち つち
        夢 ゆめ
        希望 ひかり きぼう のぞみ
        絆 きずな
        笑顔 えがお
        約束 やくそく ちかい
        物語 ものがたり すとーりー
        私 わたし あたし わたくし
        僕 ぼく
        俺 おれ
        何 なに なん
        夜 よる よ
        空 そら から くう
        風 かぜ
        一人 ひとり いちにん
        二人 ふたり ににん
        独り ひとり
        一日 いちにち ついたち
        行く いく ゆく
        逝く いく ゆく
        良い いい よい
        言う いう ゆう
        開く ひらく あく
        抱く だく いだく
        描く えがく かく
        捜す さがす
        歪む ゆがむ ひずむ
        辛い つらい からい
        汚れる よごれる けがれる
        生きる いきる
        下 した もと
        上 うえ かみ
        傍 そば かたわら
        側 そば がわ
        間 あいだ ま
        主 あるじ ぬし
        温もり ぬくもり
        微笑む ほほえむ
        囁き ささやき
    """.trimIndent().lines().associate { line -> line.split(' ').let { it.first() to it.drop(1) } }
}
