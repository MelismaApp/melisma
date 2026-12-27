package com.melisma.app.util

/**
 * Which language's readings the Han characters of a song take: Japanese or Chinese.
 *
 * Kana says Japanese, but one of them does not say it of a whole song. A Chinese song can have の in it
 * for the look of it, a line borrowed from a Japanese one, or a Japanese verse; read as Japanese
 * throughout, its 們 and 說 had no reading at all and the rest had the wrong one. So the song goes by
 * what most of its lines are, and a line that is plainly the other is read as that.
 */
class HanScripts private constructor(
    /** What the song is, and what a line that does not say is taken for. */
    val song: Script,
    lines: List<String>,
) {

    /** The song without its Japanese lines, to tell Mandarin, Cantonese and Hokkien apart by. */
    val chineseLines: List<String> = lines.filter { of(it) == Script.CHINESE }

    /** Whether there is anything in the song to read as Chinese. */
    val hasChinese: Boolean = chineseLines.any { line -> line.any { it.isIdeograph() } }

    /** How to read the Han characters of [line]. */
    fun of(line: String): Script {
        val evidence = Evidence(line)
        return when {
            evidence.isChinese -> Script.CHINESE
            evidence.kana == 0 -> song
            // の between Chinese words is decoration.
            song == Script.CHINESE && evidence.kana == evidence.no -> Script.CHINESE
            else -> Script.JAPANESE
        }
    }

    private class Evidence(line: String) {
        var kana = 0
        var no = 0
        var han = 0
        private var only = 0
        private val common = HashSet<Char>()

        init {
            for (c in line) {
                when {
                    c.isKana() -> {
                        kana++
                        if (c == '\u306e') no++
                    }
                    c.isIdeograph() -> {
                        han++
                        if (c in chineseOnly) only++ else if (c in CHINESE_GRAMMAR) common += c
                    }
                }
            }
        }

        /** A Chinese word quoted in a Japanese line does not make the line Chinese. */
        val isChinese: Boolean get() = if (kana == 0) only > 0 else only >= kana

        /** Good enough to count towards what the song is, and not to overrule it: 存在、不安 has two as well. */
        val looksChinese: Boolean get() = isChinese || kana == 0 && common.size >= 2
    }

    companion object {

        fun of(lines: List<String>): HanScripts {
            var japanese = 0
            var chinese = 0
            var unsaid = 0
            for (line in lines) {
                val evidence = Evidence(line)
                when {
                    evidence.looksChinese -> chinese++
                    evidence.kana > 0 -> japanese++
                    evidence.han > 0 -> unsaid++
                }
            }
            return HanScripts(
                when {
                    japanese == 0 -> Script.CHINESE
                    // Lines of nothing but kanji are few in a Japanese song, so many of them say as much.
                    chinese > japanese || chinese + unsaid > KANJI_LINES * japanese -> Script.CHINESE
                    else -> Script.JAPANESE
                },
                lines,
            )
        }

        private const val KANJI_LINES = 3

        /** Characters no Japanese word is written with: see `tools/japanese/build_tables.py`. */
        private val chineseOnly: Set<Char> by lazy {
            val listed = runCatching {
                HanScripts::class.java.getResourceAsStream("/japanese/chinese.txt")?.use { String(it.readBytes(), Charsets.UTF_8) }
            }.getOrNull().orEmpty()
            // And these, which old Japanese character sets have, or one word taken from Chinese, 你好, and
            // Japanese otherwise does not use.
            (listed.trim() + "們沒聽很它呀讓哦欸吧囉麼你怎找跟怕从愿犹价弃气儿够嘛阮伫佮呒您妳帮两刘灵阳响" +
                // Cantonese's own.
                "佢唔嘅喺咗哋嚟啲嘢冇乜噉咁嗰咩喎瞓揾").toHashSet()
        }

        /** Japanese has these too, but hardly two of them in a line without kana. */
        private const val CHINESE_GRAMMAR = "的了是不我在也都就和要這會對還從過說"
    }
}
