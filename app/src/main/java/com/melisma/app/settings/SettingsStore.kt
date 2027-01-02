package com.melisma.app.settings

import android.content.Context
import android.content.SharedPreferences
import com.melisma.app.lyrics.Corrections
import com.melisma.app.lyrics.provider.bearerValue
import com.melisma.app.lyrics.provider.ProviderCredentials
import com.melisma.app.util.isTelevision
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Spicy Lyrics' "Static Background" choice. */
enum class BackgroundStyle(val label: String) {
    /** Album art, blurred and slowly warped: Spicy Lyrics' animated background, ported. */
    ANIMATED("Living"),

    /** The drifting colour field Living was before the port. Lighter on the GPU. */
    LIVING_CLASSIC("Living (classic)"),

    /** The cover turning slowly as soft, dark light; goes with [LyricsStyle.FLOW]. */
    FLOW("Flow"),

    /**
     * Living normally, still where the battery settings ask for it.
     *
     * Which is now the floating window and battery saver, and both are switches of their own — so
     * this and [ANIMATED] differ only in that this one has no argument with them.
     */
    AUTO("Auto"),

    /** Album art, still, blurred by [Settings.backgroundBlur]. Their "Cover Art". */
    COVER_ART("Cover art"),

    /**
     * The artist's image instead of the album's. Their "Artist Header".
     *
     * Only Spotify knows what an artist looks like, so this needs the `sp_dc` cookie; it
     * falls back to the cover art without one.
     */
    ARTIST_HEADER("Artist"),

    /** Flat colour pulled from the artwork. Their "Color". */
    COLOR("Colour"),

    /** Pure black — best on OLED, and for reading. */
    BLACK("Black"),
}

/** Spotify's looping Canvas video, used as the background when a track has one. */
enum class CanvasMode(val label: String) {
    OFF("Off"),
    FULL("Full"),
    BLURRED("Blurred"),
}

/** How the line being sung moves. */
enum class LyricsStyle(val label: String, val description: String) {
    /** Spicy Lyrics' own: words swell and glow, and fill from the top down. */
    BOUNCE("Bounce", "Words swell and glow as they are sung"),

    /** One light moving along the line at the pace of the singing. See `FlowSweep`. */
    FLOW("Flow", "Light runs along the line at the pace of the singing, slowing and stopping with it"),
}

/**
 * How the fill sweep inside a syllable is timed.
 *
 * Spicy Lyrics exposes the same choice as "Text Animation Style".
 */
enum class TextAnimationStyle(val label: String, val description: String) {
    /** Recomputed from the playhead every frame: always exact. */
    CALCULATE("Calculate", "Follows the playhead exactly, every frame"),

    /**
     * Run at a constant rate from the moment the syllable starts. Smoother when the
     * player reports its position coarsely, but drifts slightly across a seek.
     */
    ANIMATE("Animate", "Runs at a steady rate — smoother, slightly less exact"),
}

/**
 * Furigana: the small kana gloss printed over kanji.
 *
 * Hiragana is the convention in print and in songbooks; katakana is what a morphological
 * analyser reports natively and what some karaoke subtitles use, so both are offered.
 */
enum class FuriganaMode(val label: String) {
    OFF("Off"),
    HIRAGANA("Hiragana"),
    KATAKANA("Katakana"),
}

/** How Taiwanese Hokkien is spelled in Latin letters. */
enum class HokkienSpelling(val label: String) {
    /** The Ministry of Education's system, taught in Taiwanese schools since 2006. */
    TAILO("Tâi-lô"),

    /** Pe̍h-ōe-jī, the older church romanization, still what most written Taigi uses. */
    POJ("POJ"),
}

/** How Cantonese is spelled in Latin letters. */
enum class CantoneseSpelling(val label: String) {
    /** The Linguistic Society of Hong Kong's system: tones as numbers, *nei5 hou2*. */
    JYUTPING("Jyutping"),

    /** The older textbook romanization: tones as marks and an *h*, *néih hóu*. */
    YALE("Yale"),
}

/** Which language a song's Chinese characters are read in. */
enum class ChineseReading(val label: String) {
    AUTO("Auto"),
    MANDARIN("Mandarin"),
    HOKKIEN("Hokkien"),
    CANTONESE("Cantonese"),
}

/**
 * Where a translation comes from, which is the whole question.
 *
 * The two are not interchangeable and were never worth hiding behind one switch. A
 * provider translation was written by a person, arrives with the lyrics, costs nothing and
 * works offline — but it is in whatever language that person chose. An on-device one is
 * machine output in the language *you* chose, and costs a one-off ~30 MB model download
 * per language pair.
 */
enum class TranslationSource(val label: String) {
    OFF("Off"),

    /** Only what came with the lyrics. Never downloads anything, never guesses. */
    PROVIDER("From the source"),

    /** ML Kit, into [Settings.translationTarget], unless the source has one in that language. */
    DEVICE("On this device"),
}

/**
 * Where to look for cover art the player did not publish at a useful size.
 *
 * A media session's thumbnail is often 300px or less, which a full-screen background shows
 * up for what it is. Both alternatives here are keyless and public.
 */
enum class ArtworkSource(val label: String) {
    /** Only what the player publishes. No extra requests. */
    PLAYER("Player only"),

    /** Apple's public search. Fast, wide, and returns squares up to 1000px. */
    ITUNES("iTunes"),

    /** MusicBrainz then the Cover Art Archive. Slower, community-run, no rate key. */
    COVER_ART_ARCHIVE("Cover Art Archive"),
}

/**
 * How a caching server of your own is used alongside the ordinary sources.
 *
 * Two modes because they answer different questions. [PARALLEL] is for filling the cache
 * while the server is still being written: every track is asked of both, so the server sees
 * real traffic and the app keeps working whatever the server does. [ONLY] is for testing
 * the server itself — if it cannot answer, nothing else will, which is the only way to find
 * out what it is actually missing.
 */
enum class CacheServerMode(val label: String) {
    PARALLEL("Alongside the others"),
    ONLY("Only the cache server"),
}

/**
 * Where artwork, tempo and Canvas come from once the cache server is asked for them.
 *
 * Separate from [CacheServerMode], which covers the lyrics alone, for now; the two are to become
 * one setting. [ONLY] is for testing the server's extras the way [CacheServerMode.ONLY] tests its
 * lyrics.
 */
enum class ExtrasServerMode(val label: String) {
    FALLBACK("After the phone's own"),
    ONLY("Only the cache server"),
}

/** Which half of the screen the album art and track info occupy in Cinema view. */
enum class MediaPanelSide(val label: String) {
    /** Left in landscape, top in portrait. */
    START("Left / Top"),

    /** Right in landscape, bottom in portrait. */
    END("Right / Bottom"),
}

/** Shape of the floating window. */
enum class PopupShape(val label: String, val widthRatio: Int, val heightRatio: Int) {
    /** Wide, like the YouTube miniplayer. */
    LANDSCAPE("Wide (16:9)", 16, 9),

    /** Tall, like a mini app. */
    PORTRAIT("Tall (9:16)", 9, 16),

    /** Square — fits two or three lyric lines with the art. */
    SQUARE("Square", 1, 1),
}

/** The main layout: lyrics alone, or lyrics beside the album art. */
enum class ViewMode(val label: String) {
    LYRICS("Lyrics"),
    CINEMA("Cinema"),
}

/**
 * Which typeface the lyrics use.
 *
 * Spicy Lyrics ships its own display font; that is Spikerko's asset and is not bundled
 * here, so this picks between the families already on the device.
 */
enum class LyricsFont(val familyName: String?, val label: String) {
    SYSTEM(null, "System"),
    SANS("sans-serif", "Sans"),
    CONDENSED("sans-serif-condensed", "Condensed"),
    SERIF("serif", "Serif"),
    MONO("monospace", "Mono"),
}

/** Where the action row sits — Spicy Lyrics' "View Controls Position". */
enum class ControlsPosition { TOP, BOTTOM }

