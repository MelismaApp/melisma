package com.melisma.app.ui.lyrics

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.RenderNode
import android.graphics.Shader
import android.os.SystemClock
import com.melisma.app.core.Spring
import com.melisma.app.lyrics.model.LineRole
import com.melisma.app.lyrics.model.LyricsDocument
import com.melisma.app.lyrics.model.LyricsKind
import com.melisma.app.settings.TextAnimationStyle
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.roundToInt

/**
 * Draws the lyrics, and owns everything that moves.
 *
 * One canvas for the whole view rather than a composable per line: with word-level
 * timings there are hundreds of independently animating pieces, and stepping them all
 * inside a single draw pass means playback costs no recomposition at all — the frame
 * loop only invalidates the draw phase.
 *
 * The visual language is Spicy Lyrics':
 *
 * - The active line is *filled* by a soft gradient that sweeps down through each
 *   syllable as it is sung, while the syllable lifts, swells past its resting size and
 *   glows.
 * - Every other line is drawn as a **blur of itself** — transparent glyphs plus a
 *   white shadow — with the radius growing the further it is from the active line. That
 *   is the trick that gives the page its depth, and it is why the text is drawn with a
 *   shadow layer rather than a colour.
 * - Instrumental gaps become three dots that breathe in turn.
 * - In Minimal mode a sung line does not just dim, it shrinks and leaves the page.
 *
 * [freeRead] sets all of that aside except the line being sung: every line lit and sharp, and the
 * page left where the reader puts it.
 */
