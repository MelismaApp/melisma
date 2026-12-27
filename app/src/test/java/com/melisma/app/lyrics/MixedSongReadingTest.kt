package com.melisma.app.lyrics

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.melisma.app.MelismaApp
import com.melisma.app.media.PlaybackPosition
import com.melisma.app.media.PlayerSnapshot
import com.melisma.app.media.TrackInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/** A Japanese song with a Chinese verse: what is shown for the verse and what is offered to change it. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MixedSongReadingTest {

    private val app = ApplicationProvider.getApplicationContext<Context>() as MelismaApp
    private val track = TrackInfo("Two Tongues", "Marrow", "", 60_000)

    private fun play(vararg lines: String): LyricsState.Loaded {
        val words = lines.withIndex().joinToString("\n") { (i, line) -> "[00:%02d.00]%s".format(i * 4, line) }
        File(app.filesDir, "local-lyrics").apply { mkdirs() }.resolve("two_tongues-marrow-30.lrc").writeText(words)
        val held = app.container.media.javaClass.getDeclaredField("_snapshot").apply { isAccessible = true }.get(app.container.media)
        @Suppress("UNCHECKED_CAST")
        (held as MutableStateFlow<PlayerSnapshot>).value =
            PlayerSnapshot(track = track, playback = PlaybackPosition(positionMs = 1_000, durationMs = 60_000))
        return runBlocking {
            withTimeout(30_000) {
                app.container.lyrics.state.first { it is LyricsState.Loaded && it.document.lines.any { l -> l.romanized != null } } as LyricsState.Loaded
            }
        }
    }

    private fun check(expected: SpokenLanguage, verse: String, start: String, vararg song: String) {
        val line = play(*song).document.lines.first { it.text == verse }
        assertEquals(start, line.romanized!!.substringBefore(' '))
        assertEquals(expected, runBlocking { app.container.lyrics.readingsOf(track, line) }.language)
    }

    @Test
    fun `too little Cantonese to be sure of is read, and offered, as Mandarin`() = check(
        SpokenLanguage.MANDARIN, "你哋係咪喺度", "nǐ",
        "夜空の星座が遠い海岸線を照らす", "永遠に終わらない物語の始まり", "你哋係咪喺度", "窓の外は静かな雨の音楽", "小さな舟が港へ帰る時間",
    )

    @Test
    fun `and enough of it as Cantonese`() = check(
        SpokenLanguage.CANTONESE, "你哋係咪喺度", "nei5",
        "夜空の星座が遠い海岸線を照らす", "你哋係咪喺度", "佢話唔使等嘅啫", "我哋返咗屋企喇", "你睇吓嗰盞燈", "永遠に終わらない物語の始まり", "窓の外は静かな雨", "小さな舟が帰る", "夜はまだ終わらない", "遠い灯を数えて",
    )
}