data class Settings(
    // ---- look ------------------------------------------------------------
    val fontScale: Float = 1f,
    val font: LyricsFont = LyricsFont.SYSTEM,
    val lineBlur: Boolean = true,
    /** Spicy Lyrics' "Simple Lyrics Mode": flatter contrast, no letter emphasis. */
    val simpleMode: Boolean = false,
    /** "Minimal Lyrics Mode": sung lines fade away entirely. */
    val minimalMode: Boolean = false,
    /** Tighter spacing and smaller type, for split-screen or a small window. */
    val compactMode: Boolean = false,
    /** Highlight box behind a line while you press it. */
    val lineTapHighlight: Boolean = true,
    /** Indent duet lines so the two voices read as separate columns. */
    val duetLinePadding: Boolean = true,
    val backgroundStyle: BackgroundStyle = BackgroundStyle.ANIMATED,
    /** Blur radius in px for [BackgroundStyle.COVER_ART]. */
    val backgroundBlur: Int = 24,
    /** Canvas video over [backgroundStyle], which shows whenever there is no video. */
    val canvasMode: CanvasMode = CanvasMode.OFF,

    /**
     * On Data Saver over mobile data, show a Canvas's still instead of nothing.
     *
     * A few dozen kilobytes a track against the video's megabytes, but still a download Data Saver
     * asks apps not to make, so it is asked for rather than assumed.
     */
    val dataSaverStillCanvas: Boolean = false,
    val controlsPosition: ControlsPosition = ControlsPosition.TOP,
    val showVolumeSlider: Boolean = false,
    /**
     * Fetch the artist image, the full-size cover and the tempo from Spotify when a
     * cookie is available. Off means the app uses only what the media session published.
     */
    val useSpotifyExtras: Boolean = true,
    val textAnimationStyle: TextAnimationStyle = TextAnimationStyle.CALCULATE,
    val lyricsStyle: LyricsStyle = LyricsStyle.BOUNCE,
    val viewMode: ViewMode = ViewMode.LYRICS,
    val mediaPanelSide: MediaPanelSide = MediaPanelSide.START,
    val keepScreenOn: Boolean = true,
    /** Songwriters and the lyrics source, after the last line. */
    val showCredits: Boolean = true,

    /**
     * Show the plain two-line screen on Android Auto instead of the full renderer.
     *
     * Off by default, so a car gets the same lyrics the phone draws — the animation included, since
     * that is what makes a line's position readable at a glance. On, it is two lines of static text
     * and nothing else, which is the calmer answer and the one to reach for if the moving version
     * turns out to pull at your eyes.
     *
     * Set here rather than on the car screen on purpose: a car is the worst place to be toggling
     * anything, so every choice the car screen makes is one the phone already made.
     */
    val carSimpleScreen: Boolean = false,
    /** False until the welcome guide has been read once. */
    val welcomeSeen: Boolean = false,

    /**
     * How much disk the lyrics kept for offline may take, in bytes. Zero means no limit.
     *
     * The cache is there to be played from with no connection, so it is not thrown away by
     * Android; this is what stops it growing without end instead. See `LyricsCache.prune`.
     */
    val lyricsLimitBytes: Long = 50L * 1024 * 1024,

    // ---- the copy that keeps itself ---------------------------------------
    /**
     * The folder a daily backup is written to, as a tree URI, or null for none.
     *
     * A document tree rather than a path: it is the only way to keep writing to a folder the user
     * chose without asking for access to all their storage.
     */
    val backupFolder: String? = null,
    /** How many daily copies to keep there; older ones are deleted. */
    val backupKeep: Int = 5,
    /** Whether the daily copy carries the tokens as well as the settings and the lyrics. */
    val backupTokens: Boolean = false,
    /**
     * The folder plain, unencrypted tokens were approved for, or null for none.
     *
     * The folder and not a yes/no, because the answer is only ever about one folder. Somewhere on
     * this device is a different question from somewhere a cloud app syncs, and a choice made for
     * the first must not follow the user to the second — whether they change folders, or restore a
     * backup from a phone that was set up differently. Plain tokens are written only while this
     * equals [backupFolder]; anything else means nobody has said yes to *this* folder.
     */
    val backupPlainFolder: String? = null,
    /** Whether the daily copy carries the saved lyrics. */
    val backupLyrics: Boolean = false,
    /** When the last daily copy was written. */
    val backupAtMs: Long = 0L,
    /** Why the last daily copy could not be written, or null when it was. */
    val backupFailure: String? = null,
    /** Names of files that should have been deleted from a backup folder and could not be. */
    val backupLeftovers: List<String> = emptyList(),

    // ---- timing ----------------------------------------------------------
    /** Nudges every timestamp. Positive means "the lyrics are late, pull them earlier". */
    val syncOffsetMs: Int = 0,
    /** What the music is heard through now, whose own offset [syncOffsetMs] is. Null when not known. */
    val audioOutput: String? = null,
    /**
     * Added to [offsetFor] on a car's screen: how the car's speakers differ from the phone's.
     *
     * [carName]'s own, or the one shared by every car that does not say what it is.
     */
    val carSyncOffsetMs: Int = 0,
    /** The car last connected, when it said what it was. */
    val carName: String? = null,
    /** Multiplies [fontScale] on a car's screen, which is read from further away. */
    val carTextScale: Float = DEFAULT_CAR_TEXT_SCALE,
    /**
     * Songs given an offset of their own, by track key, added to [syncOffsetMs].
     *
     * The two are different corrections: [syncOffsetMs] is what the song is heard through, which is
     * wrong by the same amount for everything, while a song whose lyrics were timed against another
     * master is wrong only there.
     */
    val trackOffsets: Map<String, Int> = emptyMap(),
    val tapLineToSeek: Boolean = true,
    /** What the bar over the lyrics holds; the rest is in its menu. */
    val barButtons: Set<BarButton> = BarButton.USUAL,
    /** Say what the player has queued next, near the end of a song. */
    val showUpNext: Boolean = true,
    /** How long the app is left alone before it shows its own screensaver; 0 for never. */
    val screensaverAfterMinutes: Int = 0,
    /** How long after you stop dragging before the lyrics take the scroll back. */
    val autoScrollResumeMs: Int = 1_200,
    /** Every line lit and the page left to the reader; the line being sung still animates. */
    val freeRead: Boolean = false,

    // ---- language --------------------------------------------------------
    val showRomanization: Boolean = true,
    val romanizationStripsDiacritics: Boolean = false,
    /**
     * Keep the original characters, small, under a line the reading replaced.
     *
     * Off by default because it costs a row of height per line, and most readers of a romanization
     * cannot read the characters anyway. On, it is the only way to tell which word a reading meant:
     * for Chinese every character gets one fixed reading regardless of the word it sits in, so 音乐
     * comes out `yin le` where it is said *yinyue*, and nothing but the characters says so.
     */
    val showOriginalUnderRomanization: Boolean = false,
    /** Only applies while romanization is off — the gloss belongs over the original text. */
    val furigana: FuriganaMode = FuriganaMode.OFF,
    val hokkienSpelling: HokkienSpelling = HokkienSpelling.TAILO,
    val cantoneseSpelling: CantoneseSpelling = CantoneseSpelling.JYUTPING,
    /**
     * Tell Hokkien and Cantonese songs from Mandarin ones by their words. Off, every song is read
     * as Mandarin unless told.
     */
    val detectHokkien: Boolean = true,
    /**
     * Songs told which language they are, by track key. Auto is not stored; a song absent from here
     * is decided by the server's tag, then by the detector.
     */
    val chineseReadings: Map<String, ChineseReading> = emptyMap(),
    /** What has been said about how songs are read. What was said before this existed is in the two around it. */
    val corrections: Corrections = Corrections(),
    /** Songs whose singer sings the particle 了 *liǎo*, by track key. */
    val liaoTracks: Set<String> = emptySet(),
    /**
     * The source whose lyrics to show for a track, by its cache key, where the listener chose one
     * over the best answer. Absent means the ranking decides.
     */
    val sourceChoices: Map<String, String> = emptyMap(),
    val translationSource: TranslationSource = TranslationSource.PROVIDER,
    val translationTarget: String = "en",
    val translationWifiOnly: Boolean = true,

    // ---- popup lyrics ----------------------------------------------------
    /** Allow the floating window at all. */
    val popupLyricsEnabled: Boolean = true,
    /** Shrink into it automatically when you leave the app, the way YouTube does. */
    val popupAutoEnter: Boolean = true,
    val popupShape: PopupShape = PopupShape.LANDSCAPE,
    /** Show the cover and title in the floating window as well as the lyrics. */
    val popupShowArtwork: Boolean = true,

    /**
     * Hold the background still in the floating window.
     *
     * On by default: the window is what stays on screen over whatever else you are doing, often for
     * an hour at a time, and a drifting background is the most expensive thing this app draws. Off
     * keeps the animated one there too.
     */
    val popupStillBackground: Boolean = true,

    // ---- providers -------------------------------------------------------
    /**
     * Look the next queued track up before it starts.
     *
     * Only possible when the player publishes a queue, which most do not, so this is free
     * where it does nothing and worth it where it works: the lyrics are on screen the
     * instant the track changes, and it works with no signal.
     */
    val prefetchNextTrack: Boolean = true,
    /** With [prefetchNextTrack], every song Up next would show rather than only the first. */
    val prefetchQueue: Boolean = false,
    /**
     * Ask a catalogue for the exact recording when the player names the track by its own id.
     *
     * Deezer answers for a Deezer id with no key, and the cache server for the rest. Only the id
     * leaves the phone, and it turns every source's title search into an exact match.
     */
    val identifyTracks: Boolean = true,
    val enabledProviders: Set<String> = DEFAULT_ENABLED_PROVIDERS,
    val providerOrder: List<String> = DEFAULT_PROVIDER_ORDER,

    /**
     * Players whose sessions to ignore, by package name.
     *
     * The app follows every media session on the device except its own, which is right for a music
     * player and wrong for everything else that publishes one: a video, a podcast, a browser tab. Those
     * arrive shaped exactly like a track — a title, an artist, a duration — get looked up, and land in
     * the cache as songs that do not exist.
     *
     * Empty by default. Nothing is guessed at from the package name or the metadata: a long duration and
     * "Official Video" in the title describe a great many real songs, and silently ignoring a player
     * would be a worse failure than a cluttered cache, because it looks like the app is broken.
     */
    val ignoredPlayers: Set<String> = emptySet(),

    /**
     * Every player that has published a session, by package name, with the label to show for it.
     *
     * Remembered so the list in Settings has something in it: a player is only visible while it holds a
     * session, and "turn off the app that polluted your cache yesterday" needs it to be listed today.
     */
    val seenPlayers: Map<String, String> = emptyMap(),

    // ---- credentials and endpoints ---------------------------------------
    val spDcCookie: String? = null,
    val lrcLibBaseUrl: String = DEFAULT_LRCLIB_URL,
    val neteaseBaseUrl: String = DEFAULT_NETEASE_URL,
    val amllBaseUrl: String = DEFAULT_AMLL_URL,
    val neteaseCookie: String? = null,
    val appleDeveloperToken: String? = null,
    val appleMusicUserToken: String? = null,
    val appleStorefront: String = "us",
    val spicyLyricsKey: String? = null,

    // ---- background --------------------------------------------------------
    /**
     * Minutes of nothing playing, with the app off screen, before it stops watching. 0 never does.
     *
     * Reading what is playing requires an enabled notification listener, and an enabled listener is
     * a bound service: Android keeps the process resident and delivers every notification on the
     * device to it, whether or not anything is playing. That is why the app appeared never to close.
     * Standing the listener down gives the process back.
     *
     * The cost, stated plainly because it is real: while stood down the app cannot see a track
     * starting. Opening it starts watching again.
     */
    val backgroundTimeoutMinutes: Int = 10,

    // ---- battery saver -----------------------------------------------------
    /**
     * Take the phone's own battery saver as a instruction to ease off.
     *
     * The system dims its own animations in this mode for exactly this reason, and an app whose
     * entire purpose is to be left on screen has more to give back than most. What it actually
     * does is the three switches below, each one separate: every measure here trades something
     * away, and which trade is worth making is not the same answer for everybody.
     */
    val followBatterySaver: Boolean = true,

    /** Hold the drifting background still while saving. The largest saving, and the cheapest to give up. */
    val saverStillBackground: Boolean = true,

    /**
     * How Living holds still while saving: frozen on a frame, or swapped for the still cover art.
     *
     * Both cost the same once drawn, so this is a matter of look. The floating window always
     * freezes. Living (classic) always swaps, having no still form.
     */
    val saverFreezeLiving: Boolean = true,

    /**
     * While saving, show a Canvas as its still rather than the style under it.
     *
     * Drawn once, like a frozen Living, so it costs no more to show; the one cost is the still's
     * download, a few dozen kilobytes a track.
     */
    val saverStillCanvas: Boolean = true,

    /**
     * Stop holding the screen awake while saving.
     *
     * Off by default, alone among these: the screen is far and away the most expensive thing on the
     * phone, but a lyrics screen that goes dark mid-song is the one measure here that breaks what
     * the app is for.
     */
    val saverReleaseScreen: Boolean = false,

    /** Skip looking the next queued track up early while saving. */
    val saverSkipPrefetch: Boolean = true,

    // ---- updates ----------------------------------------------------------
    /**
     * Look for a new release on launch, at most every few hours.
     *
     * On by default: the app is installed from an APK, so nothing else will ever tell the
     * user a fix exists. It is one small request to a public endpoint, and it downloads
     * nothing until they say so.
     */
    val autoUpdateCheck: Boolean = true,
    /** Offer versions published before they are finished, too. */
    val preReleases: Boolean = false,
    val lastUpdateCheckAt: Long = 0L,

    /**
     * Install updates through Shizuku, when it is there and has given permission.
     *
     * Off until asked for, and only offered when Shizuku is on the device. Its point is the
     * tap it removes: Play Protect asks about every APK it has not seen, and an install made
     * with the identity the user granted Shizuku is not asked about at all.
     */
    val shizukuUpdates: Boolean = false,

    /** A version the user chose to skip. A later one is still offered. */
    val skippedUpdateVersion: String? = null,

    // ---- developer options ------------------------------------------------
    /** Reveals the section below in Settings. Off, and none of it is reachable. */
    val developerMode: Boolean = false,
    val cacheServerUrl: String? = null,
    val cacheServerKey: String? = null,
    val cacheServerMode: CacheServerMode = CacheServerMode.PARALLEL,

    /**
     * A web access token copied out of Spotify's player, since the cookie route is closed.
     *
     * Short-lived by nature — an hour or so — so it lives with the developer options rather
     * than being offered as something to set up and forget.
     */
    val spotifyWebToken: String? = null,

    val artworkSource: ArtworkSource = ArtworkSource.PLAYER,

    /**
     * Ask the cache server for artwork, tempo and Canvas as well as the words.
     *
     * The reason to want this: a Spotify token lasts an hour and an Apple one a few months, but a
     * cover URL and a tempo, once known, are true forever. The server collects them with its own
     * tokens; the app only asks.
     */
    val cacheServerExtras: Boolean = false,

    val cacheServerExtrasMode: ExtrasServerMode = ExtrasServerMode.FALLBACK,

    /**
     * Let a hidden WebView renew the Spotify token from the `sp_dc` cookie.
     *
     * Off by default and behind developer options, because it is automated access to a service
     * whose terms discourage it. A private server can take that position for one person; a signed
     * APK that anybody installs is a different proposition, so this is a switch its owner throws
     * rather than a feature that ships on.
     */
    val spotifyBrowserToken: Boolean = false,
) {
    /**
     * How far ahead of the player the lyrics should run for the track under [key], in milliseconds:
     * this phone's offset plus whatever that one song was given.
     *
     * Every screen asks for it here or through [carOffsetFor], so that a car and a phone differ only
     * by what was set for the car.
     */
    fun offsetFor(trackKey: String?): Int = syncOffsetMs + (trackKey?.let { trackOffsets[it] } ?: 0)

    /** [offsetFor], for the car's screens. */
    fun carOffsetFor(trackKey: String?): Int = offsetFor(trackKey) + carSyncOffsetMs

    /** True when a cache server is configured and the developer options are on. */
    val cacheServerActive: Boolean
        get() = developerMode && !cacheServerUrl.isNullOrBlank()

    /** True when that server should also be asked for artwork, tempo and Canvas. */
    val cacheServerExtrasActive: Boolean
        get() = cacheServerActive && cacheServerExtras

    /** True when artwork, tempo and Canvas should come from that server and nowhere else. */
    val cacheServerExtrasOnly: Boolean
        get() = cacheServerExtrasActive && cacheServerExtrasMode == ExtrasServerMode.ONLY

    /** Only with the switch on, developer options on, and a cookie to use. */
    val spotifyBrowserTokenActive: Boolean
        get() = developerMode && spotifyBrowserToken && !spDcCookie.isNullOrBlank()

    companion object {
        val DEFAULT_PROVIDER_ORDER = listOf(
            // Highest first, and the order only breaks ties: a word-by-word result always
            // beats a line-by-line one whatever the order says, because that is the
            // difference between karaoke and a teleprompter.
            //
            // Within a tier this is about how the match was made. Your own file is a
            // certainty. Apple and Spotify identify the recording — Spotify by the id the
            // media session handed us, which cannot be the wrong song — so they come before
            // the databases that have to guess from a title.
            // lrc.red serves Apple's own data by ISRC, so it sits with Apple: exact when the
            // recording is known, a guess from a title when it is not.
            // Spicy Lyrics answers by Spotify id or ISRC too, with hand-made community syncs
            // ahead of the catalogues' own. It goes after Apple, which only someone who set up
            // its tokens has and whose words need not be deleted after a month, and before the
            // rest.
            "local", "cacheserver", "applemusic", "spicylyrics", "lrcred", "spotify", "amll", "netease",
            "lrclib",
        )

        /**
         * The ones that work with no setup. The rest need a token, or are somebody
         * else's service, so they stay off until asked for.
         */
        /**
         * On unless it needs something the user has not given it.
         *
         * `spotify` is here despite needing a token: it reports itself unconfigured without
         * one and is skipped rather than queried, so leaving it on costs nothing — and
         * leaving it *off* meant pasting a token changed nothing, which is not what anyone
         * would expect. `applemusic` stays off because it needs two tokens and one of them
         * is a paid membership away.
         */
        val DEFAULT_ENABLED_PROVIDERS =
            setOf("local", "cacheserver", "spicylyrics", "spotify", "lrcred", "amll", "netease", "lrclib")

        /**
         * Default-on sources added after installs started keeping their own list. An install
         * from before one of these existed has it switched on once; see [offerNewDefaults].
         */
        val DEFAULTS_ADDED_LATER = setOf("lrcred", "spicylyrics")

        const val DEFAULT_CAR_TEXT_SCALE = 1.25f

        const val DEFAULT_LRCLIB_URL = "https://lrclib.net"
        const val DEFAULT_NETEASE_URL = "https://music.163.com"
        const val DEFAULT_AMLL_URL = "https://api.amll.dev"
    }
}

