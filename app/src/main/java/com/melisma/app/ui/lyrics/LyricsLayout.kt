package com.melisma.app.ui.lyrics

import android.graphics.Paint
import android.graphics.Typeface
import com.melisma.app.lyrics.model.LineRole
import com.melisma.app.lyrics.model.LyricLine
import com.melisma.app.lyrics.model.Ruby
import com.melisma.app.lyrics.model.LyricsDocument
import com.melisma.app.lyrics.model.LyricsKind
import com.melisma.app.lyrics.model.Syllable
import com.melisma.app.util.isSpacelessScript
import java.text.BreakIterator

/**
 * Type metrics and the paints the renderer draws with.
 *
 * Everything is derived from one number — the lyric font size — so a single font-scale
 * setting moves the whole composition (line spacing, the defocus radius, the size of
 * the interlude dots) in proportion, exactly as the container-relative units in Spicy
 * Lyrics' stylesheet do.
 */
class LyricsMetrics(
    val fontSizePx: Float,
    val simpleMode: Boolean,
    val showSecondaryLine: Boolean,
    /** Null means the platform default; otherwise a family name such as `serif`. */
    val fontFamily: String? = null,
    /** Tighter spacing, for a small window or split screen. */
    val compact: Boolean = false,
) {
    val lineHeightPx: Float = fontSizePx * 1.1818182f
    val lineSpacingPx: Float = fontSizePx * (if (compact) 0.18f else 0.36f)
    val backgroundFontSizePx: Float = fontSizePx * 0.75f
    val secondaryFontSizePx: Float = fontSizePx * (if (compact) 0.4f else 0.44f)
    val dotFontSizePx: Float = fontSizePx * 1.3f

    /** Songwriter credits, sized as Spicy Lyrics sizes them: 0.47em at 60 % opacity. */
    val creditsFontSizePx: Float = fontSizePx * 0.47f

    /** The "provided by" line: 0.34em at 50 % opacity. */
    val providerFontSizePx: Float = fontSizePx * 0.34f

    /** Furigana: small enough to read as a gloss, large enough to actually read. */
    val rubyFontSizePx: Float = fontSizePx * 0.36f

    val leadPaint: Paint = paint(fontSizePx, 700)
    val backgroundPaint: Paint = paint(backgroundFontSizePx, 600)
    val secondaryPaint: Paint = paint(secondaryFontSizePx, 500)
    val dotPaint: Paint = paint(dotFontSizePx, 700)
    val creditsPaint: Paint = paint(creditsFontSizePx, 600)
    val providerPaint: Paint = paint(providerFontSizePx, 600)
    val rubyPaint: Paint = paint(rubyFontSizePx, 500)

    /** Vertical room a line needs above it once furigana is switched on. */
    val rubyHeightPx: Float = rubyFontSizePx * 1.3f

    /** CSS `0.32ch` — the gap Spicy Lyrics puts between words. */
    val wordGapPx: Float = 0.32f * leadPaint.measureText("0")

    val backgroundWordGapPx: Float = 0.32f * backgroundPaint.measureText("0")

    val dotGapPx: Float = dotFontSizePx * 0.14f

    val blurPerLinePx: Float = LyricsAnim.BLUR_PER_LINE_EM * fontSizePx
    val blurMaxPx: Float = LyricsAnim.BLUR_MAX_EM * fontSizePx

    private fun paint(size: Float, weight: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = size
        val base = fontFamily?.let { Typeface.create(it, Typeface.NORMAL) } ?: Typeface.SANS_SERIF
        typeface = Typeface.create(base, weight, false)
        isSubpixelText = true
        isLinearText = true
    }

    fun paintFor(role: LineRole): Paint =
        if (role == LineRole.BACKGROUND) backgroundPaint else leadPaint

    fun fontSizeFor(role: LineRole): Float =
        if (role == LineRole.BACKGROUND) backgroundFontSizePx else fontSizePx

    fun key(): String = "$fontSizePx|$simpleMode|$showSecondaryLine|$fontFamily|$compact"
}

/** One drawable piece of a line: a syllable, a whole word, a wrapped row, or a dot. */
class PlacedUnit(
    val text: String,
    /** Left edge, relative to the line's content box. */
    val x: Float,
    /** Baseline, relative to the line's top. */
    val baseline: Float,
    val width: Float,
    val startMs: Int,
    val endMs: Int,
    /** Vertical box the fill gradient sweeps through, relative to the line's top. */
    val gradientTop: Float,
    val gradientHeight: Float,
    val letters: List<PlacedLetter>? = null,
    val isDot: Boolean = false,
    /** Kana gloss to print above this unit, already in the script the reader chose. */
    val ruby: String? = null,
    val rubyX: Float = 0f,
    val rubyBaseline: Float = 0f,
    /**
     * The original characters this syllable's reading replaced, drawn small underneath it.
     *
     * A unit rather than a row of its own because the whole point is that you can see which
     * character the reading in front of you came from — so it is centred on the syllable and swept
     * on the syllable's own timings, filling in step with the word above it.
     */
    val under: String? = null,
    val underX: Float = 0f,
    val underBaseline: Float = 0f,
    val underGradientTop: Float = 0f,
    val underGradientHeight: Float = 0f,
) {
    /**
     * Wall clock (`elapsedRealtime`) at which this unit became the active one.
     *
     * Only used by [com.melisma.app.settings.TextAnimationStyle.ANIMATE], which runs
     * the fill sweep at a steady rate from that moment instead of deriving it from the
     * reported playhead every frame.
     */
    var sweepStartedAt: Long = 0L

    val centerX: Float get() = x + width / 2f
    val springs: UnitSprings = UnitSprings(
        scaleStart = if (isDot) LyricsAnim.dotScale.at(0f) else LyricsAnim.wordScale.at(0f),
        yOffsetStart = if (isDot) LyricsAnim.dotYOffset.at(0f) else LyricsAnim.wordYOffset.at(0f),
        glowStart = if (isDot) LyricsAnim.dotGlow.at(0f) else LyricsAnim.glow.at(0f),
        opacityStart = if (isDot) 0.35f else null,
        dot = isDot,
    )
}

