package com.melisma.app.lyrics.romanize

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

class SortedRowsTest {

    @Test
    fun `finds every row and nothing else`() {
        val rows = SortedRows("a\tone\nab\ntwo\tx y\n世\tsè\n世界\tsè-kài\n")
        assertEquals("one", rows["a"])
        assertEquals("a row with no tab is there, and says nothing", "", rows["ab"])
        assertEquals("x y", rows["two"])
        assertEquals("sè", rows["世"])
        assertEquals("sè-kài", rows["世界"])
        for (absent in listOf("", "0", "abc", "b", "tw", "two\t", "世界人", "鿿")) assertNull(absent, rows[absent])
        assertTrue("ab" in rows)
        assertEquals(5, rows.size)
        assertEquals(listOf("a", "ab", "two", "世", "世界"), rows.keys.toList())
        assertNull(SortedRows("")["a"])
        assertEquals("no newline at the end", "2", SortedRows("a\t1\nb\t2")["b"])
    }

    /** What the search needs of the files, and nothing else would notice was wrong. */
    @Test
    fun `the tables looked up where they lie are in order, and no word is longer than is looked for`() {
        val longest = mapOf("/pinyin/words.txt" to 14, "/cantonese/words.txt" to 9)
        for (file in listOf(
            "/pinyin/words.txt", "/cantonese/words.txt", "/cantonese/chars.txt",
            "/hokkien/words.txt", "/hokkien/chars.txt", "/hokkien/poj.txt", "/hokkien/detect.txt",
        )) {
            val rows = SortedRows.of(SortedRowsTest::class.java, file)
            assertFalse(file, rows.isEmpty())
            val words = rows.keys.toList()
            assertEquals(file, words.sorted(), words)
            for (word in words.filterIndexed { i, _ -> i % 97 == 0 } + words.first() + words.last()) assertTrue("$file $word", word in rows)
            longest[file]?.let { assertEquals(file, it, words.maxOf(String::length)) }
        }
    }

    @Test
    fun `the pinyin words are the ones their list makes`() {
        val script = listOf("../tools/pinyin/build_words.py", "tools/pinyin/build_words.py").map(::File).first(File::exists)
        val check = runCatching { ProcessBuilder("python3", script.path, "--check").redirectErrorStream(true).start() }.getOrNull()
        assumeTrue("needs Python, which CI has", check != null)
        val said = check!!.inputStream.bufferedReader().readText()
        assertEquals(said, 0, check.waitFor())
    }
}