/**
 * Plain [SharedPreferences] behind a [StateFlow]. No DataStore: every value here is a
 * handful of bytes read once at startup, and the synchronous commit keeps the token
 * caches simple.
 *
 * Also serves as the credential store for the providers that need one, so nothing else
 * has to know where those secrets live.
 */
class SettingsStore internal constructor(
    context: Context,
    /**
     * How the kept backup passphrase is wrapped. Null means the device's keystore, which is what
     * the app uses; a test passes its own, because a unit test has no keystore and what is worth
     * checking is the keeping, not the cipher.
     */
    backupCrypto: PassphraseVault.Crypto? = null,
) : ProviderCredentials {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("melisma", Context.MODE_PRIVATE)

    /**
     * Cookies and tokens, kept in their own file so backup can be told to leave them
     * alone.
     *
     * Settings are worth restoring onto a new phone; a signed-in Spotify session is not.
     * These are live credentials for the user's own accounts, and the app tells them so —
     * "stays on this device" has to be true, which means it cannot be in a cloud backup or
     * a device-to-device transfer. Backup rules work per file, so the only way to say it is
     * to put them in a different one.
     */
    private val secrets: SharedPreferences =
        context.getSharedPreferences(SECRETS_FILE, Context.MODE_PRIVATE)

    /**
     * What is only true of this install: the backup folder it was granted, and what it has written
     * there. A file of its own, because Android backs up `melisma.xml` and its rules work per file.
     */
    private val device: SharedPreferences =
        context.getSharedPreferences(DEVICE_FILE, Context.MODE_PRIVATE)

    init {
        adoptPreRenameFiles(context)
        migrateSecrets()
        retireSecrets()
        offerNewDefaults()
    }

    /**
     * Switch on a default-on source that this install never had the chance to leave on.
     *
     * The enabled set is stored whole once the user touches it, so a source added to the defaults
     * later would stay off for everyone who installed before it — a free source nobody knew to look
     * for. Each default is offered once: the ones offered are remembered, and a source the user then
     * switches off stays off.
     */
    private fun offerNewDefaults() {
        val offered = prefs.getStringSet(KEY_PROVIDERS_OFFERED, null)
            ?: (Settings.DEFAULT_ENABLED_PROVIDERS - Settings.DEFAULTS_ADDED_LATER)
        val fresh = Settings.DEFAULT_ENABLED_PROVIDERS - offered
        if (fresh.isEmpty() && offered == Settings.DEFAULT_ENABLED_PROVIDERS) return
        val editor = prefs.edit().putStringSet(KEY_PROVIDERS_OFFERED, Settings.DEFAULT_ENABLED_PROVIDERS)
        prefs.getStringSet(KEY_PROVIDERS_ON, null)?.let { stored ->
            if (fresh.isNotEmpty()) editor.putStringSet(KEY_PROVIDERS_ON, stored + fresh)
        }
        editor.apply()
    }

    /**
     * Take over the preference files written when the app was called Better Lyrics.
     *
     * The rename changed the application id, which means Android treats the new build as a different
     * app and gives it empty storage — so a phone that had the old one installed keeps its settings on
     * disk under the old file names with nothing reading them. This adopts them once.
     *
     * Only when the current files are *empty*, so it can never overwrite a live setting, and it
     * copies rather than moves: if this turns out to have gone wrong, the originals are still there.
     * Delete this once nobody is upgrading across the rename any more.
     */
    private fun adoptPreRenameFiles(context: Context) {
        fun adopt(from: String, into: SharedPreferences) {
            if (into.all.isNotEmpty()) return
            val legacy = context.getSharedPreferences(from, Context.MODE_PRIVATE)
            if (legacy.all.isEmpty()) return
            val editor = into.edit()
            for ((key, value) in legacy.all) {
                when (value) {
                    is String -> editor.putString(key, value)
                    is Boolean -> editor.putBoolean(key, value)
                    is Int -> editor.putInt(key, value)
                    is Long -> editor.putLong(key, value)
                    is Float -> editor.putFloat(key, value)
                    is Set<*> -> editor.putStringSet(key, value.filterIsInstance<String>().toSet())
                }
            }
            editor.commit()
        }
        adopt(LEGACY_FILE, prefs)
        adopt(LEGACY_SECRETS_FILE, secrets)
    }

    // ---- backup and restore -------------------------------------------------

    /**
     * Every ordinary setting, for a file the user keeps. Never a credential: those are asked for
     * separately, encrypted separately, and it must not be possible to include one by forgetting.
     */
    fun exportableSettings(): Map<String, Any?> =
        prefs.all.filterKeys { it !in SECRET_KEYS && it !in LOCAL_ONLY_KEYS }

    /**
     * The settings worth sending from a phone to a television: all but the ones that fit the screen,
     * the headphones or the storage of the device they were chosen on.
     */
    fun settingsForTelevision(): Map<String, Any?> = exportableSettings().filterKeys { it !in OF_THIS_DEVICE }

    /** Every credential. Only ever called when the user has asked for them and given a passphrase. */
    fun exportableCredentials(): Map<String, Any?> = secrets.all.filterKeys { it !in LOCAL_ONLY_KEYS }

    /**
     * Put values back.
     *
     * Keys absent from the file are left alone rather than reset, so restoring an old backup onto a
     * newer version does not wipe settings that did not exist when it was written. Unknown keys are
     * written anyway and simply never read — harmless, and cheaper than a list to keep in step.
     */
    fun restore(settings: Map<String, Any?>, credentials: Map<String, Any?>) {
        // A file written by an older build may still carry these; they belong to the install that
        // wrote them, not to the person. A restored tree URI is a folder this app has no grant for,
        // so the sheet would show a destination that silently never writes — and a restored
        // passphrase blob is wrapped by another phone's keystore, which would quietly replace a
        // working one with something this device cannot open.
        val portable = settings.filterKeys { it !in LOCAL_ONLY_KEYS }.toMutableMap()
        // Added to rather than replaced: each carries when it was made, so the newer of two wins.
        (portable[KEY_CORRECTIONS] as? String)?.let(Corrections::fromJson)?.let {
            portable[KEY_CORRECTIONS] = current.corrections.mergedWith(it).toJson()
        }
        if (portable.isNotEmpty()) {
            apply(prefs, portable)
            // A backup with its own list of sources but no record of what it was offered predates
            // the offering, so this install's record must not stand in for it.
            if (KEY_PROVIDERS_ON in portable && KEY_PROVIDERS_OFFERED !in portable) {
                prefs.edit().remove(KEY_PROVIDERS_OFFERED).commit()
            }
            offerNewDefaults()
        }
        credentials.filterKeys { it !in LOCAL_ONLY_KEYS }
            .takeIf { it.isNotEmpty() }
            ?.let { apply(secrets, it) }
        publish()
    }

    private fun apply(target: SharedPreferences, values: Map<String, Any?>) {
        val editor = target.edit()
        for ((key, value) in values) {
            when (value) {
                is String -> editor.putString(key, value)
                is Boolean -> editor.putBoolean(key, value)
                is Int -> editor.putInt(key, value)
                is Long -> editor.putLong(key, value)
                is Float -> editor.putFloat(key, value)
                is Set<*> -> editor.putStringSet(key, value.filterIsInstance<String>().toSet())
            }
        }
        editor.commit()
    }

    /**
     * Move credentials written by an earlier version out of the backed-up file.
     *
     * Runs once — after it, the keys are gone from `melisma` and this finds nothing.
     * Anything already carried into a backup is beyond reach here; this stops it happening
     * again, and re-entering a cookie is a smaller cost than leaving one in the cloud.
     */
    /** Credentials for sources the app no longer has are deleted, wherever an old version left them. */
    private fun retireSecrets() {
        val inPrefs = RETIRED_SECRET_KEYS.filter { prefs.contains(it) }
        val inSecrets = RETIRED_SECRET_KEYS.filter { secrets.contains(it) }
        if (inPrefs.isNotEmpty()) prefs.edit().apply { inPrefs.forEach { remove(it) } }.commit()
        if (inSecrets.isNotEmpty()) secrets.edit().apply { inSecrets.forEach { remove(it) } }.commit()
    }

    /** Whether the one-time clean-up named by [key] has run. */
    fun isDone(key: String): Boolean = prefs.getBoolean(key, false)

    fun markDone(key: String) = edit { putBoolean(key, true) }

    private fun migrateSecrets() {
        val present = SECRET_KEYS.filter { prefs.contains(it) }
        if (present.isEmpty()) return

        val target = secrets.edit()
        val source = prefs.edit()
        for (key in present) {
            when (val value = prefs.all[key]) {
                is String -> target.putString(key, value)
                is Long -> target.putLong(key, value)
                is Int -> target.putInt(key, value)
                is Boolean -> target.putBoolean(key, value)
            }
            source.remove(key)
        }
        target.commit()
        source.commit()
    }

    private val television = context.isTelevision()

    /** A television is wide enough for the cover beside the words, and reads better with it. */
    private val defaultViewMode =
        if (television) ViewMode.CINEMA else ViewMode.LYRICS

    private val _settings = MutableStateFlow(read())
    val settings: StateFlow<Settings> = _settings.asStateFlow()

    val current: Settings get() = _settings.value

    private fun read(): Settings = Settings(
        fontScale = prefs.getFloat(KEY_FONT_SCALE, 1f),
        font = prefs.enum(KEY_FONT, LyricsFont.SYSTEM),
        lineBlur = prefs.getBoolean(KEY_LINE_BLUR, true),
        simpleMode = prefs.getBoolean(KEY_SIMPLE_MODE, false),
        minimalMode = prefs.getBoolean(KEY_MINIMAL_MODE, false),
        compactMode = prefs.getBoolean(KEY_COMPACT_MODE, false),
        lineTapHighlight = prefs.getBoolean(KEY_LINE_TAP_HIGHLIGHT, true),
        duetLinePadding = prefs.getBoolean(KEY_DUET_PADDING, true),
        backgroundStyle = prefs.enum(KEY_BACKGROUND, BackgroundStyle.ANIMATED),
        backgroundBlur = prefs.getInt(KEY_BACKGROUND_BLUR, 24),
        canvasMode = prefs.enum(KEY_CANVAS, CanvasMode.OFF),
        dataSaverStillCanvas = prefs.getBoolean(KEY_DATA_SAVER_STILL_CANVAS, false),
        controlsPosition = prefs.enum(KEY_CONTROLS_POSITION, ControlsPosition.TOP),
        showVolumeSlider = prefs.getBoolean(KEY_VOLUME_SLIDER, false),
        useSpotifyExtras = prefs.getBoolean(KEY_SPOTIFY_EXTRAS, true),
        textAnimationStyle = prefs.enum(KEY_TEXT_ANIMATION, TextAnimationStyle.CALCULATE),
        lyricsStyle = prefs.enum(KEY_LYRICS_STYLE, LyricsStyle.BOUNCE),
        viewMode = prefs.enum(KEY_VIEW_MODE, defaultViewMode),
        mediaPanelSide = prefs.enum(KEY_PANEL_SIDE, MediaPanelSide.START),
        keepScreenOn = prefs.getBoolean(KEY_KEEP_SCREEN_ON, true),
        carSimpleScreen = prefs.getBoolean(KEY_CAR_SIMPLE, false),
        showCredits = prefs.getBoolean(KEY_SHOW_CREDITS, true),
        welcomeSeen = prefs.getBoolean(KEY_WELCOME_SEEN, false),
        lyricsLimitBytes = prefs.getLong(KEY_LYRICS_LIMIT, 50L * 1024 * 1024),
        backupFolder = device.trimmed(KEY_BACKUP_FOLDER),
        backupKeep = prefs.getInt(KEY_BACKUP_KEEP, 5),
        backupTokens = device.getBoolean(KEY_BACKUP_TOKENS, false),
        backupPlainFolder = device.trimmed(KEY_BACKUP_PLAIN_FOLDER),
        backupLyrics = prefs.getBoolean(KEY_BACKUP_LYRICS, false),
        backupAtMs = device.getLong(KEY_BACKUP_AT, 0L),
        backupFailure = device.trimmed(KEY_BACKUP_FAILURE),
        backupLeftovers = unfinishedBackups.filter { it.stuck }.map { it.name },

        // One with none of its own starts from the offset there was before each had one.
        syncOffsetMs = audioOutput?.let { offsetsIn(KEY_OUTPUT_OFFSETS)[it] } ?: prefs.getInt(KEY_SYNC_OFFSET, 0),
        audioOutput = audioOutput,
        carSyncOffsetMs = prefs.getString(KEY_CAR_NAME, null)?.let { offsetsIn(KEY_CAR_OFFSETS)[it] }
            ?: prefs.getInt(KEY_CAR_SYNC_OFFSET, 0),
        carName = prefs.getString(KEY_CAR_NAME, null),
        carTextScale = prefs.getFloat(KEY_CAR_TEXT_SCALE, Settings.DEFAULT_CAR_TEXT_SCALE),
        trackOffsets = offsetsIn(KEY_TRACK_OFFSETS),
        tapLineToSeek = prefs.getBoolean(KEY_TAP_TO_SEEK, true),
        barButtons = prefs.getStringSet(KEY_BAR_BUTTONS, null)
            ?.let { names -> BarButton.entries.filterTo(LinkedHashSet()) { it.name in names } }
            ?: if (television) BarButton.USUAL_ON_TELEVISION else BarButton.USUAL,
        showUpNext = prefs.getBoolean(KEY_UP_NEXT, true),
        screensaverAfterMinutes = prefs.getInt(KEY_SCREENSAVER_AFTER, 0),
        autoScrollResumeMs = prefs.getInt(KEY_SCROLL_RESUME, 1_200),
        freeRead = prefs.getBoolean(KEY_FREE_READ, false),

        showRomanization = prefs.getBoolean(KEY_ROMANIZE, true),
        romanizationStripsDiacritics = prefs.getBoolean(KEY_STRIP_DIACRITICS, false),
        showOriginalUnderRomanization = prefs.getBoolean(KEY_SHOW_ORIGINAL, false),
        furigana = prefs.enum(KEY_FURIGANA, FuriganaMode.OFF),
        hokkienSpelling = prefs.enum(KEY_HOKKIEN_SPELLING, HokkienSpelling.TAILO),
        cantoneseSpelling = prefs.enum(KEY_CANTONESE_SPELLING, CantoneseSpelling.JYUTPING),
        detectHokkien = prefs.getBoolean(KEY_DETECT_HOKKIEN, true),
        corrections = corrections(),
        liaoTracks = prefs.getStringSet(KEY_LIAO_TRACKS, null).orEmpty().toSet(),
        sourceChoices = prefs.getStringSet(KEY_SOURCE_CHOICES, null).orEmpty().mapNotNull { entry ->
            val split = entry.lastIndexOf(READING_SEPARATOR)
            if (split <= 0 || split == entry.lastIndex) null else entry.substring(0, split) to entry.substring(split + 1)
        }.toMap(),
        chineseReadings = prefs.getStringSet(KEY_CHINESE_READINGS, null).orEmpty().mapNotNull { entry ->
            val split = entry.lastIndexOf(READING_SEPARATOR)
            if (split <= 0) return@mapNotNull null
            val reading = ChineseReading.entries.firstOrNull { it.name == entry.substring(split + 1) }
            reading?.takeIf { it != ChineseReading.AUTO }?.let { entry.substring(0, split) to it }
        }.toMap(),
        translationSource = prefs.translationSource(),
        translationTarget = prefs.getString(KEY_TRANSLATE_TARGET, "en") ?: "en",
        translationWifiOnly = prefs.getBoolean(KEY_TRANSLATE_WIFI, true),

        popupLyricsEnabled = prefs.getBoolean(KEY_POPUP_ENABLED, true),
        popupAutoEnter = prefs.getBoolean(KEY_POPUP_AUTO, true),
        popupShape = prefs.enum(KEY_POPUP_SHAPE, PopupShape.LANDSCAPE),
        popupShowArtwork = prefs.getBoolean(KEY_POPUP_ARTWORK, true),
        popupStillBackground = prefs.getBoolean(KEY_POPUP_STILL_BACKGROUND, true),

        prefetchNextTrack = prefs.getBoolean(KEY_PREFETCH_NEXT, true),
        prefetchQueue = prefs.getBoolean(KEY_PREFETCH_QUEUE, false),
        identifyTracks = prefs.getBoolean(KEY_IDENTIFY_TRACKS, true),
        enabledProviders = prefs.getStringSet(KEY_PROVIDERS_ON, null)
            ?.filter { it in Settings.DEFAULT_PROVIDER_ORDER }?.toSet()
            ?: Settings.DEFAULT_ENABLED_PROVIDERS,
        ignoredPlayers = prefs.getStringSet(KEY_PLAYERS_IGNORED, null).orEmpty(),
        seenPlayers = prefs.getStringSet(KEY_PLAYERS_SEEN, null).orEmpty()
            .mapNotNull { entry ->
                // `package\u0000label`, because a label can contain anything a developer typed and a
                // separator that cannot appear in either half is the only kind worth using.
                val at = entry.indexOf('\u0000')
                if (at <= 0) null else entry.take(at) to entry.substring(at + 1)
            }
            .toMap(),
        providerOrder = prefs.getString(KEY_PROVIDER_ORDER, null)
            ?.split(',')?.filter { it.isNotBlank() }
            ?.filter { it in Settings.DEFAULT_PROVIDER_ORDER }
            ?.let { stored ->
                // Keep any provider added in a later version, even if the stored order predates it.
                // Each goes just above the source it precedes by default: last, its answers would
                // lose every tie to sources it is meant to be asked before. The cache server goes
                // first, since its whole purpose is to answer before anything goes to the network.
                // A source removed in a later version is dropped on the way in, so no row is drawn
                // for it.
                val order = stored.toMutableList()
                val defaults = Settings.DEFAULT_PROVIDER_ORDER
                // Last first, so the source each is placed by is already in the order.
                defaults.indices.reversed().forEach { rank ->
                    val id = defaults[rank]
                    if (id in order) return@forEach
                    val next = defaults.drop(rank + 1).firstOrNull { it in order }
                    when {
                        id == "cacheserver" -> order.add(0, id)
                        next != null -> order.add(order.indexOf(next), id)
                        else -> order.add(id)
                    }
                }
                order
            }
            ?: Settings.DEFAULT_PROVIDER_ORDER,

        spDcCookie = secrets.trimmed(KEY_SP_DC),
        lrcLibBaseUrl = prefs.trimmed(KEY_LRCLIB_URL) ?: Settings.DEFAULT_LRCLIB_URL,
        neteaseBaseUrl = prefs.trimmed(KEY_NETEASE_URL) ?: Settings.DEFAULT_NETEASE_URL,
        amllBaseUrl = prefs.trimmed(KEY_AMLL_URL) ?: Settings.DEFAULT_AMLL_URL,
        neteaseCookie = secrets.trimmed(KEY_NETEASE_COOKIE),
        appleDeveloperToken = secrets.trimmed(KEY_APPLE_DEV_TOKEN),
        appleMusicUserToken = secrets.trimmed(KEY_APPLE_USER_TOKEN),
        appleStorefront = prefs.trimmed(KEY_APPLE_STOREFRONT) ?: "us",
        spicyLyricsKey = secrets.trimmed(KEY_SPICY_KEY),

        backgroundTimeoutMinutes = prefs.getInt(KEY_BACKGROUND_TIMEOUT, 10),
        followBatterySaver = prefs.getBoolean(KEY_FOLLOW_SAVER, true),
        saverStillBackground = prefs.getBoolean(KEY_SAVER_STILL_BACKGROUND, true),
        saverFreezeLiving = prefs.getBoolean(KEY_SAVER_FREEZE_LIVING, true),
        saverStillCanvas = prefs.getBoolean(KEY_SAVER_STILL_CANVAS, true),
        saverReleaseScreen = prefs.getBoolean(KEY_SAVER_RELEASE_SCREEN, false),
        saverSkipPrefetch = prefs.getBoolean(KEY_SAVER_SKIP_PREFETCH, true),
        autoUpdateCheck = prefs.getBoolean(KEY_AUTO_UPDATE, true),
        preReleases = prefs.getBoolean(KEY_PRE_RELEASES, false),
        lastUpdateCheckAt = prefs.getLong(KEY_UPDATE_CHECKED_AT, 0L),
        shizukuUpdates = prefs.getBoolean(KEY_SHIZUKU_UPDATES, false),
        skippedUpdateVersion = prefs.trimmed(KEY_UPDATE_SKIPPED),

        developerMode = prefs.getBoolean(KEY_DEVELOPER_MODE, false),
        spotifyBrowserToken = prefs.getBoolean(KEY_SPOTIFY_BROWSER_TOKEN, false),
        cacheServerUrl = prefs.trimmed(KEY_CACHE_SERVER_URL),
        cacheServerKey = secrets.trimmed(KEY_CACHE_SERVER_KEY),
        cacheServerMode = prefs.enum(KEY_CACHE_SERVER_MODE, CacheServerMode.PARALLEL),
        spotifyWebToken = secrets.trimmed(KEY_SP_WEB_TOKEN),
        artworkSource = prefs.enum(KEY_ARTWORK_SOURCE, ArtworkSource.PLAYER),
        cacheServerExtras = prefs.getBoolean(KEY_CACHE_SERVER_EXTRAS, false),
        cacheServerExtrasMode = prefs.enum(KEY_CACHE_SERVER_EXTRAS_MODE, ExtrasServerMode.FALLBACK),
    )

    /**
     * Reads the source, migrating the single boolean this used to be.
     *
     * That switch only ever enabled the machine translator, so someone who had turned it
     * on wanted [TranslationSource.DEVICE]. Someone who had left it off was declining a
     * 30 MB download, not declining the free human translations that came with their
     * lyrics — there was no way to ask for those separately — so they land on
     * [TranslationSource.PROVIDER] along with everybody new.
     */
    private fun SharedPreferences.translationSource(): TranslationSource {
        getString(KEY_TRANSLATE_SOURCE, null)?.let { stored ->
            runCatching { return enumValueOf<TranslationSource>(stored) }
        }
        return if (getBoolean(KEY_TRANSLATE_LEGACY, false)) {
            TranslationSource.DEVICE
        } else {
            TranslationSource.PROVIDER
        }
    }

    private inline fun <reified T : Enum<T>> SharedPreferences.enum(key: String, fallback: T): T {
        val name = getString(key, null) ?: return fallback
        return runCatching { enumValueOf<T>(name) }.getOrDefault(fallback)
    }

    private fun SharedPreferences.trimmed(key: String): String? =
        getString(key, null)?.trim()?.takeIf { it.isNotEmpty() }

    /**
     * Read the files again and publish what they say.
     *
     * `update` rather than an assignment, because the daily copy records itself from a background
     * thread: a read made just before the user changed something must not land on top of it. This
     * reads again when another change got there first.
     */
    private fun publish() = _settings.update { read() }

    /** Offsets kept one to a line, name first. A line that does not read, or is out of range, is ignored. */
    private fun offsetsIn(key: String): Map<String, Int> =
        prefs.getStringSet(key, null).orEmpty().mapNotNull { entry ->
            val split = entry.lastIndexOf(READING_SEPARATOR)
            if (split <= 0 || split == entry.lastIndex) return@mapNotNull null
            entry.substring(split + 1).toIntOrNull()
                ?.takeIf { it in SYNC_OFFSET_RANGE }
                ?.let { entry.substring(0, split) to it }
        }.toMap()

    private fun offsetEntries(offsets: Map<String, Int>): Set<String> =
        offsets.map { (name, ms) -> "$name$READING_SEPARATOR$ms" }.toSet()

    private inline fun edit(block: SharedPreferences.Editor.() -> Unit) {
        prefs.edit().apply(block).apply()
        publish()
    }

    // ---- look ---------------------------------------------------------------

    fun setFontScale(value: Float) = edit { putFloat(KEY_FONT_SCALE, value.coerceIn(0.6f, 1.8f)) }

    fun setFont(font: LyricsFont) = edit { putString(KEY_FONT, font.name) }

    fun setLineBlur(value: Boolean) = edit { putBoolean(KEY_LINE_BLUR, value) }

    fun setSimpleMode(value: Boolean) = edit { putBoolean(KEY_SIMPLE_MODE, value) }

    fun setMinimalMode(value: Boolean) = edit { putBoolean(KEY_MINIMAL_MODE, value) }

    fun setCompactMode(value: Boolean) = edit { putBoolean(KEY_COMPACT_MODE, value) }

    fun setLineTapHighlight(value: Boolean) = edit { putBoolean(KEY_LINE_TAP_HIGHLIGHT, value) }

    fun setDuetLinePadding(value: Boolean) = edit { putBoolean(KEY_DUET_PADDING, value) }

    fun setBackgroundStyle(style: BackgroundStyle) = edit { putString(KEY_BACKGROUND, style.name) }

    fun setBackgroundBlur(px: Int) = edit { putInt(KEY_BACKGROUND_BLUR, px.coerceIn(0, 67)) }

    fun setCanvasMode(mode: CanvasMode) = edit { putString(KEY_CANVAS, mode.name) }

    fun setDataSaverStillCanvas(value: Boolean) = edit { putBoolean(KEY_DATA_SAVER_STILL_CANVAS, value) }

    fun setControlsPosition(position: ControlsPosition) =
        edit { putString(KEY_CONTROLS_POSITION, position.name) }

    fun setShowVolumeSlider(value: Boolean) = edit { putBoolean(KEY_VOLUME_SLIDER, value) }

    fun setUseSpotifyExtras(value: Boolean) = edit { putBoolean(KEY_SPOTIFY_EXTRAS, value) }

    fun setLyricsStyle(style: LyricsStyle) = edit { putString(KEY_LYRICS_STYLE, style.name) }

    fun setTextAnimationStyle(style: TextAnimationStyle) =
        edit { putString(KEY_TEXT_ANIMATION, style.name) }

    fun setViewMode(mode: ViewMode) = edit { putString(KEY_VIEW_MODE, mode.name) }

    fun setMediaPanelSide(side: MediaPanelSide) = edit { putString(KEY_PANEL_SIDE, side.name) }

    /** The swap button in Cinema view. */
    fun toggleMediaPanelSide() = setMediaPanelSide(
        if (current.mediaPanelSide == MediaPanelSide.START) MediaPanelSide.END
        else MediaPanelSide.START,
    )

    fun toggleViewMode() = setViewMode(
        if (current.viewMode == ViewMode.LYRICS) ViewMode.CINEMA else ViewMode.LYRICS,
    )

    fun setKeepScreenOn(value: Boolean) = edit { putBoolean(KEY_KEEP_SCREEN_ON, value) }

    fun setCarSimpleScreen(value: Boolean) = edit { putBoolean(KEY_CAR_SIMPLE, value) }

    fun setShowCredits(value: Boolean) = edit { putBoolean(KEY_SHOW_CREDITS, value) }

    fun setWelcomeSeen(value: Boolean) = edit { putBoolean(KEY_WELCOME_SEEN, value) }

    /** [Settings.lyricsLimitBytes]. Zero is "keep everything", which the sheet offers as No limit. */
    fun setLyricsLimitBytes(bytes: Long) = edit { putLong(KEY_LYRICS_LIMIT, bytes.coerceAtLeast(0L)) }

    /** Null switches the daily copy off; the tree URI must already be held with lasting access. */
    fun setBackupFolder(treeUri: String?) = editDevice {
        val chosen = treeUri?.takeIf { it.isNotBlank() }
        if (chosen == device.getString(KEY_BACKUP_FOLDER, null)) return@editDevice
        if (chosen == null) remove(KEY_BACKUP_FOLDER) else putString(KEY_BACKUP_FOLDER, chosen)
        // All of it was about the old folder: leave to write tokens in the open there, and when a
        // copy was last written there, which would have the new one wait a day for its first.
        remove(KEY_BACKUP_PLAIN_FOLDER)
        remove(KEY_BACKUP_AT)
        remove(KEY_BACKUP_FAILURE)
        Unit
    }

    fun setBackupKeep(copies: Int) = edit { putInt(KEY_BACKUP_KEEP, copies.coerceIn(1, 30)) }

    /** Switching them off takes back the leave to write them plainly, too: on again starts protected. */
    fun setBackupTokens(value: Boolean) {
        editDevice {
            putBoolean(KEY_BACKUP_TOKENS, value)
            if (!value) remove(KEY_BACKUP_PLAIN_FOLDER)
        }
    }

    /**
     * Say whether the tokens may go in plainly, for the folder in use now.
     *
     * Recorded against that folder, so it cannot be inherited by the next one.
     */
    fun setBackupTokensPlain(value: Boolean) = editDevice {
        val folder = device.getString(KEY_BACKUP_FOLDER, null)
        if (value && folder != null) {
            putString(KEY_BACKUP_PLAIN_FOLDER, folder)
        } else {
            remove(KEY_BACKUP_PLAIN_FOLDER)
        }
    }

    fun setBackupLyrics(value: Boolean) = edit { putBoolean(KEY_BACKUP_LYRICS, value) }

    /**
     * The copies this install finished writing to the folder in use, by id, oldest first.
     *
     * Kept for every folder there has been, so one gone back to still has its old copies counted.
     */
    val finishedBackups: List<String>
        get() = device.getString(KEY_BACKUP_FOLDER, null)?.let { folder ->
            finished().filter { it.first == folder }.map { it.second }
        }.orEmpty()

    private fun finished(): List<Pair<String, String>> =
        device.getString(KEY_BACKUP_FILES, null).orEmpty().lines().mapNotNull { line ->
            line.split('\t').takeIf { it.size == 2 }?.let { it[0] to it[1] }
        }

    fun keepFinishedBackups(folder: String, ids: List<String>) = editDeviceFor(folder) {
        val others = finished().filter { it.first != folder }
        putString(KEY_BACKUP_FILES, (others + ids.map { folder to it }).joinToString("\n") { "${it.first}\t${it.second}" })
    }

    /**
     * Turn an unfinished file into a backup. False, and nothing recorded, when [folder] is no
     * longer the one in use or the record did not reach the disk.
     */
    fun finishBackup(folder: String, id: String, atMs: Long): Boolean = synchronized(device) {
        val files = device.getString(KEY_BACKUP_FILES, null)
        val unfinished = device.getString(KEY_BACKUP_UNFINISHED, null)
        val at = device.getLong(KEY_BACKUP_AT, 0L)
        val failure = device.getString(KEY_BACKUP_FAILURE, null)
        if (device.getString(KEY_BACKUP_FOLDER, null) != folder) return@synchronized false
        val saved = editDevice {
            putString(KEY_BACKUP_FILES, listOfNotNull(files?.ifEmpty { null }, "$folder\t$id").joinToString("\n"))
            putString(KEY_BACKUP_UNFINISHED, encode(unfinishedBackups.filter { it.id != id }))
            putLong(KEY_BACKUP_AT, atMs)
            remove(KEY_BACKUP_FAILURE)
        }
        // A failed commit still changes the copy in memory, which would then disagree with the disk.
        if (!saved) {
            editDevice {
                putString(KEY_BACKUP_FILES, files)
                putString(KEY_BACKUP_UNFINISHED, unfinished)
                putLong(KEY_BACKUP_AT, at)
                putString(KEY_BACKUP_FAILURE, failure)
            }
        }
        saved
    }

    /** Files begun in any folder and never finished. Outlives a change of folder, unlike the rest. */
    internal val unfinishedBackups: List<AutoBackup.Unfinished>
        get() = device.getString(KEY_BACKUP_UNFINISHED, null).orEmpty().lines().mapNotNull { line ->
            val parts = line.split('\t')
            if (parts.size != 4) null else AutoBackup.Unfinished(parts[0], parts[1], parts[2], parts[3] == "stuck")
        }

    private fun encode(files: List<AutoBackup.Unfinished>): String =
        files.joinToString("\n") { "${it.folder}\t${it.id}\t${it.name}\t${if (it.stuck) "stuck" else ""}" }

    /** False when it did not reach the disk. */
    internal fun noteUnfinishedBackup(file: AutoBackup.Unfinished): Boolean = editDevice {
        putString(KEY_BACKUP_UNFINISHED, encode(unfinishedBackups.filter { it.id != file.id } + file))
    }

    internal fun forgetUnfinishedBackup(id: String) = editDevice {
        putString(KEY_BACKUP_UNFINISHED, encode(unfinishedBackups.filter { it.id != id }))
    }

    /** Stop trying to delete what would not go: for when the user has seen to it. */
    fun forgetBackupLeftovers() = editDevice {
        putString(KEY_BACKUP_UNFINISHED, encode(unfinishedBackups.filterNot { it.stuck }))
    }

    /** Record why [folder] could not be written to, unless another has been chosen since. */
    fun noteBackupFailure(folder: String, reason: String): Boolean =
        editDeviceFor(folder) { putString(KEY_BACKUP_FAILURE, reason) }

    /**
     * Under one lock, so a folder chosen as a copy finishes does not inherit the old one's record.
     *
     * Committed rather than applied: older copies are deleted on the strength of what is written
     * here, so it has to be on the disk first. Answers whether it is.
     */
    private inline fun editDevice(block: SharedPreferences.Editor.() -> Unit): Boolean = synchronized(device) {
        val saved = device.edit().apply(block).commit()
        publish()
        saved
    }

    private inline fun editDeviceFor(folder: String, block: SharedPreferences.Editor.() -> Unit): Boolean =
        synchronized(device) { device.getString(KEY_BACKUP_FOLDER, null) == folder && editDevice(block) }

    // ---- the passphrase the daily copy uses --------------------------------

    private val vault = backupCrypto
        ?.let { PassphraseVault(secrets, it) }
        ?: PassphraseVault(secrets)

    /** Keep [passphrase] so an unattended backup can encrypt the tokens. */
    fun rememberBackupPassphrase(passphrase: String): Boolean = vault.remember(passphrase)

    fun forgetBackupPassphrase() = vault.forget()

    val backupPassphraseRemembered: Boolean get() = vault.isRemembered

    /** The kept passphrase, for the backup that runs on its own. Null when there is none. */
    fun rememberedBackupPassphrase(): String? = vault.remembered()

    // ---- timing -------------------------------------------------------------

    /** For what the music is heard through now. */
    fun setSyncOffset(ms: Int) = edit {
        val wanted = ms.coerceIn(SYNC_OFFSET_RANGE)
        when (val output = audioOutput) {
            null -> putInt(KEY_SYNC_OFFSET, wanted)
            // Zero is kept, as for a car.
            else -> putStringSet(KEY_OUTPUT_OFFSETS, offsetEntries(offsetsIn(KEY_OUTPUT_OFFSETS) + (output to wanted)))
        }
    }

    /** What the music is heard through now. Not written down: the next run asks again. */
    @Volatile
    private var audioOutput: String? = null

    fun setAudioOutput(name: String) {
        if (name == audioOutput) return
        audioOutput = name
        publish()
    }

    fun setBarButton(button: BarButton, shown: Boolean) = edit {
        val next = if (shown) current.barButtons + button else current.barButtons - button
        putStringSet(KEY_BAR_BUTTONS, next.mapTo(LinkedHashSet()) { it.name })
    }

    fun setShowUpNext(value: Boolean) = edit { putBoolean(KEY_UP_NEXT, value) }

    /** For the car last connected, or for all that do not say which they are when that one did not. */
    fun setCarSyncOffset(ms: Int) = edit {
        val wanted = ms.coerceIn(SYNC_OFFSET_RANGE)
        when (val car = current.carName) {
            null -> putInt(KEY_CAR_SYNC_OFFSET, wanted)
            // Zero is kept: this car may be in step where the shared offset is not.
            else -> putStringSet(KEY_CAR_OFFSETS, offsetEntries(offsetsIn(KEY_CAR_OFFSETS) + (car to wanted)))
        }
    }

    /** Which car is connected, or null for one that will not say. */
    fun setCarName(name: String?) = edit { putString(KEY_CAR_NAME, name?.trim()?.takeIf { it.isNotEmpty() }) }

    fun setCarTextScale(value: Float) = edit { putFloat(KEY_CAR_TEXT_SCALE, value.coerceIn(CAR_TEXT_SCALE_RANGE)) }

    fun setTapLineToSeek(value: Boolean) = edit { putBoolean(KEY_TAP_TO_SEEK, value) }

    fun setAutoScrollResumeMs(ms: Int) = edit { putInt(KEY_SCROLL_RESUME, ms.coerceIn(300, 10_000)) }

    fun setFreeRead(value: Boolean) = edit { putBoolean(KEY_FREE_READ, value) }

    // ---- language -----------------------------------------------------------

    fun setShowRomanization(value: Boolean) = edit { putBoolean(KEY_ROMANIZE, value) }

    fun setShowOriginalUnderRomanization(value: Boolean) =
        edit { putBoolean(KEY_SHOW_ORIGINAL, value) }

    fun setStripDiacritics(value: Boolean) = edit { putBoolean(KEY_STRIP_DIACRITICS, value) }

    fun setFurigana(mode: FuriganaMode) = edit { putString(KEY_FURIGANA, mode.name) }

    fun setHokkienSpelling(spelling: HokkienSpelling) = edit { putString(KEY_HOKKIEN_SPELLING, spelling.name) }

    fun setCantoneseSpelling(spelling: CantoneseSpelling) = edit { putString(KEY_CANTONESE_SPELLING, spelling.name) }

    fun setDetectHokkien(value: Boolean) = edit { putBoolean(KEY_DETECT_HOKKIEN, value) }

    /**
     * Change what has been said about songs' readings. [replaces] is a track key whose choices from
     * before [Settings.corrections] existed this one stands in for.
     */
    @Synchronized
    fun correct(replaces: String? = null, change: (Corrections) -> Corrections) = edit {
        putString(KEY_CORRECTIONS, change(current.corrections).toJson())
        if (replaces != null) {
            val kept = prefs.getStringSet(KEY_CHINESE_READINGS, null).orEmpty()
                .filterNot { it.substringBeforeLast(READING_SEPARATOR) == replaces }
            putStringSet(KEY_CHINESE_READINGS, kept.toSet())
        }
    }

    /** Parsed once per change: every other setting reads this too when it changes. */
    private var parsedCorrections: Pair<String, Corrections>? = null

    private fun corrections(): Corrections {
        val text = prefs.getString(KEY_CORRECTIONS, null) ?: return Corrections()
        parsedCorrections?.let { (from, parsed) -> if (from == text) return parsed }
        return (Corrections.fromJson(text) ?: Corrections()).also { parsedCorrections = text to it }
    }

    /** Shift the track under [key] by [ms] on top of the phone's own offset; 0 forgets it. */
    fun setTrackOffset(key: String, ms: Int) = edit {
        val next = current.trackOffsets.toMutableMap()
        val wanted = ms.coerceIn(SYNC_OFFSET_RANGE)
        if (wanted == 0) next.remove(key) else next[key] = wanted
        putStringSet(KEY_TRACK_OFFSETS, offsetEntries(next))
    }

    /** Show [providerId]'s lyrics for the track under [key]; null lets the ranking decide again. */
    fun setSourceChoice(key: String, providerId: String?) = edit {
        val next = current.sourceChoices.toMutableMap()
        if (providerId == null) next.remove(key) else next[key] = providerId
        putStringSet(KEY_SOURCE_CHOICES, next.map { (k, v) -> "$k$READING_SEPARATOR$v" }.toSet())
    }

    fun setPrefetchNextTrack(value: Boolean) = edit { putBoolean(KEY_PREFETCH_NEXT, value) }
    fun setPrefetchQueue(value: Boolean) = edit { putBoolean(KEY_PREFETCH_QUEUE, value) }
    fun setIdentifyTracks(value: Boolean) = edit { putBoolean(KEY_IDENTIFY_TRACKS, value) }

    fun setTranslationSource(value: TranslationSource) = edit {
        putString(KEY_TRANSLATE_SOURCE, value.name)
        // Remember which of the two the user actually wanted, so the toggle over the
        // lyrics can put it back without a third state on screen.
        if (value != TranslationSource.OFF) putString(KEY_TRANSLATE_LAST, value.name)
    }

    /**
     * What the chip over the lyrics does: off, or back to whichever source was last in use.
     *
     * @param providerHasTranslation whether the track on screen actually arrived with one.
     *   When it did not — LRCLIB supplies none at all, and most Western tracks have none
     *   anywhere — choosing "from the source" would turn the button into a no-op, so it
     *   falls through to the on-device translator instead. Pressing a button labelled
     *   translate should translate.
     *
     * @return the source now in use, so the caller can say what happened.
     */
    fun toggleTranslation(providerHasTranslation: Boolean): TranslationSource {
        if (current.translationSource != TranslationSource.OFF) {
            setTranslationSource(TranslationSource.OFF)
            return TranslationSource.OFF
        }

        val last = prefs.getString(KEY_TRANSLATE_LAST, null)
            ?.let { name -> runCatching { enumValueOf<TranslationSource>(name) }.getOrNull() }
            ?.takeIf { it != TranslationSource.OFF }

        val next = when {
            last == TranslationSource.DEVICE -> TranslationSource.DEVICE
            providerHasTranslation -> TranslationSource.PROVIDER
            else -> TranslationSource.DEVICE
        }
        setTranslationSource(next)
        return next
    }

    fun setTranslationTarget(tag: String) = edit { putString(KEY_TRANSLATE_TARGET, tag) }

    fun setTranslationWifiOnly(value: Boolean) = edit { putBoolean(KEY_TRANSLATE_WIFI, value) }

    // ---- popup --------------------------------------------------------------

    fun setPopupLyricsEnabled(value: Boolean) = edit { putBoolean(KEY_POPUP_ENABLED, value) }

    fun setPopupAutoEnter(value: Boolean) = edit { putBoolean(KEY_POPUP_AUTO, value) }

    fun setPopupShape(shape: PopupShape) = edit { putString(KEY_POPUP_SHAPE, shape.name) }

    fun setPopupShowArtwork(value: Boolean) = edit { putBoolean(KEY_POPUP_ARTWORK, value) }

    fun setPopupStillBackground(value: Boolean) = edit {
        putBoolean(KEY_POPUP_STILL_BACKGROUND, value)
    }

    // ---- providers ----------------------------------------------------------

    fun setProviderEnabled(id: String, enabled: Boolean) = edit {
        val next = current.enabledProviders.toMutableSet()
        if (enabled) next += id else next -= id
        putStringSet(KEY_PROVIDERS_ON, next)
    }

    fun setProviderOrder(order: List<String>) = edit {
        putString(KEY_PROVIDER_ORDER, order.joinToString(","))
    }

    // ---- which players to follow --------------------------------------------

    fun setPlayerIgnored(packageName: String, ignored: Boolean) = edit {
        val next = current.ignoredPlayers.toMutableSet()
        if (ignored) next += packageName else next -= packageName
        putStringSet(KEY_PLAYERS_IGNORED, next)
    }

    /**
     * Records that a player exists, so Settings can offer it.
     *
     * Called from the session watcher, which means every session change — so it writes only when
     * something is actually new. A preference commit per media event would be a write on every pause.
     */
    fun notePlayerSeen(packageName: String, label: String) {
        if (packageName.isBlank()) return
        if (current.seenPlayers[packageName] == label) return
        edit {
            val next = current.seenPlayers.toMutableMap()
            next[packageName] = label
            putStringSet(KEY_PLAYERS_SEEN, next.map { (pkg, name) -> "$pkg\u0000$name" }.toSet())
        }
    }

    /** Forgets the list, for when it has filled up with players long since uninstalled. */
    fun forgetSeenPlayers() = edit { remove(KEY_PLAYERS_SEEN) }

    // ---- credentials --------------------------------------------------------

    /** Like [edit], but writing to the file backup is told to skip. */
    private inline fun editSecrets(block: SharedPreferences.Editor.() -> Unit) {
        secrets.edit().apply(block).apply()
        publish()
    }

    fun updateSpDcCookie(value: String?) = editSecrets {
        putString(KEY_SP_DC, value?.trim())
        // A new cookie invalidates whatever token the old one minted.
        remove(KEY_SP_TOKEN)
        remove(KEY_SP_TOKEN_EXPIRY)
    }

    fun updateLrcLibBaseUrl(value: String?) = edit {
        putString(KEY_LRCLIB_URL, value?.trim()?.trimEnd('/'))
    }

    fun updateNeteaseBaseUrl(value: String?) = edit {
        putString(KEY_NETEASE_URL, value?.trim()?.trimEnd('/'))
    }

    fun setScreensaverAfterMinutes(value: Int) = edit { putInt(KEY_SCREENSAVER_AFTER, value.coerceIn(0, 24 * 60)) }

    fun setBackgroundTimeoutMinutes(value: Int) = edit {
        putInt(KEY_BACKGROUND_TIMEOUT, value.coerceIn(0, 24 * 60))
    }

    fun setFollowBatterySaver(value: Boolean) = edit { putBoolean(KEY_FOLLOW_SAVER, value) }

    fun setSaverStillBackground(value: Boolean) = edit {
        putBoolean(KEY_SAVER_STILL_BACKGROUND, value)
    }

    fun setSaverStillCanvas(value: Boolean) = edit { putBoolean(KEY_SAVER_STILL_CANVAS, value) }

    fun setSaverFreezeLiving(value: Boolean) = edit {
        putBoolean(KEY_SAVER_FREEZE_LIVING, value)
    }

    fun setSaverReleaseScreen(value: Boolean) = edit {
        putBoolean(KEY_SAVER_RELEASE_SCREEN, value)
    }

    fun setSaverSkipPrefetch(value: Boolean) = edit {
        putBoolean(KEY_SAVER_SKIP_PREFETCH, value)
    }

    fun setPreReleases(value: Boolean) = edit { putBoolean(KEY_PRE_RELEASES, value) }

    fun setAutoUpdateCheck(value: Boolean) = edit { putBoolean(KEY_AUTO_UPDATE, value) }

    fun setShizukuUpdates(value: Boolean) = edit { putBoolean(KEY_SHIZUKU_UPDATES, value) }

    fun noteUpdateCheck(at: Long) = edit { putLong(KEY_UPDATE_CHECKED_AT, at) }

    fun skipUpdateVersion(version: String?) = edit { putString(KEY_UPDATE_SKIPPED, version) }

    fun setDeveloperMode(value: Boolean) = edit { putBoolean(KEY_DEVELOPER_MODE, value) }

    fun setSpotifyBrowserToken(value: Boolean) = edit {
        putBoolean(KEY_SPOTIFY_BROWSER_TOKEN, value)
    }

    fun updateCacheServerUrl(value: String?) = edit {
        putString(KEY_CACHE_SERVER_URL, value?.trim()?.trimEnd('/'))
    }

    /**
     * A bearer key, so it belongs with the other credentials rather than with the settings.
     *
     * It authenticates to a server that may itself be holding an Apple Music token, which
     * makes it exactly the sort of thing that must not travel in a backup.
     */
    fun updateCacheServerKey(value: String?) = editSecrets {
        putString(KEY_CACHE_SERVER_KEY, value?.trim())
    }

    fun updateSpotifyWebToken(value: String?) = editSecrets {
        putString(KEY_SP_WEB_TOKEN, value?.trim())
    }

    fun setCacheServerExtras(value: Boolean) = edit {
        putBoolean(KEY_CACHE_SERVER_EXTRAS, value)
    }

    fun setCacheServerExtrasMode(mode: ExtrasServerMode) = edit {
        putString(KEY_CACHE_SERVER_EXTRAS_MODE, mode.name)
    }

    fun setArtworkSource(value: ArtworkSource) = edit {
        putString(KEY_ARTWORK_SOURCE, value.name)
    }

    fun setCacheServerMode(value: CacheServerMode) = edit {
        putString(KEY_CACHE_SERVER_MODE, value.name)
    }

    fun updateAmllBaseUrl(value: String?) = edit {
        putString(KEY_AMLL_URL, value?.trim()?.trimEnd('/'))
    }

    fun updateNeteaseCookie(value: String?) =
        editSecrets { putString(KEY_NETEASE_COOKIE, value?.trim()) }

    fun updateAppleDeveloperToken(value: String?) =
        editSecrets { putString(KEY_APPLE_DEV_TOKEN, value?.trim()) }

    fun updateAppleMusicUserToken(value: String?) =
        editSecrets { putString(KEY_APPLE_USER_TOKEN, value?.trim()) }

    fun updateSpicyLyricsKey(value: String?) =
        editSecrets { putString(KEY_SPICY_KEY, bearerValue(value)) }

    fun updateAppleStorefront(value: String?) = edit {
        putString(KEY_APPLE_STOREFRONT, value?.trim()?.lowercase()?.takeIf { it.length == 2 })
    }

    // ---- ProviderCredentials ------------------------------------------------

    override val lrcLibBaseUrl: String get() = current.lrcLibBaseUrl
    override val neteaseBaseUrl: String get() = current.neteaseBaseUrl
    override val amllBaseUrl: String get() = current.amllBaseUrl

    // Null unless the developer options are on, so a URL left behind in preferences
    // cannot keep answering after the switch is turned off.
    override val spotifyWebToken: String?
        get() = current.spotifyWebToken?.takeIf { current.developerMode }

    override val cacheServerUrl: String?
        get() = current.cacheServerUrl?.takeIf { current.developerMode }

    override val spotifyBrowserTokenEnabled: Boolean
        get() = current.spotifyBrowserTokenActive

    override val cacheServerKey: String?
        get() = current.cacheServerKey?.takeIf { current.developerMode }
    override val neteaseCookie: String? get() = current.neteaseCookie
    override val appleDeveloperToken: String? get() = current.appleDeveloperToken
    override val appleMusicUserToken: String? get() = current.appleMusicUserToken
    override val appleStorefront: String get() = current.appleStorefront
    override val spicyLyricsKey: String? get() = current.spicyLyricsKey

    override var spDcCookie: String?
        get() = secrets.getString(KEY_SP_DC, null)
        set(value) = updateSpDcCookie(value)

    override var cachedSpotifyToken: String?
        get() = secrets.getString(KEY_SP_TOKEN, null)
        set(value) {
            secrets.edit().putString(KEY_SP_TOKEN, value).apply()
        }

    override var cachedSpotifyTokenExpiresAt: Long
        get() = secrets.getLong(KEY_SP_TOKEN_EXPIRY, 0L)
        set(value) {
            secrets.edit().putLong(KEY_SP_TOKEN_EXPIRY, value).apply()
        }

    // Internal rather than private so the migration tests can plant an old install's
    // preferences without guessing at the key names.
    internal companion object {
        /** Milliseconds either way; past five seconds the lyrics are for a different line. */
        val SYNC_OFFSET_RANGE = -5_000..5_000

        val CAR_TEXT_SCALE_RANGE = 0.8f..1.6f

        const val KEY_FONT_SCALE = "font_scale"
        const val KEY_FONT = "font"
        const val KEY_LINE_BLUR = "line_blur"
        const val KEY_SIMPLE_MODE = "simple_mode"
        const val KEY_MINIMAL_MODE = "minimal_mode"
        const val KEY_COMPACT_MODE = "compact_mode"
        const val KEY_LINE_TAP_HIGHLIGHT = "line_tap_highlight"
        const val KEY_DUET_PADDING = "duet_padding"
        const val KEY_BACKGROUND = "background_style"
        const val KEY_BACKGROUND_BLUR = "background_blur"
        const val KEY_CANVAS = "canvas_mode"
        const val KEY_DATA_SAVER_STILL_CANVAS = "data_saver_still_canvas"
        const val KEY_CONTROLS_POSITION = "controls_position"
        const val KEY_VOLUME_SLIDER = "volume_slider"
        const val KEY_SPOTIFY_EXTRAS = "spotify_extras"
        const val KEY_TEXT_ANIMATION = "text_animation_style"
        const val KEY_LYRICS_STYLE = "lyrics_style"
        const val KEY_VIEW_MODE = "view_mode"
        const val KEY_PANEL_SIDE = "media_panel_side"
        const val KEY_KEEP_SCREEN_ON = "keep_screen_on"
        const val KEY_CAR_SIMPLE = "car_simple_screen"
        const val KEY_SHOW_CREDITS = "show_credits"
        const val KEY_WELCOME_SEEN = "welcome_seen"
        const val KEY_LYRICS_LIMIT = "lyrics_limit_bytes"
        const val KEY_BACKUP_FOLDER = "backup_folder_uri"
        const val KEY_BACKUP_KEEP = "backup_keep"
        const val KEY_BACKUP_TOKENS = "backup_tokens"
        const val KEY_BACKUP_PLAIN_FOLDER = "backup_plain_folder"
        const val KEY_BACKUP_LYRICS = "backup_lyrics"
        const val KEY_BACKUP_AT = "backup_last_at"
        const val KEY_BACKUP_FAILURE = "backup_last_failure"
        const val KEY_BACKUP_FILES = "backup_files"
        const val KEY_BACKUP_UNFINISHED = "backup_unfinished"

        /**
         * Settings that belong to one install and must never travel in a backup. Kept out of
         * Android's own by the file they are in; this is what keeps them out of the app's.
         *
         * The folder is a document-tree URI this app was granted access to; another install has no
         * such grant, so a restored one is a destination that looks set and writes nothing. The
         * timestamp would tell a fresh install it had already backed up today. And the saved
         * passphrase is wrapped by this phone's keystore — on another phone it is bytes nothing can
         * open, which would replace a working copy with a useless one.
         */
        val LOCAL_ONLY_KEYS = setOf(
            KEY_BACKUP_FOLDER,
            // Consent to send live tokens somewhere daily, which no file may give on anyone's behalf.
            KEY_BACKUP_TOKENS,
            KEY_BACKUP_PLAIN_FOLDER,
            KEY_BACKUP_AT,
            KEY_BACKUP_FAILURE,
            KEY_BACKUP_FILES,
            KEY_BACKUP_UNFINISHED,
            "backup_passphrase",
            // Which car this phone was last in, not a choice.
            KEY_CAR_NAME,
        )

        private val OF_THIS_DEVICE = setOf(
            KEY_SCREENSAVER_AFTER,
            KEY_VIEW_MODE, KEY_CONTROLS_POSITION, KEY_FONT_SCALE, KEY_COMPACT_MODE,
            KEY_KEEP_SCREEN_ON, KEY_FREE_READ, KEY_SYNC_OFFSET, KEY_CAR_SYNC_OFFSET,
            KEY_CAR_OFFSETS, KEY_CAR_TEXT_SCALE, KEY_LYRICS_LIMIT, KEY_OUTPUT_OFFSETS, KEY_BAR_BUTTONS,
            KEY_PRE_RELEASES,
        )

        const val KEY_SYNC_OFFSET = "sync_offset_ms"
        const val KEY_CAR_SYNC_OFFSET = "car_sync_offset_ms"
        const val KEY_OUTPUT_OFFSETS = "output_offsets"
        const val KEY_BAR_BUTTONS = "bar_buttons"
        const val KEY_UP_NEXT = "up_next"
        const val KEY_CAR_NAME = "car_name"
        const val KEY_CAR_OFFSETS = "car_offsets"
        const val KEY_CAR_TEXT_SCALE = "car_text_scale"
        const val KEY_TAP_TO_SEEK = "tap_to_seek"
        const val KEY_SCROLL_RESUME = "scroll_resume_ms"
        const val KEY_FREE_READ = "free_read"

        const val KEY_ROMANIZE = "show_romanization"
        const val KEY_SHOW_ORIGINAL = "show_original_under_romanization"
        const val KEY_STRIP_DIACRITICS = "strip_diacritics"
        const val KEY_FURIGANA = "furigana"
        const val KEY_HOKKIEN_SPELLING = "hokkien_spelling"
        const val KEY_CANTONESE_SPELLING = "cantonese_spelling"
        const val KEY_DETECT_HOKKIEN = "detect_hokkien"
        const val KEY_CHINESE_READINGS = "chinese_readings"
        const val KEY_CORRECTIONS = "corrections"
        const val KEY_LIAO_TRACKS = "liao_tracks"
        const val KEY_TRACK_OFFSETS = "track_offsets"
        const val KEY_SOURCE_CHOICES = "source_choices"

        /**
         * Between a track key and its reading. Split at the last one, so a key may contain it too. Not
         * NUL: the preferences file is XML, which cannot hold one.
         */
        const val READING_SEPARATOR = '\t'
        /** The boolean this setting used to be. Read once, to migrate; never written. */
        const val KEY_TRANSLATE_LEGACY = "show_translation"
        const val KEY_TRANSLATE_SOURCE = "translation_source"
        const val KEY_TRANSLATE_LAST = "translation_source_last"
        const val KEY_TRANSLATE_TARGET = "translation_target"
        const val KEY_TRANSLATE_WIFI = "translation_wifi_only"

        const val KEY_POPUP_ENABLED = "popup_enabled"
        const val KEY_POPUP_AUTO = "popup_auto_enter"
        const val KEY_POPUP_SHAPE = "popup_shape"
        const val KEY_POPUP_ARTWORK = "popup_artwork"
        const val KEY_POPUP_STILL_BACKGROUND = "popup_still_background"

        const val KEY_PREFETCH_NEXT = "prefetch_next"
        const val KEY_PREFETCH_QUEUE = "prefetch_queue"
        const val KEY_IDENTIFY_TRACKS = "identify_tracks"
        const val KEY_PROVIDERS_ON = "providers_enabled"
        const val KEY_PROVIDERS_OFFERED = "providers_offered"
        const val KEY_PROVIDER_ORDER = "provider_order"
        const val KEY_PLAYERS_IGNORED = "players_ignored"
        const val KEY_PLAYERS_SEEN = "players_seen"

        /**
         * The file the credential keys live in. Named in `backup_rules.xml` and
         * `data_extraction_rules.xml`, which is the whole point of it existing.
         */
        const val SECRETS_FILE = "melisma-credentials"

        /** Excluded from Android's backup by name in both rules files, like [SECRETS_FILE]. */
        const val DEVICE_FILE = "melisma-device"

        /** What the same two files were called before the app was renamed. See adoptPreRenameFiles. */
        const val LEGACY_FILE = "better-lyrics"
        const val LEGACY_SECRETS_FILE = "better-lyrics-credentials"

        /** Everything that authenticates as the user. Nothing here may be backed up. */
        val SECRET_KEYS = listOf(
            "sp_dc", "sp_access_token", "sp_access_token_expiry",
            "netease_cookie", "apple_dev_token", "apple_user_token",
            "cache_server_key", "sp_web_token", "spicy_key",
        )

        const val KEY_SP_DC = "sp_dc"
        const val KEY_SP_TOKEN = "sp_access_token"
        const val KEY_SP_TOKEN_EXPIRY = "sp_access_token_expiry"
        /**
         * Credentials for a source the app no longer has. Deleted from both files on every start,
         * so a copy left by an earlier version does not outlive the integration it belonged to.
         */
        val RETIRED_SECRET_KEYS = listOf("mxm_token", "mxm_user_token")

        /** Set once the lyrics cache has been swept of that source's words; see MelismaApp. */
        const val KEY_MUSIXMATCH_PURGED = "musixmatch_purged"
        const val KEY_LRCLIB_URL = "lrclib_url"
        const val KEY_NETEASE_URL = "netease_url"
        const val KEY_AMLL_URL = "amll_url"
        const val KEY_SCREENSAVER_AFTER = "screensaver_after_minutes"
        const val KEY_BACKGROUND_TIMEOUT = "background_timeout_minutes"
        const val KEY_FOLLOW_SAVER = "follow_battery_saver"
        const val KEY_SAVER_STILL_BACKGROUND = "saver_still_background"
        const val KEY_SAVER_FREEZE_LIVING = "saver_freeze_living"
        const val KEY_SAVER_STILL_CANVAS = "saver_still_canvas"
        const val KEY_SAVER_RELEASE_SCREEN = "saver_release_screen"
        const val KEY_SAVER_SKIP_PREFETCH = "saver_skip_prefetch"
        const val KEY_AUTO_UPDATE = "auto_update_check"
        const val KEY_PRE_RELEASES = "pre_releases"
        const val KEY_SHIZUKU_UPDATES = "shizuku_updates"
        const val KEY_UPDATE_CHECKED_AT = "update_checked_at"
        const val KEY_UPDATE_SKIPPED = "update_skipped_version"
        const val KEY_DEVELOPER_MODE = "developer_mode"
        const val KEY_SPOTIFY_BROWSER_TOKEN = "spotify_browser_token"
        const val KEY_CACHE_SERVER_URL = "cache_server_url"
        const val KEY_CACHE_SERVER_KEY = "cache_server_key"
        const val KEY_CACHE_SERVER_MODE = "cache_server_mode"
        const val KEY_SP_WEB_TOKEN = "sp_web_token"
        const val KEY_ARTWORK_SOURCE = "artwork_source"
        const val KEY_CACHE_SERVER_EXTRAS = "cache_server_extras"
        const val KEY_CACHE_SERVER_EXTRAS_MODE = "cache_server_extras_mode"
        const val KEY_NETEASE_COOKIE = "netease_cookie"
        const val KEY_APPLE_DEV_TOKEN = "apple_dev_token"
        const val KEY_APPLE_USER_TOKEN = "apple_user_token"
        const val KEY_APPLE_STOREFRONT = "apple_storefront"
        const val KEY_SPICY_KEY = "spicy_key"
    }
}