class PlacedLetter(
    val text: String,
    val x: Float,
    val width: Float,
    val startMs: Int,
    val endMs: Int,
) {
    val centerX: Float get() = x + width / 2f
    val springs: UnitSprings = UnitSprings(
        scaleStart = LyricsAnim.letterScale.at(0f),
        yOffsetStart = LyricsAnim.letterYOffset.at(0f),
        glowStart = LyricsAnim.glow.at(0f),
    )
}

/** A wrapped row of plain text — used for the translation shown under a line. */
class TextRow(val text: String, val x: Float, val baseline: Float)

class LineLayout(
    val source: LyricLine,
    val index: Int,
    val units: List<PlacedUnit>,
    val secondaryRows: List<TextRow>,
    /**
     * The same text as [units], but pre-joined one string per wrapped row.
     *
     * A line that is not the active one is drawn as a single flat pass, so this saves
     * one `drawText` (and one blur) per syllable on every line on screen — which is most
     * of them.
     */
    val flatRows: List<TextRow>,
    val contentHeight: Float,
    val height: Float,
    val top: Float,
    val alignRight: Boolean,
) {
    /**
     * What the renderer last parked this line's springs at, or -1 if they may have moved since.
     * See `LyricsRenderer.resetLineSprings`.
     */
    var parkedAs: Int = -1

    /** Where its content box begins across the page. */
    var left: Float = 0f

    val role: LineRole get() = source.role
    val isInterlude: Boolean get() = source.isInterlude
    val startMs: Int get() = source.startMs
    val endMs: Int get() = source.endMs
    val bottom: Float get() = top + height

    /** Springs for the line as a whole: only line-synced lyrics use these. */
    val springs: UnitSprings = UnitSprings(
        scaleStart = 1f,
        yOffsetStart = 0f,
        glowStart = 0f,
    )

    /**
     * Whole-line scale and opacity, for Minimal mode — where a sung line does not merely
     * dim, it shrinks slightly and fades out of the page altogether.
     */
    val minimalScale = com.melisma.app.core.Spring(1f, 1.5f, 1f)
    val minimalOpacity = com.melisma.app.core.Spring(1f, 1.9f, 1f)

    /** For Flow: the light's course along the words, and how bright the line is while it waits. */
    internal val flowSweep: FlowSweep by lazy(LazyThreadSafetyMode.NONE) { FlowSweep(units) }
    var flowDim: Float = Float.NaN
}

/**
 * A line of the credits block drawn after the last lyric — songwriters, then the source.
 *
 * Spicy Lyrics puts these inside the scroll area rather than in the chrome, so they read
 * as the end of the song rather than as app furniture. Same here.
 */
class FooterRow(
    val text: String,
    val x: Float,
    val baseline: Float,
    val sizePx: Float,
    val alpha: Float,
    val bold: Boolean,
    /** Where this row leads when tapped; null for the source's own row, which the caller knows. */
    val url: String? = null,
)

class LyricsLayout(
    val document: LyricsDocument,
    val lines: List<LineLayout>,
    val footer: List<FooterRow>,
    val contentHeight: Float,
    val metrics: LyricsMetrics,
    val widthPx: Float,
) {
    /**
     * Index of the line the playhead is inside.
     *
     * Background lines are skipped: they sit inside their lead line's window, so
     * letting one win would make the highlight jump back and forth between a line and
     * its own backing vocal.
     */
    fun activeIndexAt(positionMs: Int): Int {
        var result = -1
        for (line in lines) {
            if (line.role == LineRole.BACKGROUND) continue
            if (line.startMs <= positionMs) result = line.index else break
        }
        return result
    }

    fun lineAt(y: Float): LineLayout? = lines.firstOrNull { y >= it.top && y < it.bottom }

    /** Whether [y], in content coordinates, falls on the songwriters-and-source footer. */
    fun footerAt(y: Float): Boolean {
        val first = footer.firstOrNull() ?: return false
        val last = footer.last()
        return y >= first.baseline - first.sizePx * 1.2f && y <= last.baseline + last.sizePx * 0.5f
    }

    /** The footer row under [y], so a tap on a credited person goes to that person. */
    fun footerRowAt(y: Float): FooterRow? {
        if (!footerAt(y)) return null
        return footer.firstOrNull { y <= it.baseline + it.sizePx * 0.5f } ?: footer.last()
    }
}

/**
 * Turns a [LyricsDocument] into absolute positions.
 *
 * Done once per (document, width, style) rather than per frame — the renderer then only
 * has to decide colour, scale and lift, which is what keeps a 60 fps draw affordable.
 */
object LyricsLayoutBuilder {

    /** A syllable held for at least this long is broken into individually animated letters. */
    private const val EMPHASIS_MIN_DURATION_MS = 1_000

    /** Beyond this many characters, letter-level emphasis stops reading as deliberate. */
    private const val EMPHASIS_MAX_LETTERS = 12

    /** Emphasised letters finish slightly before the syllable does, as Spicy Lyrics does. */
    private const val EMPHASIS_TAIL_MS = 250

