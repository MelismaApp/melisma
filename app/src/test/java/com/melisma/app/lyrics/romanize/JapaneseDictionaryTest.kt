package com.melisma.app.lyrics.romanize

import com.atilika.kuromoji.ipadic.Tokenizer
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class JapaneseDictionaryTest {

    @get:Rule
    val folder = TemporaryFolder()

    // Invented, and between them kanji, kana, a name, Latin letters, digits and a word no dictionary has.
    private val sentences = listOf(
        "静かな夜に君と歩いた道を思い出す", "ありがとうございます", "東京の空は今日も青い", "Tokyo 2026年の夏、また会えるかな",
        "食べられなかったのに笑っていた", "グルグルメリスマ", "髙橋さんは一人で行った", "そんなに泣かないでよ、ねえ", "",
    )

    private fun Tokenizer.all() = sentences.map { sentence -> tokenize(sentence).map { "${it.surface}|${it.position}|${it.allFeatures}" } }

    @Test
    fun `mapped from files it reads exactly as it does from memory, the first time and after`() {
        val expected = Tokenizer().all()
        assertEquals(expected, JapaneseDictionary.tokenizer(folder.root)!!.all())
        assertTrue(folder.root.walk().any { it.name == "doubleArrayTrie.bin" })
        assertEquals(expected, JapaneseDictionary.tokenizer(folder.root)!!.all())
    }

    @Test
    fun `a file cut short is not read, and is unpacked again the next time`() {
        JapaneseDictionary.tokenizer(folder.root)
        val trie = folder.root.walk().first { it.name == "doubleArrayTrie.bin" }
        val whole = trie.length()
        // A new file, for the old one is still mapped.
        trie.delete()
        trie.writeBytes(ByteArray(100))
        assertEquals("歩い", JapaneseDictionary.tokenizer(folder.root)!!.tokenize("歩いた").first().surface)
        JapaneseDictionary.tokenizer(folder.root)
        assertEquals(whole, trie.length())
    }

    @Test
    fun `with nowhere to unpack it, it is held in memory`() {
        val file = File(folder.root, "a file, not a folder").apply { writeText("") }
        assertNotNull(JapaneseDictionary.tokenizer(file))
        assertNotNull(JapaneseDictionary.tokenizer(null))
    }
}
