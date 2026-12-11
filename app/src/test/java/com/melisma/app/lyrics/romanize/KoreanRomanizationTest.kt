package com.melisma.app.lyrics.romanize

import com.melisma.app.lyrics.model.LineRole
import com.melisma.app.lyrics.model.LyricLine
import com.melisma.app.lyrics.model.LyricsDocument
import com.melisma.app.lyrics.model.LyricsKind
import com.melisma.app.lyrics.model.Syllable
import com.melisma.app.util.Script
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Korean in the Revised Romanization. Every expectation is the spelling that romanization gives,
 * which is what ICU's reversible transliteration did not: it answered 좋아 with `joh-a`.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class KoreanRomanizationTest {

    private val romanizer = Romanizer()

    private fun read(text: String) = romanizer.romanizeText(text, Script.KOREAN)

    @Test
    fun `a closing consonant is read with the vowel that follows it`() {
        assertEquals("joa", read("좋아"))
        assertEquals("kkochi", read("꽃이"))
        assertEquals("malgeun", read("맑은"))
        assertEquals("anja", read("앉아"))
        assertEquals("ilgeo", read("읽어"))
        // ㅇ stays where it is rather than moving across.
        assertEquals("gangaji", read("강아지"))
    }

    @Test
    fun `ㄷ and ㅌ before ㅣ are read as ㅈ and ㅊ`() {
        assertEquals("gachi", read("같이"))
        assertEquals("guji", read("굳이"))
    }

    @Test
    fun `ㄹ opens a syllable as r and closes one as l`() {
        assertEquals("saranghae", read("사랑해"))
        assertEquals("sarang", read("사랑"))
        assertEquals("mal", read("말"))
        assertEquals("ireum", read("이름"))
    }

    @Test
    fun `a closing consonant before a nasal is read as its own nasal`() {
        assertEquals("hangungmal", read("한국말"))
        assertEquals("cheongnyang", read("청량"))
        assertEquals("immun", read("입문"))
    }

    @Test
    fun `ㄹ and ㄴ meeting are read as ll`() {
        assertEquals("seollal", read("설날"))
        assertEquals("illyeon", read("일년"))
    }

    @Test
    fun `a closing ㅎ aspirates what follows and is not written itself`() {
        assertEquals("joko", read("좋고"))
        assertEquals("manta", read("많다"))
        assertEquals("silta", read("싫다"))
    }

    @Test
    fun `the vowels are the ones the romanization names`() {
        assertEquals("annyeonghaseyo", read("안녕하세요"))
        assertEquals("gamsahamnida", read("감사합니다"))
        assertEquals("ui", read("의"))
        assertEquals("wae", read("왜"))
        assertEquals("gwiyeowo", read("귀여워"))
    }

    @Test
    fun `nothing is run together across a space or another script`() {
        assertEquals("neo eopsi", read("너 없이"))
        assertEquals("OK saranghae", read("OK 사랑해"))
        assertNull(Hangul.romanize("nothing here"))
    }

    @Test
    fun `a timed line gives every syllable its own piece, read in the line's company`() {
        val line = LyricLine(
            role = LineRole.LEAD,
            startMs = 0,
            endMs = 1500,
            text = "같이",
            syllables = listOf(Syllable("같", 0, 750), Syllable("이", 750, 1500, partOfWord = true)),
        )
        val document = LyricsDocument(
            kind = LyricsKind.SYLLABLE,
            lines = listOf(line),
            providerName = "Test",
            providerId = "test",
        )
        val out = runBlocking { romanizer.annotate(document, romanize = true, furigana = false) }.lines.single()

        assertEquals(listOf("ga", "chi"), out.syllables.map { it.romanized })
        assertEquals("gachi", out.romanized)
    }

    @Test
    fun `a closing consonant is not read across a word gap the parser trimmed`() {
        // The timed tokens arrive without the space; partOfWord is the only record of it.
        val line = LyricLine(
            role = LineRole.LEAD,
            startMs = 0,
            endMs = 2000,
            text = "옷 입어",
            syllables = listOf(
                Syllable("옷", 0, 500),
                Syllable("입", 500, 1000),
                Syllable("어", 1000, 1500, partOfWord = true),
            ),
        )
        val document = LyricsDocument(
            kind = LyricsKind.SYLLABLE,
            lines = listOf(line),
            providerName = "Test",
            providerId = "test",
        )
        val out = runBlocking { romanizer.annotate(document, romanize = true, furigana = false) }.lines.single()
        // ot ibeo, not o sibeo: the ㅅ belongs to the first word.
        assertEquals(listOf("ot", "i", "beo"), out.syllables.map { it.romanized })
    }

    @Test
    fun `punctuation beside the Korean does not cost a syllable its reading`() {
        val line = LyricLine(
            role = LineRole.LEAD,
            startMs = 0,
            endMs = 1500,
            text = "같이!",
            syllables = listOf(Syllable("같", 0, 750), Syllable("이!", 750, 1500, partOfWord = true)),
        )
        val document = LyricsDocument(
            kind = LyricsKind.SYLLABLE,
            lines = listOf(line),
            providerName = "Test",
            providerId = "test",
        )
        val out = runBlocking { romanizer.annotate(document, romanize = true, furigana = false) }.lines.single()
        assertEquals(listOf("ga", "chi!"), out.syllables.map { it.romanized })
    }

    @Test
    fun `an ㅎ that shares a close lets the other consonant move`() {
        assertEquals("sireo", read("싫어"))
        assertEquals("mana", read("많아"))
        assertEquals("japyeo", read("잡혀"))
    }

    @Test
    fun `the layout is told where the words are, so a word is not spaced out`() {
        val line = LyricLine(
            role = LineRole.LEAD,
            startMs = 0,
            endMs = 2000,
            text = "옷 입어",
            syllables = listOf(
                Syllable("옷", 0, 500),
                Syllable("입", 500, 1000),
                Syllable("어", 1000, 1500, partOfWord = true),
            ),
        )
        val document = LyricsDocument(
            kind = LyricsKind.SYLLABLE,
            lines = listOf(line),
            providerName = "Test",
            providerId = "test",
        )
        val out = runBlocking { romanizer.annotate(document, romanize = true, furigana = false) }.lines.single()
        // A gap before 입 because the lyric has one, and none before 어 because it is the same word.
        assertEquals(listOf(true, true, false), out.syllables.map { it.romanizedStartsWord })
        assertEquals("ot ibeo", out.romanized)
    }

    @Test
    fun `a span holding another script as well is read by the mixed path`() {
        val line = LyricLine(
            role = LineRole.LEAD,
            startMs = 0,
            endMs = 1000,
            text = "같이好",
            syllables = listOf(Syllable("같", 0, 500), Syllable("이好", 500, 1000, partOfWord = true)),
        )
        val document = LyricsDocument(
            kind = LyricsKind.SYLLABLE,
            lines = listOf(line),
            providerName = "Test",
            providerId = "test",
        )
        val out = runBlocking { romanizer.annotate(document, romanize = true, furigana = false) }.lines.single()
        val second = out.syllables[1].romanized
        // The chi the line gave it is kept, and the 好 is read as its own script.
        assertEquals(second, true, second?.startsWith("chi"))
        assertEquals(second, false, second?.contains('好'))
    }

    @Test
    fun `an ㅎ at the close disappears before ㅅ as well`() {
        assertEquals("joseumnida", read("좋습니다"))
        assertEquals("geureoseumnida", read("그렇습니다"))
    }

    @Test
    fun `clusters keep their ㄹ where the reading does`() {
        assertEquals("ilgo", read("읽고"))
        assertEquals("neolda", read("넓다"))
        assertEquals("yeodeol", read("여덟"))
    }

    @Test
    fun `aspiration and palatalization both apply where they meet`() {
        assertEquals("guchida", read("굳히다"))
    }

    @Test
    fun `text written as separate jamo still gets a reading`() {
        // Decomposed Hangul composes first, so it reads exactly as the precomposed form does.
        val decomposed = java.text.Normalizer.normalize("사랑해", java.text.Normalizer.Form.NFD)
        assertEquals("saranghae", read(decomposed))
    }

    @Test
    fun `a jamo standing on its own is read too, beside syllables`() {
        // ㅋㅋ is not a syllable, so [Hangul] reads nothing in it and ICU is asked instead.
        val out = read("내 ㅋㅋ")
        assertEquals(out, true, out?.startsWith("nae "))
        assertEquals(out, false, out?.any { it.code in 0x3130..0x318F })
    }

    @Test
    fun `a syllable of another script inside a Korean line is romanized as its own`() {
        val line = LyricLine(
            role = LineRole.LEAD,
            startMs = 0,
            endMs = 1500,
            text = "사랑 love",
            syllables = listOf(
                Syllable("사", 0, 500),
                Syllable("랑", 500, 1000, partOfWord = true),
                Syllable(" love", 1000, 1500),
            ),
        )
        val document = LyricsDocument(
            kind = LyricsKind.SYLLABLE,
            lines = listOf(line),
            providerName = "Test",
            providerId = "test",
        )
        val out = runBlocking { romanizer.annotate(document, romanize = true, furigana = false) }.lines.single()
        assertEquals(listOf("sa", "rang"), out.syllables.take(2).map { it.romanized })
    }
}