    fun build(
        document: LyricsDocument,
        metrics: LyricsMetrics,
        widthPx: Float,
        useRomanization: Boolean,
        showTranslation: Boolean,
        /**
         * Keep the original characters, small, under a line the reading replaced.
         *
         * A romanization is lossy in a way a translation is not, and for Chinese it is lossy in a
         * way nothing can repair: ICU gives each character one fixed reading with no regard for the
         * word it is in, so 音乐 romanizes as `yin le` rather than *yinyue* and 银行 as `yin xing`
         * rather than *yinhang*. The characters are the only thing that disambiguates, so this keeps
         * them on screen instead of pretending the reading is complete.
         */
        showOriginal: Boolean = false,
        duetPadding: Boolean = true,
        showCredits: Boolean = true,
        /** Null switches furigana off; true renders it as hiragana, false as katakana. */
        furiganaHiragana: Boolean? = null,
    ): LyricsLayout {
        // Reserve the ruby band across the whole document rather than per line, so the
        // spacing does not jump between a line with kanji and one without.
        val rubyRoom = furiganaHiragana != null && document.lines.any { line ->
            line.syllables.any { !it.kana.isNullOrBlank() } || line.furigana.isNotEmpty()
        }
        val hasDuet = document.lines.any { it.oppositeAligned }
        // A duet gets a wide inset so the two voices read as separate columns; a single
        // voice only gets the small trailing inset every line has.
        val insetPx = if (hasDuet && duetPadding) widthPx * 0.15f else widthPx * 0.05f

        val out = ArrayList<LineLayout>(document.lines.size)
        var y = 0f

        for ((index, line) in document.lines.withIndex()) {
            val alignRight = line.oppositeAligned != line.rtl
            val maxWidth = (widthPx - insetPx).coerceAtLeast(metrics.fontSizePx * 2f)

            // A line timed as one block carries its readings against the text, and the plain layout
            // is the one that places those; its single window sweeps the line as it did before.
            val oneBlockWithReadings = rubyRoom && line.furigana.isNotEmpty() && line.isOneBlock
            val layout = when {
                line.isInterlude -> interludeLayout(line, index, metrics, maxWidth, alignRight, y)
                line.syllables.isNotEmpty() && document.kind == LyricsKind.SYLLABLE && !oneBlockWithReadings ->
                    syllableLayout(
                        line, index, metrics, maxWidth, alignRight, y,
                        useRomanization, showTranslation, showOriginal,
                        if (rubyRoom) furiganaHiragana else null,
                    )

                else -> plainLayout(
                    line, index, metrics, maxWidth, alignRight, y,
                    useRomanization, showTranslation, showOriginal,
                    timed = document.kind != LyricsKind.STATIC,
                    furiganaHiragana = if (rubyRoom) furiganaHiragana else null,
                )
            }
            // The room left beside a line is on the side it does not start from.
            if (alignRight) layout.left = insetPx
            out += layout
            y += layout.height
        }

        val footer = if (showCredits) {
            buildFooter(document, metrics, widthPx - insetPx, y)
        } else {
            emptyList()
        }
        val footerHeight = footer.sumOf { (it.sizePx * 1.5f).toDouble() }.toFloat()

        return LyricsLayout(document, out, footer, y + footerHeight, metrics, widthPx)
    }

    private fun buildFooter(
        document: LyricsDocument,
        metrics: LyricsMetrics,
        maxWidth: Float,
        top: Float,
    ): List<FooterRow> {
        val rows = ArrayList<FooterRow>(4)
        var y = top + metrics.lineSpacingPx

        if (document.songWriters.isNotEmpty()) {
            val text = document.songWriters.joinToString(", ")
            for (row in wrap(text, metrics.creditsPaint, maxWidth)) {
                y += metrics.creditsFontSizePx * 1.5f
                rows += FooterRow(
                    text = row,
                    x = 0f,
                    baseline = y - metrics.creditsFontSizePx * 0.4f,
                    sizePx = metrics.creditsFontSizePx,
                    alpha = 0.6f,
                    bold = true,
                )
            }
        }

        val provider = document.providerName.takeIf { it.isNotBlank() }
        if (provider != null) {
            for (row in wrap("Lyrics from $provider", metrics.providerPaint, maxWidth)) {
                y += metrics.providerFontSizePx * 1.5f
                rows += FooterRow(
                    text = row,
                    x = 0f,
                    baseline = y - metrics.providerFontSizePx * 0.4f,
                    sizePx = metrics.providerFontSizePx,
                    alpha = 0.5f,
                    bold = false,
                )
            }
        }
        // The people behind a community sync, each on a row that leads to them.
        for (credit in document.credits) {
            for (row in wrap(credit.text, metrics.providerPaint, maxWidth)) {
                y += metrics.providerFontSizePx * 1.5f
                rows += FooterRow(
                    text = row,
                    x = 0f,
                    baseline = y - metrics.providerFontSizePx * 0.4f,
                    sizePx = metrics.providerFontSizePx,
                    alpha = 0.5f,
                    bold = false,
                    url = credit.url,
                )
            }
        }
        return rows
    }

    // ---- syllable-timed lines ----------------------------------------------

