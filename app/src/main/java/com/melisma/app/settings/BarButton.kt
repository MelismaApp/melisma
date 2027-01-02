package com.melisma.app.settings

/**
 * What the bar over the lyrics can hold, in the order it holds it. Whatever is not in the bar is in
 * the menu at its end, so nothing is lost by leaving one out.
 */
enum class BarButton(val label: String) {
    ROMANIZATION("Romanization"),
    TRANSLATION("Translation"),
    CINEMA("Cinema view"),
    SWAP_SIDE("Swap artwork side"),
    POPUP("Popup lyrics"),
    SCREENSAVER("Screensaver"),
    FREE_READ("Read freely"),
    SELECT("Select lines"),
    CORRECT("Correct a reading"),
    SEARCH("Search this song"),
    UP_NEXT("Up next"),
    THIS_SONG("Source, timing or language"),
    SYNC("Sync by tapping"),
    IMPORT("Load a lyrics file"),
    LOOK_UP("Look up again"),
    SETTINGS("Settings"),
    ;

    companion object {
        val USUAL = setOf(ROMANIZATION, TRANSLATION, CINEMA, SETTINGS)

        /** On a television a menu is several more presses, and the screen is on long enough to burn in. */
        val USUAL_ON_TELEVISION = USUAL + SCREENSAVER
    }
}
