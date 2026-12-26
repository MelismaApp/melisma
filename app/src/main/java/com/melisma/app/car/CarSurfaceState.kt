package com.melisma.app.car

import android.graphics.Rect
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * What the car screen's drawing surface is doing, shared between the session and the screens.
 *
 * Two facts, both of which the template has to react to:
 *
 * - **Whether there is a surface at all.** A host that does not grant one — an older Android Auto,
 *   or a head unit that declines — leaves the app with templates and nothing else. That is a
 *   supported outcome rather than a failure, so the screen watches this and falls back to the
 *   two-line pane instead of showing an empty box where the lyrics should be.
 * - **Which part of it is actually visible.** The host draws its own chrome over the surface and
 *   says where, so the lyrics are laid out inside that rectangle rather than underneath a header.
 */
class CarSurfaceState {

    private val _usable = MutableStateFlow(false)

    /**
     * True once the host has handed over a surface that could be drawn on.
     *
     * It stays true when the host takes the surface back, which it does whenever another app covers
     * this one. It gives the surface back only to a template that shows one, so waiting for it before
     * showing that template would be waiting for ever. The layout is kept as well, since it usually
     * comes back the same size and a song card that changes shape on the way is one that flickers.
     */
    val usable: StateFlow<Boolean> = _usable.asStateFlow()

    private val _visibleArea = MutableStateFlow(Rect())

    /**
     * The unobstructed part of the surface, in surface pixels.
     *
     * Empty until the host says otherwise, which the content treats as "all of it" — a first frame
     * drawn edge to edge and corrected a moment later is better than one that is not drawn.
     */
    val visibleArea: StateFlow<Rect> = _visibleArea.asStateFlow()

    private val _layout = MutableStateFlow(CarLayout())

    /** Where the words go, worked out from [visibleArea] and the size of the surface. */
    internal val layout: StateFlow<CarLayout> = _layout.asStateFlow()

    private val _dark = MutableStateFlow(false)

    /** Whether the car says it is night. */
    val dark: StateFlow<Boolean> = _dark.asStateFlow()

    internal fun onDark(dark: Boolean) {
        _dark.value = dark
    }

    private var widthPx = 0
    private var heightPx = 0
    private var density = 1f

    internal fun onSize(widthPx: Int, heightPx: Int, density: Float) {
        this.widthPx = widthPx
        this.heightPx = heightPx
        this.density = density
        _layout.value = carLayoutFor(_visibleArea.value, widthPx, heightPx, density)
    }

    internal fun onDrawing() {
        _usable.value = true
    }

    /** The surface is there and nothing can be drawn on it, so the plain screen is what is left. */
    internal fun onRefused() {
        _usable.value = false
    }

    internal fun onVisibleArea(area: Rect) {
        _visibleArea.value = Rect(area)
        _layout.value = carLayoutFor(area, widthPx, heightPx, density)
    }
}