    private fun syllableLayout(
        line: LyricLine,
        index: Int,
        metrics: LyricsMetrics,
        maxWidth: Float,
        alignRight: Boolean,
        top: Float,
        useRomanization: Boolean,
        showTranslation: Boolean,
        showOriginal: Boolean,
        furiganaHiragana: Boolean?,
    ): LineLayout {
        val paint = metrics.paintFor(line.role)
        val gap = if (line.role == LineRole.BACKGROUND) {
            metrics.backgroundWordGapPx
        } else {
            metrics.wordGapPx
        }
        val fontSize = metrics.fontSizeFor(line.role)
        val rubyRoom = if (furiganaHiragana != null) metrics.rubyHeightPx else 0f

        // Group syllables into words: a syllable flagged partOfWord continues the
        // previous one, and a word is the smallest thing a line break may fall between.
        val words = ArrayList<MutableList<Syllable>>()
        for (syllable in line.syllables) {
            if (syllable.partOfWord && words.isNotEmpty()) {
                words.last() += syllable
            } else {
                words += mutableListOf(syllable)
            }
        }

        // Japanese, Chinese and Korean are written without spaces, so a romanized
        // syllable has no gap to inherit from the original and the Latin text would run
        // together as `kiminokoega`. A narrow gap restores the word boundaries the
        // reading needs without fragmenting the line into separate words.
        val romanizedGap = metrics.wordGapPx * 0.55f

        val hasSyllableRomanization = line.syllables.any { !it.romanized.isNullOrBlank() }

        // RTL text is shaped as a run; splitting it per syllable would break the joins,
        // so each word stays whole and takes its syllables' combined window.
        val displayWords: List<List<DisplayPiece>> = words.map { word ->
            if (line.rtl) {
                listOf(
                    DisplayPiece(
                        text = word.joinToString("") { pieceText(it, useRomanization) },
                        startMs = word.minOf { it.startMs },
                        endMs = word.maxOf { it.endMs },
                        leadingGap = 0f,
                        ruby = null,
                        // Only when a reading actually replaced the text. An RTL script has no
                        // romanizer at all, so without this check the word was drawn as itself and
                        // then again underneath itself.
                        under = if (
                            showOriginal && useRomanization &&
                            word.any { !it.romanized.isNullOrBlank() }
                        ) {
                            word.joinToString("") { it.text }.takeIf { it.isNotBlank() }
                        } else {
                            null
                        },
                    ),
                )
            } else {
                word.mapIndexed { pieceIndex, syllable ->
                    val ruby = if (furiganaHiragana != null && !useRomanization) {
                        syllable.kana?.let { kanaIn(it, furiganaHiragana) }
                    } else {
                        null
                    }
                    val romanizedFromSpaceless = useRomanization &&
                        !syllable.romanized.isNullOrBlank() &&
                        isSpacelessScript(syllable.text)
                    // Trust the analyser when it told us where the words are; otherwise
                    // space every syllable, which is at least always readable.
                    val startsWord = syllable.romanizedStartsWord != false
                    DisplayPiece(
                        text = pieceText(syllable, useRomanization),
                        startMs = syllable.startMs,
                        endMs = syllable.endMs,
                        leadingGap = if (pieceIndex > 0 && romanizedFromSpaceless && startsWord) {
                            romanizedGap
                        } else {
                            0f
                        },
                        ruby = ruby,
                        // Only where the reading took this syllable's place. A syllable the
                        // romanizer left alone is already showing its own characters.
                        under = if (showOriginal && useRomanization &&
                            !syllable.romanized.isNullOrBlank()
                        ) {
                            syllable.text.takeIf { it.isNotBlank() }
                        } else {
                            null
                        },
                    )
                }
            }
        }

        // A word wider than the screen has to be broken somewhere, and syllables are the place.
        //
        // This is not a rare case. `partOfWord` is derived from the absence of a space, and Chinese
        // is written without spaces — so an entire Chinese line arrives as one word. In the original
        // characters that usually fits; romanized it is around three times wider, and the row loop
        // below places a too-wide word anyway rather than breaking it, so the line ran off the side
        // of the screen.
        //
        // Splitting between syllables rather than between characters keeps each piece's own timing
        // window intact, so the karaoke fill still follows the singing across the break.
        val layoutWords = ArrayList<List<DisplayPiece>>(displayWords.size)
        for (word in displayWords) {
            val width = word.sumOf { (paint.measureText(it.text) + it.leadingGap).toDouble() }
            if (width <= maxWidth) {
                layoutWords += word
                continue
            }

            // A piece wider than a row has to be broken inside itself.
            //
            // A whole line can arrive as a *single* syllable — TTML from the cache server does exactly
            // that for Chinese, where there are no spaces to split spans on — and Apple times phrases
            // like 用言語完整表 as one syllable beside 達, so there is no boundary between syllables
            // to use and the piece ran off the screen. RTL is excluded: the run is shaped as a whole
            // and cutting it would break the joins.
            val pieces = if (line.rtl) word else word.flatMap { splitPiece(it, paint, maxWidth, gap) }

            if (pieces.size < 2) {
                // A single piece that even `wrap` could not divide — one enormous grapheme. Nothing
                // to be done but let it overflow, which at least looks like the text it is.
                layoutWords += pieces
                continue
            }

            var chunk = mutableListOf<DisplayPiece>()
            var chunkWidth = 0f
            for (piece in pieces) {
                val bare = paint.measureText(piece.text)
                if (chunk.isNotEmpty() && chunkWidth + piece.leadingGap + bare > maxWidth) {
                    layoutWords += chunk
                    chunk = mutableListOf()
                    chunkWidth = 0f
                }
                if (chunk.isEmpty()) {
                    // A gap that sat between two syllables must not indent the start of a row.
                    // Everything but the gap survives: dropping `under` here lost one character
                    // from the row underneath at every wrap, and a spaceless Chinese line is one
                    // long word, so it wrapped often.
                    chunk += DisplayPiece(
                        piece.text, piece.startMs, piece.endMs, 0f, piece.ruby, piece.under,
                    )
                    chunkWidth = bare
                } else {
                    chunk += piece
                    chunkWidth += piece.leadingGap + bare
                }
            }
            if (chunk.isNotEmpty()) layoutWords += chunk
        }

        // Measure, then greedily wrap by word.
        val wordWidths = layoutWords.map { pieces ->
            pieces.sumOf { (paint.measureText(it.text) + it.leadingGap).toDouble() }.toFloat()
        }

        val rows = ArrayList<MutableList<Int>>()
        var rowWidth = 0f
        rows += mutableListOf<Int>()
        for ((wordIndex, width) in wordWidths.withIndex()) {
            val needed = if (rows.last().isEmpty()) width else rowWidth + gap + width
            if (needed > maxWidth && rows.last().isNotEmpty()) {
                rows += mutableListOf<Int>()
                rowWidth = width
            } else {
                rowWidth = needed
            }
            rows.last() += wordIndex
        }
        if (rows.last().isEmpty()) rows.removeAt(rows.lastIndex)

        // Reserved per row, because a wrapped line needs the band under every row it occupies —
        // and only when this line actually has characters to put there. Reserving it for every
        // syllable-timed line gave an empty row under the English lines of a mixed-language song.
        val underRoom = if (layoutWords.any { pieces -> pieces.any { it.under != null } }) {
            metrics.secondaryFontSizePx * 1.35f
        } else {
            0f
        }
        val lineHeight = fontSize * 1.1818182f + rubyRoom + underRoom

        val units = ArrayList<PlacedUnit>(line.syllables.size)
        val flatRows = ArrayList<TextRow>(rows.size)
        val contentHeight = rows.size * lineHeight
        val gradientTop = 0f

        for ((rowIndex, row) in rows.withIndex()) {
            val widthOfRow = row.sumOf { wordWidths[it].toDouble() }.toFloat() +
                gap * (row.size - 1).coerceAtLeast(0)
            val rowStartX = if (alignRight) maxWidth - widthOfRow else 0f
            var x = rowStartX
            val baseline = rowIndex * lineHeight + rubyRoom +
                (lineHeight - rubyRoom - underRoom) * 0.78f
            val rowText = StringBuilder()

            val orderedRow = if (line.rtl) row.reversed() else row
            for (wordIndex in orderedRow) {
                if (rowText.isNotEmpty()) rowText.append(' ')
                for (piece in layoutWords[wordIndex]) {
                    x += piece.leadingGap
                    if (piece.leadingGap > 0f && rowText.isNotEmpty()) rowText.append(' ')
                    val width = paint.measureText(piece.text)
                    units += placeUnit(
                        piece = piece,
                        paint = paint,
                        x = x,
                        baseline = baseline,
                        width = width,
                        rowTop = rowIndex * lineHeight,
                        rowHeight = lineHeight,
                        gradientTop = gradientTop,
                        rubyPaint = metrics.rubyPaint,
                        rubyBaseline = rowIndex * lineHeight + metrics.rubyFontSizePx * 1.05f,
                        underPaint = metrics.secondaryPaint,
                        underBaseline = rowIndex * lineHeight + lineHeight -
                            metrics.secondaryFontSizePx * 0.35f,
                    )
                    rowText.append(piece.text)
                    x += width
                }
                x += gap
            }
            // Its spaces are the font's own and wider than the gaps above, so set from the left it would end
            // past the edge, and each row by a different amount.
            val flat = rowText.toString()
            flatRows += TextRow(flat, if (alignRight) maxWidth - paint.measureText(flat) else 0f, baseline)
        }

        // A romanization that exists only for the whole line cannot be swapped in per
        // syllable — the community corpus writes it mora by mora (`fu ka n ze n na bo ku
        // wo` against six sung syllables), so there is no honest way to map one onto the
        // other. Rather than guess an alignment and desynchronise the karaoke, the
        // original text keeps its timings and the reading is shown underneath.
        val lineRomanization = if (useRomanization && !hasSyllableRomanization) {
            line.romanized?.takeIf { it.isNotBlank() }
        } else {
            null
        }

        val secondary = secondaryRows(
            line, metrics, maxWidth, alignRight, contentHeight, showTranslation,
            romanization = lineRomanization,
            // Nothing here: a syllable-timed line carries its characters per syllable, aligned
            // under the reading they belong to, which a wrapped row of text cannot do.
            original = null,
        )
        val secondaryHeight = secondary.size * metrics.secondaryFontSizePx * 1.35f

        return LineLayout(
            source = line,
            index = index,
            units = units,
            secondaryRows = secondary,
            flatRows = flatRows,
            contentHeight = contentHeight + secondaryHeight,
            height = contentHeight + secondaryHeight + metrics.lineSpacingPx,
            top = top,
            alignRight = alignRight,
        )
    }

