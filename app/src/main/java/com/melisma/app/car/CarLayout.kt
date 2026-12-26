package com.melisma.app.car

import android.graphics.Rect

/** Where the words go on the car's surface, in dp from each edge. */
internal data class CarLayout(
    val start: Float = 0f,
    val top: Float = 0f,
    val end: Float = 0f,
    val bottom: Float = 0f,
    /**
     * Whether the words go under the host's song card rather than beside it.
     *
     * The template has to know as well as the drawing: the card is kept short when there are words
     * beneath it.
     */
    val underCard: Boolean = false,
)

/**
 * The words' place, from the part of the surface the host says is clear.
 *
 * The host puts its card down one side and reports what is left as visible. On a whole screen that is
 * most of it. Sharing the screen with a map, it is a strip a few words wide, while the room under the
 * card goes unused — and unreported, since a rectangle cannot go round a corner. So when the strip is
 * too narrow to read and the surface is tall enough, the words take the full width below the card.
 */
internal fun carLayoutFor(area: Rect, widthPx: Int, heightPx: Int, density: Float): CarLayout {
    if (area.isEmpty || widthPx <= 0 || heightPx <= 0 || density <= 0f) return CarLayout()
    fun dp(px: Int) = px.coerceAtLeast(0) / density
    val beside = CarLayout(
        start = dp(area.left),
        top = dp(area.top),
        end = dp(widthPx - area.right),
        bottom = dp(heightPx - area.bottom),
    )
    // Less than half the width is not enough either, however wide that is: on a large screen the card is
    // short, and words beside it would leave most of the page empty.
    val narrow = area.width() / density < READABLE_WIDTH_DP || area.width() * 2 < widthPx
    val room = heightPx / density - CARD_BOTTOM_DP >= READABLE_HEIGHT_DP
    if (!narrow || !room) return beside
    val side = if (widthPx / density >= WIDE_DP) BUTTONS_DP else EDGE_DP
    return CarLayout(start = side, top = CARD_BOTTOM_DP, end = side, bottom = EDGE_DP, underCard = true)
}

/** Narrower than this, a line of lyrics breaks every two or three words. */
private const val READABLE_WIDTH_DP = 440f

/** Enough for the line being sung with one before it and a couple to come. */
private const val READABLE_HEIGHT_DP = 260f

/** How far down a card of one title and one artist reaches, which no host reports. */
private const val CARD_BOTTOM_DP = 140f

private const val EDGE_DP = 12f

/**
 * On a surface this wide the host may stand its buttons down either side, over the start of every line
 * if that is the left, and it does not say which. There is width enough to keep clear of both.
 */
private const val WIDE_DP = 900f
private const val BUTTONS_DP = 96f

/**
 * What to multiply the type by in the car: the phone's setting times the car's own, no smaller to
 * start from than a car's screen needs, and no larger than leaves room for the line before and the
 * line after, each broken over two rows.
 *
 * [LyricsView][com.melisma.app.ui.lyrics.LyricsView] works its type out from the same height, so what
 * it would have chosen is known here.
 */
internal fun carFontScale(phone: Float, car: Float, heightDp: Float): Float {
    if (heightDp <= 0f) return phone * car
    val phones = (heightDp * TYPE_PER_HEIGHT).coerceIn(PHONE_TYPE_DP)
    val wanted = phones.coerceAtLeast(CAR_TYPE_DP) * phone * car
    return wanted.coerceAtMost(heightDp / ROWS_FOR_THREE_LINES) / phones
}

private const val TYPE_PER_HEIGHT = 0.085f
private val PHONE_TYPE_DP = 21f..40f
private const val CAR_TYPE_DP = 24f

/** In type sizes. The line being sung sits a third of the way down, so what is above it decides. */
private const val ROWS_FOR_THREE_LINES = 8.3f