class LyricsRenderer(
    layout: LyricsLayout,
    var simpleMode: Boolean = false,
    var blurEnabled: Boolean = true,
    var minimalMode: Boolean = false,
    var animationStyle: TextAnimationStyle = TextAnimationStyle.CALCULATE,
) {

    var layout: LyricsLayout = layout
        set(value) {
            if (field !== value) {
                // Its readings or a translation, arriving after the words. The new line starts at rest,
                // and a paused song draws nothing more, so it would be left small and unlit.
                if (field.widthPx == value.widthPx && sameLines(field.document, value.document)) {
                    awakeUntil = System.currentTimeMillis() + SEEK_AWAKE_MS
                }
                // Reading freely, the same song laid out again — romanization or a translation
                // toggled — keeps the line the reader was on rather than jumping to the song.
                placeIndex = if (freeRead && sameLines(field.document, value.document)) {
                    val focus = scrollY + viewportHeight * focusFraction
                    field.lines.firstOrNull { it.bottom > focus }?.index
                } else {
                    null
                }
                // The same song laid out again while the reader has paged away from it: a translation
                // arrives a few lines at a time, and none of them may take the page off them.
                val paged = !freeRead && !isStatic && userScrolling && sameLines(field.document, value.document)
                if (paged) {
                    val focus = scrollY + viewportHeight * focusFraction
                    val line = field.lines.firstOrNull { it.bottom > focus } ?: field.lines.lastOrNull()
                    val moved = line?.let { value.lines[it.index].top - it.top } ?: 0f
                    field = value
                    releaseNodes()
                    activeIndex = -1
                    scrollY = (scrollY + moved).coerceIn(minScroll(), maxScroll())
                    scrollSpring.snapTo(scrollY)
                    return
                }
                field = value
                releaseNodes()
                activeIndex = -1
                // A scroll position the user left is in the old layout's coordinates, and would
                // hold the page at the wrong place until the resume timeout. Back to the music.
                userScrolling = false
                flingVelocity = 0f
                resumeAutoScrollAt = 0L
                snapNextFrame = true
                placeNextFrame = true
                // A glide in flight was heading for a line of the old layout.
                gliding = false
                glideIndex = -1
            }
        }

    /**
     * Free reading: every line lit, nothing blurred or hidden, and the page does not follow the song.
     * The line being sung still animates, which is how the reader sees where the song is.
     */
    var freeRead: Boolean = false
        set(value) {
            if (field == value) return
            field = value
            gliding = false
            // Back to following, gliding from wherever the reader left the page.
            if (!value) {
                userScrolling = false
                flingVelocity = 0f
                resumeAutoScrollAt = 0L
                snapNextFrame = false
            }
        }

    /** Drawn as [com.melisma.app.settings.LyricsStyle.FLOW]. */
    var flow: Boolean = false
        set(value) {
            if (field == value) return
            field = value
            // The line playing sits elsewhere on the page, and the words elsewhere on their lines.
            snapNextFrame = true
            releaseNodes()
        }

    /** Current scroll position, in content pixels from the top. */
    var scrollY: Float = 0f
        private set

    var viewportHeight: Float = 0f
    var contentLeftPx: Float = 0f

    /** Set while the user is dragging: auto-scroll stands down and the blur lifts. */
    var userScrolling: Boolean = false
        private set

    /** Line under the finger, for the hover highlight. -1 for none. */
    var pressedIndex: Int = -1

    /** Lines the user has picked out to copy. */
    var selectedIndices: Set<Int> = emptySet()
        set(value) {
            // A still song draws nothing by itself, so a line picked then showed its box a tap late.
            if (field != value) awakeUntil = System.currentTimeMillis() + SEEK_AWAKE_MS
            field = value
        }

    /**
     * True while something is still moving of its own accord — a fling, a scroll settling,
     * a highlight fading. The view uses it to decide whether the next frame is worth
     * drawing at all: a paused, settled screen should cost nothing.
     */
    val isSettling: Boolean
        get() = userScrolling ||
            abs(flingVelocity) > FLING_STOP_PX_PER_SEC ||
            !scrollSpring.canSleep() ||
            !pressSpring.canSleep() ||
            pressedIndex >= 0 ||
            System.currentTimeMillis() < awakeUntil ||
            // A pending snap is work that has not happened yet, and it is only ever
            // carried out inside a frame. Without this, asking to jump back to the playing
            // line on a paused screen sets the flag and then never draws the frame that
            // would act on it — the button does nothing at all.
            snapNextFrame ||
            placeNextFrame ||
            gliding ||
            abs(trailing(TRAIL_LINES) - scrollY) > 0.5f

    private val scrollSpring = Spring(0f, SCROLL_FREQUENCY, SCROLL_DAMPING)
    private val pressSpring = Spring(0f, 2.4f, 0.75f)
    private var flingVelocity = 0f
    private var resumeAutoScrollAt = 0L
    private var lastFrameNanos = 0L
    private var lastPositionMs = 0
    private var activeIndex = -1
    private var snapNextFrame = true

    /**
     * Put the playing line in view on the next frame, in free reading too: a new layout, or asked
     * to. Seeks do not set it, since in free reading the page stays where the reader left it.
     */
    private var placeNextFrame = true

    /**
     * The same lines, however annotated: romanization or a translation makes a new document out of
     * the one before, and leaves each line's own text and timing as they were.
     */
    private fun sameLines(a: LyricsDocument, b: LyricsDocument): Boolean =
        a.lines.size == b.lines.size && a.lines.indices.all {
            val x = a.lines[it]
            val y = b.lines[it]
            x.startMs == y.startMs && x.endMs == y.endMs && x.role == y.role && x.text == y.text
        }

    /** The line [placeNextFrame] puts in view; null for the one playing. */
    private var placeIndex: Int? = null

    /** Between [onDragStart] and [onDragEnd]. */
    private var fingerDown = false

    /** Reading freely and asked for the playing line: glide there, then leave the page be. */
    private var gliding = false

    /** The line that was playing when [gliding] began; -1 until its first frame. */
    private var glideIndex = -1

    /**
     * Where the playing line is while reading freely: -1 above the page, 1 below it, 0 on it or
     * not reading freely. Worked out each frame, for the button that brings it back.
     */
    var playingOffPage: Int = 0
        private set

    /** Set by [followAfterSeek]: the next big position jump animates rather than snapping. */
    private var ignoreNextSeekJump = false

    /** Keep drawing until this moment even with nothing moving. See [followAfterSeek]. */
    private var awakeUntil = 0L

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val boxPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val boxRect = RectF()

    /** Where the active line should sit: a little above centre reads better than dead centre. */
    private val focusFraction: Float
        // In Flow what is coming matters more than what has been, wherever there is room to show it.
        get() = if (flow && viewportHeight > layout.metrics.lineHeightPx * 6f) 0.27f else 0.42f

    /** Where the page was over the last moments, for the lines that follow it late. See [trailing]. */
    private val trailAt = LongArray(TRAIL_FRAMES)
    private val trailY = FloatArray(TRAIL_FRAMES)
    private var trailHead = 0

    // ---- input --------------------------------------------------------------

    fun onDragStart() {
        userScrolling = true
        fingerDown = true
        flingVelocity = 0f
        gliding = false
    }

    fun onDrag(deltaPx: Float) {
        userScrolling = true
        scrollY = (scrollY - deltaPx).coerceIn(minScroll(), maxScroll())
        scrollSpring.snapTo(scrollY)
    }

    /** [velocityPx] is in pixels/second, positive downward, as Compose reports it. */
    fun onDragEnd(velocityPx: Float, resumeAfterMs: Int) {
        fingerDown = false
        flingVelocity = -velocityPx
        resumeAutoScrollAt = System.currentTimeMillis() + resumeAfterMs
    }

    /** Bring a line into view because it was asked for, and leave the page there a while. */
    fun show(index: Int, resumeAfterMs: Int) {
        flingVelocity = 0f
        gliding = false
        placeNextFrame = false
        snapNextFrame = false
        userScrolling = true
        scrollY = targetScrollFor(index)
        scrollSpring.snapTo(scrollY)
        resumeAutoScrollAt = System.currentTimeMillis() + resumeAfterMs
    }

    /** Returns the line under [yInView], for tap-to-seek, copy and the hover highlight. */
    fun lineAtViewY(yInView: Float): LineLayout? {
        if (!flow) return layout.lineAt(yInView + scrollY)
        // Where each is drawn, which while the page moves is not all by the same amount.
        return layout.lines.firstOrNull { line ->
            val top = line.top - trailing(line.index - activeIndex)
            yInView >= top && yInView < top + line.height
        }
    }

    fun footerAtViewY(yInView: Float): Boolean = layout.footerAt(yInView + scrollY)

    /** The footer row under a view-space y, for a tap that should lead to that row's link. */
    fun footerRowAtViewY(yInView: Float): FooterRow? = layout.footerRowAt(yInView + scrollY)

    /** Back to the playing line: a jump while following, a glide while reading freely. */
    fun jumpToActive() {
        userScrolling = false
        flingVelocity = 0f
        resumeAutoScrollAt = 0L
        if (freeRead && !isStatic) {
            gliding = true
            glideIndex = -1
        } else {
            snapNextFrame = true
        }
    }

    /**
     * Hand the scroll back to the music, gliding rather than jumping.
     *
     * For tapping a line to seek to it. Following had stopped the moment the finger went
     * down, and would not have resumed until the timeout expired — so the lyrics sat
     * still while the song played on somewhere else. This puts them back in charge
     * immediately, and the one position jump the seek causes is allowed to animate
     * instead of snapping: the user pointed at the line they wanted, and watching the
     * page travel there is the confirmation that it worked.
     */
    fun followAfterSeek() {
        userScrolling = false
        flingVelocity = 0f
        resumeAutoScrollAt = 0L
        snapNextFrame = false
        ignoreNextSeekJump = true
        // A seek is a request to the player, not a local change: the media session reports
        // the new position some time later, and by then a settled screen has stopped
        // drawing. Stay awake long enough to see the answer arrive, or the tap appears to
        // do nothing until the screen is touched again.
        awakeUntil = System.currentTimeMillis() + SEEK_AWAKE_MS
    }

    // ---- frame --------------------------------------------------------------

    fun draw(canvas: Canvas, positionMs: Int, frameNanos: Long) {
        val delta = when {
            lastFrameNanos == 0L -> 1f / 60f
            else -> ((frameNanos - lastFrameNanos) / 1_000_000_000f).coerceIn(0f, 1f / 15f)
        }
        lastFrameNanos = frameNanos

        // A seek — as opposed to ordinary playback — should land, not glide. Unless the
        // user caused it by tapping a line, in which case the glide is the point.
        if (abs(positionMs - lastPositionMs) > SEEK_THRESHOLD_MS) {
            if (ignoreNextSeekJump) ignoreNextSeekJump = false else snapNextFrame = true
        }
        lastPositionMs = positionMs

        val newActiveIndex = layout.activeIndexAt(positionMs)
        if (newActiveIndex != activeIndex) {
            if (activeIndex >= 0 && abs(newActiveIndex - activeIndex) > 6) snapNextFrame = true
            activeIndex = newActiveIndex
        }

        val following = !snapNextFrame && !userScrolling && !freeRead && !isStatic
        stepScroll(delta)
        playingOffPage = playingOffPage()
        if (!following) trailAt.fill(0L)
        trailHead = (trailHead + 1) % TRAIL_FRAMES
        trailAt[trailHead] = frameNanos
        trailY[trailHead] = scrollY

        val metrics = layout.metrics
        // Unsynced lyrics have no "current" line, so there is nothing to focus and
        // nothing to push out of focus.
        val defocusEnabled = blurEnabled && !userScrolling && !isStatic && !freeRead

        pressSpring.setGoal(if (pressedIndex >= 0) 1f else 0f)
        val press = pressSpring.step(delta)

        for (line in layout.lines) {
            val y = line.top - trailing(line.index - activeIndex)
            if (y + line.height < -metrics.lineHeightPx || y > viewportHeight + metrics.lineHeightPx) {
                continue
            }

            val distance = if (activeIndex < 0) 0 else abs(line.index - activeIndex)
            val isActive = positionMs >= line.startMs && positionMs <= line.endMs &&
                layout.document.kind != LyricsKind.STATIC

            canvas.save()
            canvas.translate(contentLeftPx + line.left, y)
            drawHighlightBox(canvas, line, press)
            drawLine(canvas, line, positionMs, delta, isActive, distance, defocusEnabled)
            canvas.restore()
        }

        sweepNodes()
        drawFooter(canvas)
    }

    /**
     * The tinted box behind the line under your finger.
     *
     * Spicy Lyrics shows this on pointer hover; a finger has no hover, so it appears
     * while a line is held — which is also the gesture that copies it.
     */
    private fun drawHighlightBox(canvas: Canvas, line: LineLayout, press: Float) {
        val selected = line.index in selectedIndices
        val pressed = line.index == pressedIndex
        val strength = when {
            selected -> 1f
            pressed -> press
            else -> 0f
        }
        if (strength <= 0.01f || line.isInterlude) return

        val metrics = layout.metrics
        val padX = metrics.fontSizePx * 0.22f
        val room = metrics.fontSizePx * 0.16f
        // Selected lines can be neighbours, so each box stops short of halfway to the next.
        val padY = if (selected) highlightRoom(line, layout.lines, room) else room
        val scale = if (selected) 1f else 0.9f + 0.15f * strength

        canvas.save()
        val (start, end) = highlightSpan(line, metrics)
        // The line being sung is drawn larger, away from its own side of the page. Room for it is always
        // there, so that a box does not change as the song passes.
        val growth = (end - start) * (LyricsAnim.LINE_ACTIVE_SCALE - 1f)
        val from = if (line.alignRight) start - growth else start
        val to = if (line.alignRight) end else end + growth
        canvas.scale(scale, scale, (from + to) / 2f, line.contentHeight / 2f)
        boxRect.set(from - padX, -padY, to + padX, line.contentHeight + padY)
        boxPaint.color = Color.argb(
            ((if (selected) 0.22f else 0.10f) * strength * 255).toInt(),
            255, 255, 255,
        )
        canvas.drawRoundRect(boxRect, room * 1.6f, room * 1.6f, boxPaint)
        canvas.restore()
    }

    /** Ease-out, so the fade leaves quickly and settles gently — as a light dimming does. */
    private fun ease(t: Float): Float = 1f - (1f - t) * (1f - t)

    /** Slow at both ends. */
    private fun smooth(t: Float): Float = t.coerceIn(0f, 1f).let { it * it * (3f - 2f * it) }

    private fun lerp(from: Float, to: Float, t: Float): Float = from + (to - from) * t

    private fun LineLayout.rightEdge(): Float =
        units.maxOfOrNull { it.x + it.width } ?: 0f

    private fun stepScroll(delta: Float) {
        val now = System.currentTimeMillis()

        // Nothing to follow in an unsynced document, or while reading freely: the scroll belongs to
        // the reader.
        if (isStatic || freeRead) {
            // A seek does not move this page, and a snap left pending keeps a paused screen drawing.
            snapNextFrame = false
            if (placeNextFrame) {
                placeNextFrame = false
                // Unsynced lyrics have no playing line to find, and start at the top.
                if (!isStatic) {
                    flingVelocity = 0f
                    scrollY = targetScrollFor(placeIndex ?: activeIndex)
                    placeIndex = null
                    scrollSpring.snapTo(scrollY)
                    return
                }
            }
            if (gliding && !isStatic) {
                // To the line playing when asked. Chasing the song instead would never settle
                // while it kept moving, and would be following it after all.
                if (glideIndex < 0) glideIndex = activeIndex
                scrollSpring.setGoal(targetScrollFor(glideIndex))
                scrollY = scrollSpring.step(delta).coerceIn(minScroll(), maxScroll())
                if (scrollSpring.canSleep()) gliding = false
                return
            }
            if (abs(flingVelocity) > FLING_STOP_PX_PER_SEC) {
                scrollY = (scrollY + flingVelocity * delta).coerceIn(minScroll(), maxScroll())
                flingVelocity *= FLING_DECAY_PER_FRAME
            } else {
                flingVelocity = 0f
                // Nothing to hand the scroll back to, so nothing to wait for once the page is
                // still — and a flag left up keeps a paused screen drawing.
                if (!fingerDown) userScrolling = false
            }
            scrollSpring.snapTo(scrollY)
            return
        }

        if (userScrolling) {
            if (abs(flingVelocity) > FLING_STOP_PX_PER_SEC) {
                scrollY = (scrollY + flingVelocity * delta).coerceIn(minScroll(), maxScroll())
                scrollSpring.snapTo(scrollY)
                // Exponential decay, tuned to feel like the platform's own fling.
                flingVelocity *= FLING_DECAY_PER_FRAME
                if (scrollY <= minScroll() || scrollY >= maxScroll()) flingVelocity = 0f
            } else {
                flingVelocity = 0f
                if (now >= resumeAutoScrollAt) userScrolling = false
            }
            return
        }

        placeNextFrame = false
        val target = targetScrollFor(activeIndex)
        if (snapNextFrame) {
            snapNextFrame = false
            scrollY = target
            scrollSpring.snapTo(target)
            return
        }
        scrollSpring.setGoal(target)
        scrollY = scrollSpring.step(delta).coerceIn(minScroll(), maxScroll())
    }

    /**
     * Where the page is for a line [below] the one playing. In Flow each sets off a little after the
     * one above it, so the page moves like something with weight rather than as one sheet.
     */
    private fun trailing(below: Int): Float {
        if (!flow || below <= 0) return scrollY
        val then = trailAt[trailHead] - below.coerceAtMost(TRAIL_LINES) * TRAIL_NANOS
        var newer = trailHead
        for (step in 1 until TRAIL_FRAMES) {
            val i = (trailHead - step + TRAIL_FRAMES) % TRAIL_FRAMES
            if (trailAt[i] == 0L) return trailY[newer]
            if (trailAt[i] <= then) {
                val part = (then - trailAt[i]).toFloat() / (trailAt[newer] - trailAt[i]).coerceAtLeast(1L)
                return lerp(trailY[i], trailY[newer], part.coerceIn(0f, 1f))
            }
            newer = i
        }
        return trailY[newer]
    }

    private fun playingOffPage(): Int {
        if (!freeRead || isStatic || gliding) return 0
        val line = layout.lines.getOrNull(activeIndex) ?: return 0
        return when {
            line.top + line.contentHeight - scrollY < 0f -> -1
            line.top - scrollY > viewportHeight -> 1
            else -> 0
        }
    }

    private fun targetScrollFor(index: Int): Float {
        val line = layout.lines.getOrNull(index) ?: return minScroll()
        val focus = line.top + line.contentHeight / 2f - viewportHeight * focusFraction
        return focus.coerceIn(minScroll(), maxScroll())
    }

    private val isStatic: Boolean
        get() = layout.document.kind == LyricsKind.STATIC

    private fun minScroll(): Float =
        if (isStatic) 0f else -viewportHeight * focusFraction

    private fun maxScroll(): Float =
        (layout.contentHeight - viewportHeight * (1f - focusFraction))
            .coerceAtLeast(minScroll())

    // ---- lines --------------------------------------------------------------

    private fun drawLine(
        canvas: Canvas,
        line: LineLayout,
        positionMs: Int,
        delta: Float,
        isActive: Boolean,
        distance: Int,
        defocusEnabled: Boolean,
    ) {
        val metrics = layout.metrics

        if (line.isInterlude) {
            if (isActive) drawInterlude(canvas, line, positionMs, delta)
            return
        }

        val sung = positionMs > line.endMs

        // How far a just-finished line is through dimming: 0 the moment the last syllable
        // ends, 1 once it has fully receded. A function of the playhead alone, so scrubbing
        // backwards puts the line back where it belongs instead of leaving a stale spring.
        val faded = when {
            !sung -> 1f
            else -> ((positionMs - line.endMs) / LyricsAnim.SUNG_FADE_MS).coerceIn(0f, 1f)
        }

        // Reading freely, every line is lit; only the one being sung animates.
        val lit = freeRead && !isStatic

        val sungOpacity =
            if (simpleMode) LyricsAnim.SIMPLE_OPACITY_SUNG else LyricsAnim.OPACITY_SUNG
        var opacity = when {
            isStatic || lit -> 1f
            isActive -> LyricsAnim.OPACITY_ACTIVE
            // Eased down from lit rather than dropped there, which is the abrupt change.
            sung -> lerp(LyricsAnim.OPACITY_ACTIVE, sungOpacity, ease(faded))
            else -> if (simpleMode) LyricsAnim.SIMPLE_OPACITY_NOT_SUNG else LyricsAnim.OPACITY_NOT_SUNG
        }

        // Flow keeps a line's place in the queue in its brightness: the further off, the dimmer.
        if (flow && !isStatic && !lit) {
            val waiting = FLOW_DIM * (1f - 0.13f * (distance - 1).coerceAtLeast(0)).coerceAtLeast(0.3f)
            line.flowDim = if (line.flowDim.isNaN()) waiting else line.flowDim + (waiting - line.flowDim) * (1f - exp(-delta * 6f))
            opacity = if (isActive) 1f else if (sung) lerp(1f, line.flowDim, ease(faded)) else line.flowDim
        }

        // Line-synced lyrics have no words to animate, so the line itself takes the
        // swell the words would otherwise have had.
        val lineIsWordless = layout.document.kind != LyricsKind.SYLLABLE
        var lineScale = if (lineIsWordless) {
            line.springs.scale.setGoal(if (isActive) LyricsAnim.LINE_ACTIVE_SCALE else 1f)
            line.springs.scale.step(delta)
        } else {
            1f
        }

        if (minimalMode && !isStatic && !lit) {
            // Sung lines leave the page entirely; unsung ones sit back and dim.
            line.minimalScale.setGoal(
                when {
                    isActive -> 1f
                    sung -> LyricsAnim.MINIMAL_SUNG_SCALE
                    else -> LyricsAnim.MINIMAL_NOT_SUNG_SCALE
                },
            )
            line.minimalOpacity.setGoal(
                when {
                    isActive -> 1f
                    sung -> 0f
                    else -> LyricsAnim.MINIMAL_NOT_SUNG_OPACITY
                },
            )
            lineScale *= line.minimalScale.step(delta)
            opacity *= line.minimalOpacity.step(delta)
            if (opacity <= 0.01f) return
        }

        val pivotX = if (line.alignRight) line.rightEdge() else 0f
        canvas.save()
        if (lineScale != 1f) canvas.scale(lineScale, lineScale, pivotX, line.contentHeight / 2f)

        val paintForLine = metrics.paintFor(line.role)
        val fontSize = metrics.fontSizeFor(line.role)
        // Backing vocals sit behind the lead even when they are the ones being sung.
        val roleAlpha = if (line.role == LineRole.BACKGROUND) 0.7f else 1f

        if (isActive) {
            line.parkedAs = -1
            if (flow) {
                drawFlowing(canvas, line, paintForLine, fontSize, positionMs, roleAlpha)
            } else {
                for (unit in line.units) {
                    drawActiveUnit(
                        canvas, unit, paintForLine, fontSize, positionMs, delta, opacity * roleAlpha,
                    )
                }
            }
        } else {
            val fillAlpha = if (lit || flow) {
                1f
            } else if (sung) {
                val settled =
                    if (simpleMode) LyricsAnim.SIMPLE_FILL_ALPHA_SUNG else LyricsAnim.FILL_ALPHA_SUNG
                // The line was fully filled when it finished; ease off that rather than
                // cutting to the resting alpha.
                lerp(1f, settled, ease(faded))
            } else {
                if (simpleMode) LyricsAnim.SIMPLE_FILL_ALPHA_UNSUNG else LyricsAnim.FILL_ALPHA_UNSUNG
            }
            val blur = if (!defocusEnabled || distance == 0) {
                0f
            } else {
                // Coming into focus is animated by the same curve, so the line does not
                // snap out of sharpness the instant it stops being sung.
                (metrics.blurPerLinePx * distance).coerceAtMost(metrics.blurMaxPx) *
                    if (sung) ease(faded) else 1f
            }
            // A line in Flow ends lifted, and settles as it dims.
            val lift = if (flow && sung && !lineIsWordless) -FLOW_LIFT_EM * fontSize * (1f - ease(faded)) else 0f
            if (lift != 0f) canvas.translate(0f, lift)
            drawFlat(canvas, line, paintForLine, fillAlpha * opacity * roleAlpha, blur)
            if (lift != 0f) canvas.translate(0f, -lift)
            // Keep the springs parked so the line doesn't animate from a stale value the
            // next time it becomes active.
            resetLineSprings(line, sung)
        }

        // The small text is dimmed again for a line nobody is on, and Flow's brightness is all of it already.
        val small = if (flow && !isActive && !lit && !isStatic) (opacity * 0.8f / FLOW_DIM).coerceAtMost(1f) else opacity
        drawRuby(canvas, line, isActive || lit, small * roleAlpha)
        drawUnderCharacters(canvas, line, positionMs, isActive, lit, small * roleAlpha)
        drawSecondary(canvas, line, isActive || lit, small)
        canvas.restore()
    }

    /**
     * Furigana — the kana gloss over the kanji.
     *
     * Drawn for every line, active or not, and never defocused: a gloss you cannot read is
     * worse than no gloss, so it keeps a flat alpha tied to the line's state instead of
     * joining the depth blur.
     */
    private fun drawRuby(canvas: Canvas, line: LineLayout, isActive: Boolean, opacity: Float) {
        if (line.units.none { it.ruby != null }) return
        val source = layout.metrics.rubyPaint
        paint.reset()
        paint.isAntiAlias = true
        paint.textSize = source.textSize
        paint.typeface = source.typeface
        paint.color = whiteWithAlpha(opacity * if (isActive) 0.82f else 0.4f)
        for (unit in line.units) {
            val ruby = unit.ruby ?: continue
            canvas.drawText(ruby, unit.rubyX, unit.rubyBaseline, paint)
        }
    }

    /**
     * The original characters under a romanized syllable, filling in step with it.
     *
     * Drawn outside the active/flat split, like ruby, so they are there on every line rather than
     * appearing when a line becomes current. Unlike ruby they take the sweep: the whole reason to
     * show them is to see which character the reading in front of you came from, and a static row
     * cannot say which one you are on. Same gradient percentage as the word above, over the small
     * text's own box, so the two fill together.
     */
    private fun drawUnderCharacters(
        canvas: Canvas,
        line: LineLayout,
        positionMs: Int,
        isActive: Boolean,
        lit: Boolean,
        opacity: Float,
    ) {
        if (line.units.none { it.under != null }) return
        val source = layout.metrics.secondaryPaint
        for (unit in line.units) {
            val under = unit.under ?: continue
            val state = LyricsAnim.stateOf(positionMs, unit.startMs, unit.endMs)
            val gradient = if (lit && !isActive) 100f else when (state) {
                // The same clock the word above uses. Under `TextAnimationStyle.ANIMATE` the word
                // runs off the wall clock to smooth over the player's reporting gaps, so reading the
                // playhead here instead would leave the word moving while its character stalled —
                // and filling in step is the entire point of drawing them together.
                LyricsAnim.State.ACTIVE -> GRADIENT_START + 120f * sweepProgress(unit, positionMs)
                LyricsAnim.State.NOT_SUNG -> GRADIENT_START
                LyricsAnim.State.SUNG -> 100f
            }
            paint.reset()
            paint.isAntiAlias = true
            paint.textSize = source.textSize
            paint.typeface = source.typeface
            paint.isSubpixelText = true
            if (flow && isActive && layout.document.kind == LyricsKind.SYLLABLE) {
                // The same light, at the same part of the smaller text.
                val fontSize = layout.metrics.fontSizeFor(line.role)
                val band = FLOW_BAND_EM * fontSize
                val ratio = paint.measureText(under) / unit.width.coerceAtLeast(1f)
                val front = flowFront(line, positionMs, band) - line.flowSweep.begins[line.units.indexOf(unit)]
                setFlowFill(unit.underX, unit.width * ratio, front * ratio, band * ratio, opacity)
                canvas.drawText(under, unit.underX, unit.underBaseline, paint)
                paint.shader = null
                continue
            }
            // A line nobody is on keeps them legible but quiet, the same bargain ruby strikes.
            val underOpacity = opacity * if (isActive || lit) 1f else 0.55f
            val solid = solidFill(gradient, underOpacity)
            val shader = if (solid == null) {
                buildShader(unit.underGradientTop, unit.underGradientHeight, gradient, underOpacity)
            } else {
                null
            }
            if (solid != null) {
                paint.color = solid
            } else if (shader != null) {
                paint.shader = shader
            } else {
                paint.color = whiteWithAlpha(opacity * if (isActive || lit) 0.82f else 0.4f)
            }
            canvas.drawText(under, unit.underX, unit.underBaseline, paint)
            paint.shader = null
        }
    }

    /** The line's words. In Flow where they are when it is sung, so that nothing shifts as it begins. */
    private fun drawRows(canvas: Canvas, line: LineLayout, with: Paint) {
        if (flow && layout.document.kind == LyricsKind.SYLLABLE) {
            for (unit in line.units) canvas.drawText(unit.text, unit.x, unit.baseline, with)
            return
        }
        for (row in line.flatRows) {
            if (row.text.isEmpty()) continue
            canvas.drawText(row.text, row.x, row.baseline, with)
        }
    }

    /** The cheap pass: whole rows, one draw each, defocused by [blur]. */
    private fun drawFlat(
        canvas: Canvas,
        line: LineLayout,
        source: Paint,
        alpha: Float,
        blur: Float,
    ) {
        // Radii move in half-pixel steps: the fade a line goes through as it recedes sweeps the
        // radius continuously, and a blur of every intermediate size is a new one to compute
        // where a half pixel is not something the eye can place.
        val blurSteps = (blur * 2f).roundToInt()
        if (blurSteps > 0 && blurSteps / 2f > MIN_BLUR_PX && canvas.isHardwareAccelerated) {
            drawBlurredFromNode(canvas, line, source, alpha, blurSteps)
            return
        }
        val steppedBlur = blurSteps / 2f

        paint.reset()
        paint.isAntiAlias = true
        paint.textSize = source.textSize
        paint.typeface = source.typeface
        paint.isSubpixelText = true

        val color = whiteWithAlpha(alpha)
        if (steppedBlur > MIN_BLUR_PX) {
            // Transparent glyphs plus a white shadow: what is left on screen is purely
            // the blur of the text, which is exactly the defocus Spicy Lyrics renders.
            paint.color = Color.TRANSPARENT
            paint.setShadowLayer(steppedBlur, 0f, 0f, color)
        } else {
            paint.color = color
            paint.clearShadowLayer()
        }

        drawRows(canvas, line, paint)
        paint.clearShadowLayer()
    }

    /**
     * A blurred line, kept as a texture.
     *
     * Blurring text is the most expensive thing on the page and, for a line nobody is singing,
     * the picture does not change from one frame to the next: only where it sits and how bright
     * it is. So it is recorded once into a layer at full opacity, at the blur it has, and each
     * frame merely places that layer and sets its alpha. Moving the radius to another step
     * records it again; most of a song, it stays put.
     */
    private fun drawBlurredFromNode(
        canvas: Canvas,
        line: LineLayout,
        source: Paint,
        alpha: Float,
        blurSteps: Int,
    ) {
        val entry = nodes.getOrPut(line.index) { LineNode(RenderNode("lyric-line")) }
        entry.seen = true
        // The system drops a node's recording while the window is away, and an empty one draws nothing.
        if (entry.blurSteps != blurSteps || !entry.node.hasDisplayList()) {
            record(entry, line, source, blurSteps)
        }
        val node = entry.node
        node.setAlpha(alpha.coerceIn(0f, 1f))
        canvas.save()
        canvas.translate(entry.left, entry.top)
        canvas.drawRenderNode(node)
        canvas.restore()
    }

    private fun record(entry: LineNode, line: LineLayout, source: Paint, blurSteps: Int) {
        val blur = blurSteps / 2f
        paint.reset()
        paint.isAntiAlias = true
        paint.textSize = source.textSize
        paint.typeface = source.typeface
        paint.isSubpixelText = true
        paint.color = Color.TRANSPARENT
        paint.setShadowLayer(blur, 0f, 0f, RECORDED_SHADOW)

        // Room for the shadow to fall off in, which reaches a few sigma out.
        val pad = ceil(blur * 2f + 2f)
        var left = Float.MAX_VALUE
        var right = -Float.MAX_VALUE
        for (row in line.flatRows) {
            if (row.text.isEmpty()) continue
            left = minOf(left, row.x)
            right = maxOf(right, row.x + paint.measureText(row.text))
        }
        if (left > right) {
            left = 0f
            right = 0f
        }
        left -= pad
        right += pad
        val top = -pad
        val bottom = line.contentHeight + pad

        val width = ceil(right - left).toInt().coerceAtLeast(1)
        val height = ceil(bottom - top).toInt().coerceAtLeast(1)
        val node = entry.node
        node.setPosition(0, 0, width, height)
        node.setUseCompositingLayer(true, null)
        val recording = node.beginRecording(width, height)
        try {
            recording.translate(-left, -top)
            drawRows(recording, line, paint)
        } finally {
            node.endRecording()
        }
        paint.clearShadowLayer()
        entry.left = left
        entry.top = top
        entry.blurSteps = blurSteps
    }

    /** One blurred line's recording, and what it was recorded at. */
    private class LineNode(val node: RenderNode) {
        var blurSteps = -1
        var left = 0f
        var top = 0f
        var seen = false
    }

    private val nodes = HashMap<Int, LineNode>()

    /**
     * Drop the recordings of lines that were not on screen this frame, so a long song holds a
     * screenful of textures and not the whole page's. Called once per frame, after the lines.
     */
    private fun sweepNodes() {
        if (nodes.isEmpty()) return
        val iterator = nodes.values.iterator()
        while (iterator.hasNext()) {
            val entry = iterator.next()
            if (entry.seen) {
                entry.seen = false
            } else {
                entry.node.discardDisplayList()
                iterator.remove()
            }
        }
    }

    private fun releaseNodes() {
        for (entry in nodes.values) entry.node.discardDisplayList()
        nodes.clear()
    }

    private fun resetLineSprings(line: LineLayout, sung: Boolean) {
        // Parked is parked: the same snap every frame for a line nobody is touching only
        // re-evaluates the splines. The settings that change what the splines say are part of
        // the key, and drawing the line as active (which moves the springs) clears it.
        val parked = (if (sung) 1 else 0) + (if (simpleMode) 2 else 0)
        if (line.parkedAs == parked) return
        line.parkedAs = parked
        val target = if (sung) 1f else 0f
        for (unit in line.units) {
            if (unit.letters != null) {
                for (letter in unit.letters) {
                    letter.springs.scale.snapTo(LyricsAnim.letterScale.at(target))
                    letter.springs.yOffset.snapTo(letterYOffsetSpline().at(target))
                    letter.springs.glow.snapTo(LyricsAnim.glow.at(target))
                }
            }
            unit.springs.scale.snapTo(LyricsAnim.wordScale.at(target))
            unit.springs.yOffset.snapTo(wordYOffsetSpline().at(target))
            unit.springs.glow.snapTo(LyricsAnim.glow.at(target))
            unit.sweepStartedAt = 0L
        }
    }

    // ---- the active line ----------------------------------------------------

    /**
     * How far through a unit the fill has swept.
     *
     * [TextAnimationStyle.CALCULATE] derives it from the reported playhead, which is
     * exact but only as smooth as the player's reporting. [TextAnimationStyle.ANIMATE]
     * starts a steady sweep the moment the unit becomes active and reads it off the wall
     * clock instead — smoother, at the cost of a little drift across a seek.
     */
    private fun sweepProgress(unit: PlacedUnit, positionMs: Int): Float {
        val fromPlayhead = LyricsAnim.progressOf(positionMs, unit.startMs, unit.endMs)
        if (animationStyle == TextAnimationStyle.CALCULATE) return fromPlayhead

        val duration = (unit.endMs - unit.startMs).coerceAtLeast(1)
        if (unit.sweepStartedAt == 0L) {
            // Begin where the playhead already is, so a mid-word seek does not restart it.
            unit.sweepStartedAt = SystemClock.elapsedRealtime() - (fromPlayhead * duration).toLong()
        }
        val elapsed = SystemClock.elapsedRealtime() - unit.sweepStartedAt
        val fromClock = (elapsed.toFloat() / duration).coerceIn(0f, 1f)
        // Never let the steady sweep run away from the truth by more than a quarter of
        // the word; past that, the playhead wins.
        return if (abs(fromClock - fromPlayhead) > 0.25f) fromPlayhead else fromClock
    }

    /**
     * The line being sung, in Flow: one soft-edged light running along all of it, from [FlowSweep].
     *
     * Everything is worked out from the playhead alone, with no springs to catch up, so what is lit
     * is what has been sung, after a seek too. Each word rises a little as the light passes and stays
     * up until the line is over; one that is held swells and glows behind the light, and lets go by its end.
     */
    private fun drawFlowing(canvas: Canvas, line: LineLayout, source: Paint, fontSize: Float, positionMs: Int, opacity: Float) {
        paint.reset()
        paint.isAntiAlias = true
        paint.textSize = source.textSize
        paint.typeface = source.typeface
        paint.isSubpixelText = true

        if (layout.document.kind != LyricsKind.SYLLABLE) {
            val t = ((positionMs - line.startMs) / FLOW_LINE_FADE_MS).coerceIn(0f, 1f)
            paint.color = whiteWithAlpha(opacity * lerp(FLOW_DIM, 1f, ease(t)))
            for (unit in line.units) canvas.drawText(unit.text, unit.x, unit.baseline, paint)
            return
        }

        val band = FLOW_BAND_EM * fontSize
        for ((i, unit) in line.units.withIndex()) {
            // The front of the light, from this unit's left edge.
            val front = flowFront(line, positionMs, band) - line.flowSweep.begins[i]
            val letters = unit.letters
            if (letters == null || simpleMode) {
                drawFlowPiece(canvas, unit.text, unit.x, unit.width, unit.baseline, front, band, 0f, fontSize, opacity)
                continue
            }
            // The glow comes with the light and not on a clock of its own, which ran ahead of it: the last
            // letters brightened and dimmed again before they were sung.
            val release = minOf(FLOW_RELEASE_MS, (unit.endMs - unit.startMs) * 0.4f)
            val hold = smooth((unit.endMs - positionMs) / release)
            for (letter in letters) {
                val reached = front - (letter.x - unit.x)
                drawFlowPiece(
                    canvas, letter.text, letter.x, letter.width, unit.baseline, reached, band,
                    smooth(reached / (letter.width + band)) * hold, fontSize, opacity,
                )
            }
        }
    }

    /** From wholly before the line to wholly past it, the width of the light's edge included. */
    private fun flowFront(line: LineLayout, positionMs: Int, band: Float): Float {
        val sweep = line.flowSweep
        if (sweep.length <= 0f) return 0f
        return sweep.at(positionMs) * (sweep.length + band) / sweep.length
    }

    /** [front] is how far into this piece the light has come; behind it, by [band], it is fully lit. */
    private fun drawFlowPiece(
        canvas: Canvas, text: String, x: Float, width: Float, baseline: Float,
        front: Float, band: Float, swell: Float, fontSize: Float, opacity: Float,
    ) {
        val rise = smooth(front / (width + band))
        canvas.save()
        canvas.translate(0f, -FLOW_LIFT_EM * fontSize * (rise + swell * 0.6f))
        if (swell > 0f) {
            val scale = 1f + 0.07f * swell
            canvas.scale(scale, scale, x + width / 2f, baseline)
        }
        // A glow is drawn differently for a plain colour, and changing from one to the other showed.
        setFlowFill(x, width, front, band, opacity, graded = swell > 0f)
        if (swell > 0f) paint.setShadowLayer(fontSize * (0.12f + 0.16f * swell), 0f, 0f, whiteWithAlpha(0.6f * swell * opacity))
        canvas.drawText(text, x, baseline, paint)
        paint.shader = null
        paint.clearShadowLayer()
        canvas.restore()
    }

    private fun setFlowFill(x: Float, width: Float, front: Float, band: Float, opacity: Float, graded: Boolean = false) {
        when {
            front <= 0f -> paint.color = whiteWithAlpha(FLOW_DIM * opacity)
            front >= width + band && !graded -> paint.color = whiteWithAlpha(opacity)
            else -> {
                paint.color = Color.WHITE
                paint.shader = LinearGradient(
                    x + front - band, 0f, x + front, 0f,
                    whiteWithAlpha(opacity), whiteWithAlpha(FLOW_DIM * opacity), Shader.TileMode.CLAMP,
                )
            }
        }
    }

    private fun drawActiveUnit(
        canvas: Canvas,
        unit: PlacedUnit,
        source: Paint,
        fontSize: Float,
        positionMs: Int,
        delta: Float,
        opacity: Float,
    ) {
        val state = LyricsAnim.stateOf(positionMs, unit.startMs, unit.endMs)
        if (state != LyricsAnim.State.ACTIVE) unit.sweepStartedAt = 0L
        val progress = if (state == LyricsAnim.State.ACTIVE) {
            sweepProgress(unit, positionMs)
        } else {
            LyricsAnim.progressOf(positionMs, unit.startMs, unit.endMs)
        }

        val targetIndex = when (state) {
            LyricsAnim.State.ACTIVE -> progress
            LyricsAnim.State.NOT_SUNG -> 0f
            LyricsAnim.State.SUNG -> 1f
        }

        unit.springs.scale.setGoal(LyricsAnim.wordScale.at(targetIndex))
        unit.springs.yOffset.setGoal(wordYOffsetSpline().at(targetIndex))
        unit.springs.glow.setGoal(LyricsAnim.glow.at(targetIndex))

        val scale = unit.springs.scale.step(delta)
        val lift = unit.springs.yOffset.step(delta) * fontSize
        val glow = unit.springs.glow.step(delta)

        val gradient = when (state) {
            LyricsAnim.State.ACTIVE -> GRADIENT_START + 120f * progress
            LyricsAnim.State.NOT_SUNG -> GRADIENT_START
            LyricsAnim.State.SUNG -> 100f
        }

        canvas.save()
        canvas.translate(0f, lift)
        canvas.scale(scale, scale, unit.centerX, unit.baseline - fontSize * 0.32f)

        if (unit.letters != null) {
            drawEmphasisLetters(canvas, unit, source, fontSize, positionMs, delta, opacity, state)
        } else {
            paint.reset()
            paint.isAntiAlias = true
            paint.textSize = source.textSize
            paint.typeface = source.typeface
            paint.isSubpixelText = true
            val glowing = applyGlow(glow, GLOW_BASE_PX, GLOW_RANGE_PX, WORD_GLOW_OPACITY, opacity, fontSize)
            fill(unit, gradient, opacity, glowing)
            canvas.drawText(unit.text, unit.x, unit.baseline, paint)
            paint.shader = null
            paint.clearShadowLayer()
        }
        canvas.restore()
    }

    /**
     * A long-held syllable animates letter by letter.
     *
     * Only the letter actually being sung takes the full swell; its neighbours join in
     * with a steep falloff, which is what makes a held note ripple instead of bulging.
     */
    private fun drawEmphasisLetters(
        canvas: Canvas,
        unit: PlacedUnit,
        source: Paint,
        fontSize: Float,
        positionMs: Int,
        delta: Float,
        opacity: Float,
        wordState: LyricsAnim.State,
    ) {
        val letters = unit.letters ?: return
        val activeLetter = letters.indexOfFirst {
            positionMs >= it.startMs && positionMs <= it.endMs
        }

        val scaleSpline = if (simpleMode) LyricsAnim.simpleLetterScale else LyricsAnim.letterScale
        val yOffsetSpline = letterYOffsetSpline()

        val restingScale = scaleSpline.at(0f)
        val restingYOffset = yOffsetSpline.at(0f)
        val restingGlow = LyricsAnim.glow.at(0f)

        val activePercentage = if (activeLetter >= 0) {
            LyricsAnim.progressOf(
                positionMs,
                letters[activeLetter].startMs,
                letters[activeLetter].endMs,
            )
        } else {
            0f
        }

        for ((index, letter) in letters.withIndex()) {
            val letterState = LyricsAnim.stateOf(positionMs, letter.startMs, letter.endMs)

            var targetScale = restingScale
            var targetYOffset = restingYOffset
            var targetGlow = restingGlow

            if (activeLetter >= 0) {
                val falloff = LyricsAnim.letterFalloff(index - activeLetter)
                val glowFalloff = LyricsAnim.letterGlowFalloff(index - activeLetter)
                val baseScale = scaleSpline.at(activePercentage)
                val baseYOffset = yOffsetSpline.at(activePercentage)
                val baseGlow = LyricsAnim.glow.at(activePercentage)

                targetScale = restingScale + (baseScale - restingScale) * falloff
                targetYOffset = restingYOffset + (baseYOffset - restingYOffset) * falloff
                targetGlow = restingGlow + (baseGlow - restingGlow) * glowFalloff
            }

            if (letterState == LyricsAnim.State.NOT_SUNG && !simpleMode) {
                targetScale = restingScale
                targetYOffset = restingYOffset
                targetGlow = restingGlow
            } else if (letterState == LyricsAnim.State.SUNG && activeLetter < 0) {
                targetGlow = LyricsAnim.glow.at(LyricsAnim.SUNG_LETTER_GLOW)
            }

            letter.springs.scale.setGoal(targetScale)
            letter.springs.yOffset.setGoal(targetYOffset)
            letter.springs.glow.setGoal(targetGlow)

            val scale = letter.springs.scale.step(delta)
            // Letters lift twice as far as whole words do, so the emphasis reads.
            val lift = letter.springs.yOffset.step(delta) * fontSize * 2f
            val glow = letter.springs.glow.step(delta)

            val gradient = when {
                letterState == LyricsAnim.State.SUNG -> 100f
                letterState == LyricsAnim.State.NOT_SUNG -> GRADIENT_START
                index == activeLetter ->
                    GRADIENT_START + 120f * LyricsAnim.easeSinOut(activePercentage)

                else -> GRADIENT_START
            }.let { if (wordState == LyricsAnim.State.SUNG) 100f else it }

            canvas.save()
            canvas.translate(0f, lift)
            canvas.scale(scale, scale, letter.centerX, unit.baseline - fontSize * 0.32f)

            paint.reset()
            paint.isAntiAlias = true
            paint.textSize = source.textSize
            paint.typeface = source.typeface
            paint.isSubpixelText = true
            val glowing = applyGlow(
                glow, GLOW_BASE_PX, LETTER_GLOW_RANGE_PX, LyricsAnim.LETTER_GLOW_OPACITY,
                opacity, fontSize,
            )
            fill(unit, gradient, opacity, glowing)
            canvas.drawText(letter.text, letter.x, unit.baseline, paint)
            paint.shader = null
            paint.clearShadowLayer()
            canvas.restore()
        }
    }

    private fun drawInterlude(canvas: Canvas, line: LineLayout, positionMs: Int, delta: Float) {
        val metrics = layout.metrics
        val opacitySpline = LyricsAnim.dotOpacity(simpleMode)
        val fontSize = metrics.dotFontSizePx

        for (unit in line.units) {
            val state = LyricsAnim.stateOf(positionMs, unit.startMs, unit.endMs)
            val progress = LyricsAnim.progressOf(positionMs, unit.startMs, unit.endMs)
            val at = when (state) {
                LyricsAnim.State.ACTIVE -> progress
                LyricsAnim.State.NOT_SUNG -> 0f
                LyricsAnim.State.SUNG -> 1f
            }

            unit.springs.scale.setGoal(LyricsAnim.dotScale.at(at))
            unit.springs.yOffset.setGoal(LyricsAnim.dotYOffset.at(at))
            unit.springs.glow.setGoal(LyricsAnim.dotGlow.at(at))
            unit.springs.opacity?.setGoal(opacitySpline.at(at))

            val scale = unit.springs.scale.step(delta)
            val lift = unit.springs.yOffset.step(delta) * fontSize
            val glow = unit.springs.glow.step(delta)
            val alpha = unit.springs.opacity?.step(delta) ?: 1f

            canvas.save()
            canvas.translate(0f, lift)
            // Dots rest at 0.75 of their box, matching the stylesheet.
            canvas.scale(
                scale * 0.75f, scale * 0.75f, unit.centerX, unit.baseline - fontSize * 0.25f,
            )

            paint.reset()
            paint.isAntiAlias = true
            paint.textSize = metrics.dotPaint.textSize
            paint.typeface = metrics.dotPaint.typeface
            paint.color = whiteWithAlpha(alpha)
            applyGlow(glow, GLOW_BASE_PX, DOT_GLOW_RANGE_PX, DOT_GLOW_OPACITY, alpha, fontSize)
            canvas.drawText(unit.text, unit.x, unit.baseline, paint)
            paint.clearShadowLayer()
            canvas.restore()
        }
    }

    private fun drawSecondary(
        canvas: Canvas,
        line: LineLayout,
        isActive: Boolean,
        opacity: Float,
    ) {
        if (line.secondaryRows.isEmpty()) return
        val source = layout.metrics.secondaryPaint
        paint.reset()
        paint.isAntiAlias = true
        paint.textSize = source.textSize
        paint.typeface = source.typeface
        paint.color = whiteWithAlpha(opacity * if (isActive) 0.8f else 0.45f)
        for (row in line.secondaryRows) {
            canvas.drawText(row.text, row.x, row.baseline, paint)
        }
    }

    /** Songwriters and the source, after the last line. */
    private fun drawFooter(canvas: Canvas) {
        if (layout.footer.isEmpty()) return
        val metrics = layout.metrics
        for (row in layout.footer) {
            val y = row.baseline - scrollY
            if (y < -metrics.lineHeightPx || y > viewportHeight + metrics.lineHeightPx) continue
            val source = if (row.bold) metrics.creditsPaint else metrics.providerPaint
            paint.reset()
            paint.isAntiAlias = true
            paint.textSize = source.textSize
            paint.typeface = source.typeface
            paint.color = whiteWithAlpha(row.alpha)
            canvas.drawText(row.text, contentLeftPx + row.x, y, paint)
        }
    }

    // ---- paint helpers ------------------------------------------------------

    /**
     * The fill sweep.
     *
     * A vertical gradient whose bright edge starts above the syllable and travels down
     * through it as the syllable is sung — bright behind the edge, dim ahead of it. The
     * band is only [LyricsAnim.GRADIENT_BAND] of the box tall, so it reads as a soft
     * wipe rather than a fade.
     */
    private fun fill(unit: PlacedUnit, gradientPercent: Float, opacity: Float, glowing: Boolean) {
        // A glow is drawn under the glyphs, and under a shader it composites differently from
        // under a flat colour — visibly, in the glyph body — so a glowing unit keeps its shader.
        val solid = if (glowing) null else solidFill(gradientPercent, opacity)
        if (solid != null) {
            paint.color = solid
        } else {
            paint.shader = buildShader(unit.gradientTop, unit.gradientHeight, gradientPercent, opacity)
        }
    }

    /**
     * The colour a fill is just a flat one at: before the sweep reaches a unit, or after it has
     * passed, the gradient's band lies wholly above or wholly below the glyphs and paints them
     * one colour. Most units of the line being sung are in one of those two states, and a
     * gradient shader built for each of them, every frame, was most of what the line allocated.
     */
    private fun solidFill(gradientPercent: Float, opacity: Float): Int? = when {
        gradientPercent <= GRADIENT_START -> whiteWithAlpha(dimAlpha() * opacity)
        gradientPercent >= 100f -> whiteWithAlpha(brightAlpha() * opacity)
        else -> null
    }

    private fun brightAlpha() =
        if (simpleMode) LyricsAnim.SIMPLE_FILL_ALPHA_SUNG else LyricsAnim.FILL_ALPHA_SUNG

    private fun dimAlpha() =
        if (simpleMode) LyricsAnim.SIMPLE_FILL_ALPHA_UNSUNG else LyricsAnim.FILL_ALPHA_UNSUNG

    private fun buildShader(
        top: Float,
        height: Float,
        gradientPercent: Float,
        opacity: Float,
    ): Shader? {
        if (height <= 0f) return null
        val brightAlpha = brightAlpha() * opacity
        val dimAlpha = dimAlpha() * opacity

        val fraction = gradientPercent / 100f
        val y0 = top + fraction * height
        val y1 = y0 + LyricsAnim.GRADIENT_BAND * height
        if (y1 - y0 < 0.5f) {
            return null
        }
        return LinearGradient(
            0f, y0, 0f, y1,
            whiteWithAlpha(brightAlpha), whiteWithAlpha(dimAlpha),
            Shader.TileMode.CLAMP,
        )
    }

    /** Returns whether there is a glow to draw. */
    private fun applyGlow(
        glow: Float,
        basePx: Float,
        rangePx: Float,
        opacityMultiplier: Float,
        opacity: Float,
        fontSize: Float,
    ): Boolean {
        val alpha = ((glow * opacityMultiplier / 100f) * opacity).coerceIn(0f, 1f)
        if (alpha <= 0.01f) {
            paint.clearShadowLayer()
            return false
        }
        // Radii come from a 40px reference size, so scale them with the type.
        val radius = (basePx + rangePx * glow) * (fontSize / 40f)
        if (radius <= MIN_BLUR_PX) {
            paint.clearShadowLayer()
            return false
        }
        paint.setShadowLayer(radius, 0f, 0f, whiteWithAlpha(alpha))
        return true
    }

    private fun wordYOffsetSpline() =
        if (simpleMode) LyricsAnim.simpleWordYOffset else LyricsAnim.wordYOffset

    private fun letterYOffsetSpline() =
        if (simpleMode) LyricsAnim.simpleLetterYOffset else LyricsAnim.letterYOffset

    private fun whiteWithAlpha(alpha: Float): Int =
        Color.argb((alpha.coerceIn(0f, 1f) * 255f).toInt(), 255, 255, 255)

    internal companion object {
        /**
         * White, one step short of opaque. An opaque shadow takes the alpha of the text casting it,
         * which here is none, so on Android 11 and older the whole line would vanish.
         */
        const val RECORDED_SHADOW = 0xFEFFFFFF.toInt()

        /** Where the fill sweep begins, in the CSS percentage space it was authored in. */
        const val GRADIENT_START = -20f

        const val GLOW_BASE_PX = 4f
        const val GLOW_RANGE_PX = 2f
        const val LETTER_GLOW_RANGE_PX = 12f
        const val DOT_GLOW_RANGE_PX = 6f
        const val WORD_GLOW_OPACITY = 35f
        const val DOT_GLOW_OPACITY = 90f

        const val MIN_BLUR_PX = 0.4f

        /** How bright a word is before the light reaches it. */
        const val FLOW_DIM = 0.34f
        const val FLOW_BAND_EM = 0.75f
        const val FLOW_LIFT_EM = 0.045f
        const val FLOW_LINE_FADE_MS = 280f
        const val FLOW_RELEASE_MS = 450f

        /** Each line below the one playing sets off this much after the last, for this many of them. */
        const val TRAIL_NANOS = 32_000_000L
        const val TRAIL_LINES = 7
        const val TRAIL_FRAMES = 40

        const val SCROLL_FREQUENCY = 1.15f
        const val SCROLL_DAMPING = 1f
        const val SEEK_THRESHOLD_MS = 1_500

        /**
         * How long to keep drawing after asking the player to seek.
         *
         * Long enough for a slow player to acknowledge, short enough that a mistaken tap
         * does not hold the screen awake.
         */
        const val SEEK_AWAKE_MS = 1_500L
        const val FLING_DECAY_PER_FRAME = 0.94f
        const val FLING_STOP_PX_PER_SEC = 40f
    }
}

/** From where to where [line] is written, its translation included, which can be the longer of the two. */
internal fun highlightSpan(line: LineLayout, metrics: LyricsMetrics): Pair<Float, Float> {
    var from = Float.MAX_VALUE
    var to = 0f
    for (unit in line.units) {
        from = minOf(from, unit.x)
        to = maxOf(to, unit.x + unit.width)
    }
    for (row in line.secondaryRows) {
        from = minOf(from, row.x)
        to = maxOf(to, row.x + metrics.secondaryPaint.measureText(row.text))
    }
    return minOf(from, to) to to
}

/** How far past [line] its box may go, up to [wanted], without touching that of a line beside it. */
internal fun highlightRoom(line: LineLayout, lines: List<LineLayout>, wanted: Float): Float {
    val above = lines.getOrNull(line.index - 1)?.let { line.top - (it.top + it.contentHeight) } ?: Float.MAX_VALUE
    val below = lines.getOrNull(line.index + 1)?.let { it.top - (line.top + line.contentHeight) } ?: Float.MAX_VALUE
    return (minOf(above, below) * 0.4f).coerceIn(0f, wanted)
}