    private class DisplayPiece(
        val text: String,
        val startMs: Int,
        val endMs: Int,
        /** Extra space in front of this piece, inside its word. */
        val leadingGap: Float,
        val ruby: String?,
        val under: String? = null,
    )

    /**
     * [piece] broken into parts no wider than [maxWidth], or [piece] itself if it fits. The window is
     * shared out in proportion to length, which is what `emphasisLetters` already does to make a held
     * syllable light up letter by letter, so the fill still tracks the singing. A part that followed
     * a space keeps [gap] in front of it, so it only shares a row with the part before where the
     * space would have fitted too.
     */
    private fun splitPiece(
        piece: DisplayPiece,
        paint: Paint,
        maxWidth: Float,
        gap: Float,
    ): List<DisplayPiece> {
        val text = piece.text
        if (paint.measureText(text) <= maxWidth) return listOf(piece)
        val parts = wrap(text, paint, maxWidth)
        if (parts.size < 2) return listOf(piece)

        val span = (piece.endMs - piece.startMs).coerceAtLeast(0)
        val unders = piece.under?.let { underShares(it, parts) }
        var from = 0
        return parts.mapIndexed { index, part ->
            val at = text.indexOf(part, from).coerceAtLeast(from)
            from = at + part.length
            DisplayPiece(
                text = part,
                startMs = piece.startMs + span * at / text.length,
                endMs = if (index == parts.lastIndex) {
                    piece.endMs
                } else {
                    piece.startMs + span * from / text.length
                },
                leadingGap = when {
                    index == 0 -> piece.leadingGap
                    text[at - 1] == ' ' -> gap
                    else -> 0f
                },
                // No ruby on the parts: a kana gloss is centred over the syllable it reads, and
                // there is no honest place to put it once that syllable is in pieces.
                ruby = null,
                under = unders?.get(index),
            )
        }
    }

    /**
     * The original characters under a broken piece, cut to match its [parts]: a character to each
     * reading when they pair up, as a Chinese syllable's pinyin does, and in proportion to length
     * otherwise.
     */
    private fun underShares(under: String, parts: List<String>): List<String?> {
        val characters = graphemesOf(under)
        val readings = parts.map { part -> part.split(' ').count { it.isNotEmpty() } }
        val paired = ' ' !in under && readings.sum() == characters.size
        val weights = if (paired) readings else parts.map { it.length }
        val total = weights.sum().coerceAtLeast(1)
        var taken = 0
        var weight = 0
        return weights.map { share ->
            weight += share
            val end = (characters.size * weight + total / 2) / total
            characters.subList(taken, end).joinToString("").also { taken = end }.takeIf { it.isNotBlank() }
        }
    }

    /** Katakana as the analyser gives it, or hiragana if that is what was asked for. */
    private fun kanaIn(katakana: String, hiragana: Boolean): String {
        if (!hiragana) return katakana
        return buildString(katakana.length) {
            for (c in katakana) {
                append(if (c in '\u30a1'..'\u30f6') c - 0x60 else c)
            }
        }
    }

    private fun pieceText(syllable: Syllable, useRomanization: Boolean): String =
        if (useRomanization) syllable.romanized?.takeIf { it.isNotBlank() } ?: syllable.text
        else syllable.text

    private fun placeUnit(
        piece: DisplayPiece,
        paint: Paint,
        x: Float,
        baseline: Float,
        width: Float,
        rowTop: Float,
        rowHeight: Float,
        gradientTop: Float,
        rubyPaint: Paint,
        rubyBaseline: Float,
        underPaint: Paint,
        underBaseline: Float,
    ): PlacedUnit {
        val letters = emphasisLetters(piece, paint, x)
        val rubyWidth = piece.ruby?.let { rubyPaint.measureText(it) } ?: 0f
        val underWidth = piece.under?.let { underPaint.measureText(it) } ?: 0f
        return PlacedUnit(
            text = piece.text,
            x = x,
            baseline = baseline,
            width = width,
            startMs = piece.startMs,
            endMs = piece.endMs,
            // The sweep runs through the syllable's own row box, so each word lights up
            // top-to-bottom as it is sung rather than the whole line washing over.
            gradientTop = rowTop + gradientTop,
            gradientHeight = rowHeight,
            letters = letters,
            ruby = piece.ruby,
            // Centred over the syllable it glosses, which is what makes it read as ruby
            // rather than as another line of text.
            rubyX = x + (width - rubyWidth) / 2f,
            rubyBaseline = rubyBaseline,
            under = piece.under,
            // Centred on the syllable for the same reason ruby is: the alignment is the message.
            underX = x + (width - underWidth) / 2f,
            underBaseline = underBaseline,
            // Its own sweep box, so the gradient reads correctly on the small text instead of
            // picking up whatever colour the word's box happens to have at that height.
            underGradientTop = underBaseline - underPaint.textSize,
            underGradientHeight = underPaint.textSize * 1.35f,
        )
    }

    /**
     * Split a long-held syllable into letters, each with its own slice of the window.
     *
     * This is what makes a held note *look* held: the letters of "aliiiive" light up one
     * after another instead of the whole word sitting bright for two seconds.
     */
    private fun emphasisLetters(
        piece: DisplayPiece,
        paint: Paint,
        originX: Float,
    ): List<PlacedLetter>? {
        val duration = piece.endMs - piece.startMs
        if (duration < EMPHASIS_MIN_DURATION_MS) return null

        val graphemes = graphemesOf(piece.text)
        if (graphemes.size < 2 || graphemes.size > EMPHASIS_MAX_LETTERS) return null

        val start = piece.startMs
        val end = (piece.endMs - EMPHASIS_TAIL_MS).coerceAtLeast(start + 1)
        val each = (end - start).toFloat() / graphemes.size

        var x = originX
        return graphemes.mapIndexed { index, grapheme ->
            val width = paint.measureText(grapheme)
            val letter = PlacedLetter(
                text = grapheme,
                x = x,
                width = width,
                startMs = (start + index * each).toInt(),
                endMs = (start + (index + 1) * each).toInt(),
            )
            x += width
            letter
        }
    }

    private fun graphemesOf(text: String): List<String> {
        val iterator = BreakIterator.getCharacterInstance()
        iterator.setText(text)
        val out = ArrayList<String>(text.length)
        var start = iterator.first()
        var end = iterator.next()
        while (end != BreakIterator.DONE) {
            out += text.substring(start, end)
            start = end
            end = iterator.next()
        }
        return out
    }

    // ---- line-timed and untimed lines --------------------------------------

    private fun plainLayout(
        line: LyricLine,
        index: Int,
        metrics: LyricsMetrics,
        maxWidth: Float,
        alignRight: Boolean,
        top: Float,
        useRomanization: Boolean,
        showTranslation: Boolean,
        showOriginal: Boolean,
        timed: Boolean,
        furiganaHiragana: Boolean? = null,
    ): LineLayout {
        val paint = metrics.paintFor(line.role)
        val fontSize = metrics.fontSizeFor(line.role)
        val romanizedText = line.romanized?.takeIf { it.isNotBlank() }.takeIf { useRomanization }
        val text = romanizedText ?: line.text

        // Furigana glosses the characters, so only while they are what is shown.
        val rubies = if (furiganaHiragana != null && romanizedText == null) line.furigana else emptyList()
        val rubyRoom = if (furiganaHiragana != null) metrics.rubyHeightPx else 0f
        val lineHeight = fontSize * 1.1818182f + rubyRoom
        val endMs = if (timed) line.endMs else line.startMs

        val rows: List<String>
        val units: List<PlacedUnit>
        val flatRows: List<TextRow>
        val rubied = if (rubies.isNotEmpty()) rubyRows(text, rubies, paint, maxWidth) else null
        if (rubied != null) {
            // Readings over their characters: a unit per piece, so each reading has a place; the
            // flat row is the pieces joined, so the quiet drawing matches the lit one.
            rows = rubied.map { row -> row.joinToString("") { piece -> (if (piece.spaceBefore) " " else "") + piece.text } }
            val contentHeight = rows.size * lineHeight
            val spaceWidth = paint.measureText(" ")
            val placed = ArrayList<PlacedUnit>()
            val flat = ArrayList<TextRow>(rows.size)
            for ((rowIndex, row) in rubied.withIndex()) {
                val rowWidth = row.sumOf { piece ->
                    (paint.measureText(piece.text) + if (piece.spaceBefore) spaceWidth else 0f).toDouble()
                }.toFloat()
                val rowStartX = if (alignRight) maxWidth - rowWidth else 0f
                val baseline = rowIndex * lineHeight + rubyRoom + (lineHeight - rubyRoom) * 0.78f
                var x = rowStartX
                for (piece in row) {
                    if (piece.spaceBefore) x += spaceWidth
                    val width = paint.measureText(piece.text)
                    val ruby = piece.kana?.let { kanaIn(it, furiganaHiragana!!) }
                    val rubyWidth = ruby?.let { metrics.rubyPaint.measureText(it) } ?: 0f
                    // Centred over the characters it reads, which may be only part of the word.
                    val glossedFrom = paint.measureText(piece.text, 0, piece.rubyStart)
                    val glossedWidth = paint.measureText(piece.text, piece.rubyStart, piece.rubyEnd)
                    placed += PlacedUnit(
                        text = piece.text,
                        x = x,
                        baseline = baseline,
                        width = width,
                        startMs = line.startMs,
                        endMs = endMs,
                        gradientTop = 0f,
                        gradientHeight = contentHeight,
                        ruby = ruby,
                        rubyX = x + glossedFrom + (glossedWidth - rubyWidth) / 2f,
                        rubyBaseline = rowIndex * lineHeight + metrics.rubyFontSizePx * 1.05f,
                    )
                    x += width
                }
                flat += TextRow(rows[rowIndex], rowStartX, baseline)
            }
            units = placed
            flatRows = flat
        } else {
            rows = wrap(text, paint, maxWidth)
            val contentHeight = rows.size * lineHeight
            // One unit per wrapped row, all sharing the line's window. The gradient box
            // spans the whole line so the sweep runs continuously down through the rows
            // instead of restarting on each one.
            units = rows.mapIndexed { rowIndex, rowText ->
                val width = paint.measureText(rowText)
                val x = if (alignRight) maxWidth - width else 0f
                PlacedUnit(
                    text = rowText,
                    x = x,
                    baseline = rowIndex * lineHeight + rubyRoom + (lineHeight - rubyRoom) * 0.78f,
                    width = width,
                    startMs = line.startMs,
                    endMs = endMs,
                    gradientTop = 0f,
                    gradientHeight = contentHeight,
                )
            }
            flatRows = units.map { TextRow(it.text, it.x, it.baseline) }
        }
        val contentHeight = rows.size * lineHeight

        // No syllables to desynchronise here, so the romanization simply replaces the
        // text above and needs no row of its own.
        val secondary = secondaryRows(
            line, metrics, maxWidth, alignRight, contentHeight, showTranslation,
            romanization = null,
            original = if (showOriginal && romanizedText != null) {
                line.text.takeIf { it.isNotBlank() }
            } else {
                null
            },
        )
        val secondaryHeight = secondary.size * metrics.secondaryFontSizePx * 1.35f

        return LineLayout(
            source = line,
            index = index,
            units = units,
            secondaryRows = secondary,
            flatRows = flatRows,
            contentHeight = contentHeight + secondaryHeight,
            height = contentHeight + secondaryHeight + metrics.lineSpacingPx,
            top = top,
            alignRight = alignRight,
        )
    }

    /**
     * A piece of a row: a word or a run between words, the reading over `text[rubyStart until
     * rubyEnd]` if it has one, and whether a space precedes it.
     */
    private data class RubyPiece(
        val text: String,
        val kana: String?,
        val spaceBefore: Boolean,
        val rubyStart: Int = 0,
        val rubyEnd: Int = text.length,
    )

    /**
     * [text] cut at every reading's edges and at spaces, then wrapped by piece so a reading is
     * never split from its characters. A piece too wide for a row on its own — a long run of kana
     * between two kanji is the usual one — is broken the way a plain row would be; a reading that
     * wide loses its gloss, since there is no one place left to put it.
     */
    private fun rubyRows(text: String, rubies: List<Ruby>, paint: Paint, maxWidth: Float): List<List<RubyPiece>>? {
        val pieces = ArrayList<RubyPiece>()
        var at = 0
        var spaceBefore = false
        fun plain(segment: String) {
            // Split at spaces, each a break opportunity; the space itself becomes a flag.
            for ((index, word) in segment.split(' ').withIndex()) {
                if (index > 0) spaceBefore = true
                if (word.isEmpty()) continue
                pieces += RubyPiece(word, null, spaceBefore)
                spaceBefore = false
            }
        }
        for (ruby in rubies.sortedBy { it.wordStart }) {
            val wordStart = minOf(ruby.wordStart, ruby.start)
            val wordEnd = maxOf(ruby.wordEnd, ruby.end)
            if (wordStart < at || wordEnd > text.length || ruby.start >= ruby.end) continue
            if (wordStart > at) plain(text.substring(at, wordStart))
            pieces += RubyPiece(
                text.substring(wordStart, wordEnd), ruby.kana, spaceBefore,
                rubyStart = ruby.start - wordStart, rubyEnd = ruby.end - wordStart,
            )
            spaceBefore = false
            at = wordEnd
        }
        if (at < text.length) plain(text.substring(at))
        if (pieces.isEmpty()) return null

        val spaceWidth = paint.measureText(" ")
        val rows = ArrayList<MutableList<RubyPiece>>()
        var rowWidth = 0f
        fun newRow() {
            rows += mutableListOf<RubyPiece>()
            rowWidth = 0f
        }
        fun place(piece: RubyPiece, width: Float) {
            val lead = if (piece.spaceBefore && rows.last().isNotEmpty()) spaceWidth else 0f
            if (rows.last().isNotEmpty() && rowWidth + lead + width > maxWidth) newRow()
            // A row never starts with a space.
            rows.last() += if (rows.last().isEmpty()) piece.copy(spaceBefore = false) else piece
            rowWidth += (if (rows.last().size > 1 && piece.spaceBefore) spaceWidth else 0f) + width
        }
        newRow()
        for (piece in pieces) {
            val width = paint.measureText(piece.text)
            if (width <= maxWidth) {
                place(piece, width)
                continue
            }
            // Wider than a row on its own. Japanese wraps anywhere, so the run is laid down
            // character by character from wherever the row has got to; a reading that wide has
            // nowhere to go, so its characters are laid down without it.
            var first = true
            for (grapheme in graphemesOf(piece.text)) {
                val graphemeWidth = paint.measureText(grapheme)
                val lead = if (first && piece.spaceBefore && rows.last().isNotEmpty()) spaceWidth else 0f
                if (rows.last().isNotEmpty() && rowWidth + lead + graphemeWidth > maxWidth) newRow()
                val last = rows.last()
                if (last.isNotEmpty() && last.last().kana == null && !(first && piece.spaceBefore)) {
                    // Continue the run already on this row rather than placing every character.
                    last[last.lastIndex] = last.last().copy(text = last.last().text + grapheme)
                    rowWidth += graphemeWidth
                } else {
                    last += RubyPiece(grapheme, null, spaceBefore = first && piece.spaceBefore && last.isNotEmpty())
                    rowWidth += lead + graphemeWidth
                }
                first = false
            }
        }
        if (rows.last().isEmpty()) rows.removeAt(rows.lastIndex)
        return rows.takeIf { it.isNotEmpty() }
    }

    /**
     * The smaller rows under a line: its reading, then its characters, then its translation.
     *
     * Reading before meaning, because that is the order they are useful in — you sing
     * from the romanization and glance at the translation. The characters sit between the
     * two for the same reason: they answer "which word is this", which is a question about
     * the reading you are singing rather than about the meaning.
     */
    private fun secondaryRows(
        line: LyricLine,
        metrics: LyricsMetrics,
        maxWidth: Float,
        alignRight: Boolean,
        contentTop: Float,
        showTranslation: Boolean,
        romanization: String?,
        original: String? = null,
    ): List<TextRow> {
        val texts = buildList {
            romanization?.let { add(it) }
            original?.let { add(it) }
            if (showTranslation) line.translated?.takeIf { it.isNotBlank() }?.let { add(it) }
        }
        if (texts.isEmpty()) return emptyList()

        val paint = metrics.secondaryPaint
        val rowHeight = metrics.secondaryFontSizePx * 1.35f
        val out = ArrayList<TextRow>(texts.size)
        for (text in texts) {
            for (rowText in wrap(text, paint, maxWidth)) {
                val width = paint.measureText(rowText)
                out += TextRow(
                    text = rowText,
                    x = if (alignRight) maxWidth - width else 0f,
                    baseline = contentTop + out.size * rowHeight + rowHeight * 0.8f,
                )
            }
        }
        return out
    }

    // ---- interlude ----------------------------------------------------------

    private fun interludeLayout(
        line: LyricLine,
        index: Int,
        metrics: LyricsMetrics,
        maxWidth: Float,
        alignRight: Boolean,
        top: Float,
    ): LineLayout {
        val paint = metrics.dotPaint
        val dotWidth = paint.measureText(DOT)
        val totalWidth = dotWidth * 3 + metrics.dotGapPx * 2
        val startX = if (alignRight) maxWidth - totalWidth else 0f
        val height = metrics.dotFontSizePx * 1.1f

        // Three dots sharing the gap, each finishing a little early so the last one has
        // time to collapse before the next vocal line arrives.
        val preHide = LyricsDocument.INTERLUDE_PRE_HIDE_MS
        val total = (line.endMs - line.startMs).coerceAtLeast(1)
        val padding = -(preHide + 50) / 3
        val third = total / 3
        val firstEnd = (third + padding).coerceAtLeast(0)
        val secondEnd = (third * 2 + padding * 2).coerceAtLeast(firstEnd)
        val thirdEnd = (total - preHide).coerceAtLeast(secondEnd)

        val bounds = listOf(0 to firstEnd, firstEnd to secondEnd, secondEnd to thirdEnd)
        val units = bounds.mapIndexed { dotIndex, (from, to) ->
            PlacedUnit(
                text = DOT,
                x = startX + dotIndex * (dotWidth + metrics.dotGapPx),
                baseline = height * 0.72f,
                width = dotWidth,
                startMs = line.startMs + from,
                endMs = line.startMs + to,
                gradientTop = 0f,
                gradientHeight = height,
                isDot = true,
            )
        }

        return LineLayout(
            source = line,
            index = index,
            units = units,
            secondaryRows = emptyList(),
            // Dots are only ever drawn by the animated path: when the interlude is not
            // the active line they are collapsed to nothing.
            flatRows = emptyList(),
            contentHeight = height,
            height = height + metrics.lineSpacingPx,
            top = top,
            alignRight = alignRight,
        )
    }

    private const val DOT = "•"

    // ---- shared -------------------------------------------------------------

    /** Greedy word wrap. Falls back to breaking mid-word for scripts without spaces. */
    private fun wrap(text: String, paint: Paint, maxWidth: Float): List<String> {
        if (text.isBlank()) return emptyList()
        if (paint.measureText(text) <= maxWidth) return listOf(text)

        val out = ArrayList<String>()
        val words = text.split(' ')
        val current = StringBuilder()

        fun flush() {
            if (current.isNotEmpty()) {
                out += current.toString()
                current.setLength(0)
            }
        }

        for (word in words) {
            val candidate = if (current.isEmpty()) word else "$current $word"
            if (paint.measureText(candidate) <= maxWidth) {
                current.setLength(0)
                current.append(candidate)
                continue
            }
            flush()
            if (paint.measureText(word) <= maxWidth) {
                current.append(word)
            } else {
                // No space to break at (CJK, or a very long word): break by character.
                var chunk = StringBuilder()
                for (character in graphemesOf(word)) {
                    if (paint.measureText("$chunk$character") > maxWidth && chunk.isNotEmpty()) {
                        out += chunk.toString()
                        chunk = StringBuilder()
                    }
                    chunk.append(character)
                }
                current.append(chunk)
            }
        }
        flush()
        return out
    }
}
