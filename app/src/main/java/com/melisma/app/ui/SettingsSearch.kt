package com.melisma.app.ui

import java.text.Normalizer

/**
 * One thing the settings search can find: a row, or a whole section.
 *
 * [title] is the row's title exactly as the sheet draws it, which is also how the sheet finds the
 * row to scroll to. [keywords] are the other words someone might type for it — "delay" and "lag"
 * for the sync offset — and are never shown.
 */
internal class SettingEntry(
    val section: String,
    val title: String,
    keywords: String = "",
    /** What has to be switched on before the row is drawn at all, for the result to say so. */
    val needs: String? = null,
    /** The row that opens the sheet this one is on, where there is one: it is the row to lead to. */
    val within: String? = null,
    /** The section itself rather than a row in it. */
    val isSection: Boolean = false,
) {
    val titleWords: List<String> = SettingsSearch.words(title)
    val keywordWords: List<String> = SettingsSearch.words(keywords)
}

/**
 * Finds settings by what they are called and by what people call them.
 *
 * The sheet has a hundred-odd rows under fifteen headings, and the name on a row is not always the
 * word that comes to mind: nobody looking for "delay" will think to open Timing for a sync offset.
 * So each row is listed here with its title and a handful of other words for it, and a query is
 * matched against both, by the start of a word and with one slip of the finger forgiven.
 *
 * Kept as a list beside the sheet rather than gathered from it, because a row inside a folded
 * section is not composed and so cannot announce itself. `SettingsSearchTest` reads the sheet's
 * source and fails when a row is missing from here or a title here is no longer a row.
 */
internal object SettingsSearch {

    // Ahead of the entries, which are split into words as they are built.
    private val marks = Regex("\\p{Mn}+")
    private val separators = Regex("[^\\p{L}\\p{N}]+")

    /** Section keys as the sheet uses them, with the heading each is drawn under. */
    val sections: Map<String, String> = linkedMapOf(
        "view" to "View",
        "popup" to "Popup lyrics",
        "car" to "Android Auto",
        "display" to "Lyrics display",
        "background" to "Background",
        "timing" to "Timing",
        "players" to "Players to follow",
        "language" to "Language",
        "sources" to "Where lyrics come from",
        "tokens" to "Tokens and endpoints",
        "track" to "This song",
        "dream" to "Screensaver",
        "battery" to "Battery",
        "storage" to "Storage and backup",
        "autobackup" to "Automatic backup",
        "about" to "About",
        "developer" to "Developer",
    )

    /** What the sheet opens on: a heading, what is under it, and which sections those are. */
    class Group(
        val title: String,
        val about: String,
        val sections: List<String>,
        /** Where some of the sections are left out. */
        val aboutOnTelevision: String = about,
    )

    val groups: List<Group> = listOf(
        Group("This song", "Source, timing and language", listOf("track")),
        Group("Look", "Text, background, layout and buttons", listOf("view", "display", "background")),
        Group("Language", "Romanization, translation, corrections", listOf("language")),
        Group("Playback", "Sync, which players to follow, battery", listOf("timing", "players", "battery"), "Sync, which players to follow"),
        Group("Screens", "Popup, car and screensaver", listOf("popup", "car", "dream"), "The lyrics as a screensaver"),
        Group("Lyrics sources", "Where lyrics come from, tokens", listOf("sources", "tokens")),
        Group("App", "Backup, updates, about, developer", listOf("storage", "autobackup", "about", "developer")),
    )

    fun groupOf(section: String): Group = groups.first { section in it.sections }

    private const val CINEMA = "Cinema layout"
    private const val POPUP = "Popup lyrics on"
    private const val ROMANIZATION = "Romanization on"
    private const val DEVICE_TRANSLATION = "Translation on this device"
    private const val SAVER = "Follow the system battery saver on"
    private const val BACK_UP = "Back up settings to a file"
    private const val LOOK_UP_EARLY = "Look up the next track early on"
    private const val DEVELOPER = "Developer options on"
    private const val SOURCE = "source provider order priority rank reorder drag enable disable"

    /** The build from the releases page, which is the only one that updates itself. */
    private const val SIDELOADED = "the build downloaded from GitHub"

    val entries: List<SettingEntry> = listOf(
        SettingEntry("view", "Overall look", "style theme preset flow bounce apple music spicy"),
        SettingEntry("view", "Layout", "cinema view mode album art beside lyrics landscape tablet"),
        SettingEntry("view", "Artwork side", "artwork on the cinema cover side left right top bottom position panel", needs = CINEMA),
        SettingEntry("view", "Controls position", "controls buttons play pause skip next previous top bottom position now playing bar"),
        SettingEntry("view", "Customize bar buttons", "buttons in the bar top bar toolbar customize menu icons hide shortcuts three dots more"),
        SettingEntry("view", "Show next song", "show what plays next up next queue upcoming song coming"),
        SettingEntry("view", "Volume slider", "sound loudness level louder quieter"),
        SettingEntry("view", "Find higher-quality covers", "look for bigger cover art artwork album image picture resolution quality hd sharp blurry"),
        SettingEntry("view", "Artist image and full-size cover", "artwork photo picture header extras spotify apple"),
        SettingEntry("view", "Compact mode", "small dense tight spacing split screen multi window"),

        SettingEntry("popup", "Popup lyrics", "floating window picture in picture pip overlay mini player bubble"),
        SettingEntry("popup", "Open automatically", "shrink automatically auto enter pip leave app home minimise minimize", needs = POPUP),
        SettingEntry("popup", "Shape", "window size landscape portrait square aspect ratio pip", needs = POPUP),
        SettingEntry("popup", "Show the cover", "show the cover in the window artwork album art pip cinema", needs = POPUP),

        SettingEntry("car", "Android Auto", "car head unit driving dashboard unknown sources vehicle", isSection = true),
        SettingEntry("car", "Copy the Android Auto report", "install record installer play sideload missing launcher car not showing"),
        SettingEntry("car", "Plain text in the car", "plain screen in the car simple static text two lines android auto driving"),

        SettingEntry("display", "Text size", "font size bigger smaller larger zoom scale"),
        SettingEntry("display", "Font", "typeface serif rounded lettering style"),
        SettingEntry("display", "Depth blur", "focus fuzzy out of focus lines effect"),
        SettingEntry("display", "Simple mode", "flat contrast plain reduce motion no emphasis animation"),
        SettingEntry("display", "Minimal mode", "shrink sung lines disappear clean"),
        SettingEntry("display", "Lyrics style", "flow bounce apple music karaoke sweep animation glow motion"),
        SettingEntry("display", "Text animation", "letter emphasis glow bounce karaoke effect motion", needs = "Lyrics style on Bounce"),
        SettingEntry("display", "Highlight on hold", "highlight the line you hold long press copy line tint box touch"),
        SettingEntry("display", "Duet indent", "two singers voices inset padding columns alignment right"),
        SettingEntry("display", "Show credits", "songwriters writers source attribution end of song"),

        SettingEntry("background", "Style", "background wallpaper animated living cover art black solid artist header colour color gradient"),
        SettingEntry("background", "Cover blur", "background blur amount strength sharp soft", needs = "a cover background"),
        SettingEntry("background", "Spotify Canvas", "video loop looping clip moving background"),
        SettingEntry("background", "Still image on Data Saver", "show its still on data saver canvas mobile data cellular metered", needs = "Spotify Canvas on"),

        SettingEntry("timing", "Sync offset", "delay late early lag ahead behind out of sync timing milliseconds bluetooth latency"),
        // After the phone's own, which is what somebody searching for a delay wants first.
        SettingEntry("car", "Car sync offset", "delay late early lag bluetooth speakers android auto driving timing"),
        SettingEntry("car", "Car text size", "font bigger larger smaller words android auto driving dashboard"),
        SettingEntry("timing", "Tap a line to play from it", "tap a line to jump there seek skip touch position rewind"),
        SettingEntry("timing", "Resume auto-scroll after", "take scrolling back after auto scroll resume follow manual scrolling seconds"),

        SettingEntry("players", "Players to follow", "apps ignore exclude youtube podcast video browser which player", isSection = true),
        SettingEntry("players", "Clear this list", "forget this list reset clear players apps", needs = "a player seen"),

        SettingEntry("language", "Romanization", "romaji pinyin latin letters transliteration pronunciation reading japanese korean chinese"),
        SettingEntry("language", "Drop tone marks", "diacritics accents tones numbers plain letters", needs = ROMANIZATION),
        SettingEntry("language", "Show original characters", "keep the characters original text kanji hanzi hangul under reading both", needs = ROMANIZATION),
        SettingEntry("language", "Recognise Hokkien and Cantonese", "taiwanese taigi detect auto mandarin dialect language", needs = ROMANIZATION),
        SettingEntry("language", "Spell Hokkien in", "tailo poj taiwanese taigi peh oe ji romanization", needs = ROMANIZATION),
        SettingEntry("language", "Download the Ministry of Education's dictionary", "hokkien taiwanese taigi moe sutian", needs = ROMANIZATION),
        SettingEntry("language", "Remove the Ministry of Education's dictionary", "hokkien taiwanese taigi moe delete", needs = "the dictionary downloaded"),
        SettingEntry("language", "Spell Cantonese in", "jyutping yale hong kong yue romanization", needs = ROMANIZATION),
        SettingEntry("language", "Export my corrections", "pronunciation reading pinyin wrong fix upload server file share"),
        SettingEntry("language", "Get the server's corrections", "pronunciation reading sync download cache server", needs = "a cache server"),
        SettingEntry("language", "Furigana", "ruby kana hiragana kanji reading japanese gloss"),
        SettingEntry("language", "Translation", "translate english meaning language on device from source"),
        SettingEntry("language", "Translate into", "translation target language english", needs = DEVICE_TRANSLATION),
        SettingEntry("language", "Download models on Wi-Fi only", "translation model mobile data wifi offline", needs = DEVICE_TRANSLATION),

        SettingEntry("sources", "Match the exact recording", "identify the recording isrc musicbrainz deezer exact match recording"),
        SettingEntry("sources", "Your own files", "local import lrc ttml file $SOURCE"),
        SettingEntry("sources", "Cache server", "self hosted server $SOURCE", needs = DEVELOPER),
        SettingEntry("sources", "Spicy Lyrics", "community syncs $SOURCE"),
        SettingEntry("sources", "Apple Music", "syllable official $SOURCE"),
        SettingEntry("sources", "lrc.red", "apple isrc $SOURCE"),
        SettingEntry("sources", "AMLL TTML Database", "community word timed $SOURCE"),
        SettingEntry("sources", "Spotify", "line timed $SOURCE"),
        SettingEntry("sources", "NetEase Cloud Music", "163 chinese japanese korean $SOURCE"),
        SettingEntry("sources", "LRCLIB", "community line timed $SOURCE"),
        SettingEntry("sources", "Look up the next track early", "prefetch preload queue next song ahead"),
        SettingEntry("sources", "Look up more of the queue", "prefetch preload next songs ahead early whole", needs = LOOK_UP_EARLY),

        SettingEntry("tokens", "Spotify sp_dc cookie", "token login account canvas artist image"),
        SettingEntry("tokens", "Apple Music developer token", "key jwt bearer"),
        SettingEntry("tokens", "Apple Music user token", "key media user"),
        SettingEntry("tokens", "Apple Music storefront", "country region store"),
        SettingEntry("tokens", "Spicy Lyrics client key", "api token sl_pk"),
        SettingEntry("tokens", "Get a Spicy Lyrics key", "catalog api token sign up"),
        SettingEntry("tokens", "AMLL TTML instance", "url endpoint mirror server address"),
        SettingEntry("tokens", "LRCLIB instance", "url endpoint mirror server address"),
        SettingEntry("tokens", "NetEase instance", "url endpoint mirror server address 163"),
        SettingEntry("tokens", "NetEase cookie", "token login account 163"),

        SettingEntry("dream", "Start screensaver", "start the screensaver now screen saver burn in burnin oled dim ambient"),
        SettingEntry("dream", "Start automatically after", "start it when the app is left alone screensaver burn in burnin oled idle timeout automatic minutes"),
        SettingEntry("dream", "Use as system screensaver", "choose the screensaver screen saver daydream dream ambient idle clock tv"),
        SettingEntry("track", "Copy all the lyrics", "clipboard text share export"),
        SettingEntry("track", "Remove the imported lyrics", "forget the imported lyrics file remove delete local lrc ttml", needs = "an imported file for this track"),
        SettingEntry("track", "Look this track up again", "refresh reload retry refetch wrong lyrics cache"),
        SettingEntry("track", "Lyrics from", "choose pick source provider this song wrong lyrics", needs = "no imported file for this track"),
        SettingEntry("track", "Offset for this song", "delay late early lag sync timing this track live remaster out of step", needs = "a song playing"),
        SettingEntry("track", "Read this song as", "cantonese hokkien mandarin language chinese wrong pinyin jyutping", needs = "a Chinese song playing"),
        SettingEntry("track", "Sing 了 as liǎo", "le particle mandarin pinyin", needs = "a Mandarin song with 了 playing"),

        SettingEntry("battery", "Keep the screen on while playing", "awake wake lock sleep timeout dim display"),
        SettingEntry("battery", "Still background in the floating window", "hold the background still in the floating window popup pip living animation power"),
        SettingEntry("battery", "Stop in the background after", "stop watching after idle timeout stand down background minutes stop listening power"),
        SettingEntry("battery", "Follow the system battery saver", "power saving low power mode"),
        SettingEntry("battery", "Still background", "hold the background still animation drifting cover power saving", needs = SAVER),
        SettingEntry("battery", "Freeze the Living background", "freeze living on a frame background animation power saving", needs = SAVER),
        SettingEntry("battery", "Show Canvas as a still image", "show a canvas as its still spotify video power saving", needs = SAVER),
        SettingEntry("battery", "Let the screen time out", "sleep dim display awake power saving", needs = SAVER),
        SettingEntry("battery", "Don't look up the next track early", "skip the early nexttrack lookup prefetch preload power saving", needs = SAVER),

        SettingEntry("storage", "Keep lyrics for offline", "cache size limit megabytes disk space offline aeroplane airplane plane flight download keep"),
        SettingEntry("storage", "Clear saved lyrics", "clear the lyrics cache delete cached storage space reset wipe free"),
        SettingEntry("storage", "Include saved lyrics", "include the saved lyrics backup export offline cached songs reinstall new phone", within = BACK_UP),
        SettingEntry("storage", "Include tokens", "include your tokens backup export secrets encrypt", within = BACK_UP),
        SettingEntry("storage", "Passphrase", "password encrypt backup tokens", needs = "Include tokens on", within = BACK_UP),
        SettingEntry("storage", BACK_UP, "backup export save json"),
        SettingEntry("storage", "Protect with a passphrase", "protect them with a passphrase encrypt tokens plain clear warning", needs = "Include tokens on", within = BACK_UP),
        SettingEntry("autobackup", "Back up daily to a folder", "keep a daily copy in a folder automatic backup daily folder scheduled every day sync"),
        SettingEntry("autobackup", "Include lyrics in the daily backup", "include the saved lyrics in it automatic backup offline cached songs", needs = "a backup folder chosen"),
        SettingEntry("autobackup", "Include tokens in the daily backup", "include your tokens in it automatic backup secrets encrypt", needs = "a backup folder chosen"),
        SettingEntry("autobackup", "Protect the daily backup", "protect them with a saved passphrase keystore remember passphrase automatic tokens", needs = "tokens in the daily backup"),
        SettingEntry("autobackup", "Daily backup passphrase", "passphrase for the daily copy save password remember keystore automatic backup", needs = "tokens in the daily backup"),
        SettingEntry("autobackup", "I deleted it", "i have deleted it backup leftover file could not delete tokens", needs = "a backup file that could not be deleted"),
        SettingEntry("autobackup", "Backups to keep", "copies to keep how many backups rotate delete old automatic", needs = "a backup folder chosen"),
        SettingEntry("autobackup", "Back up now", "write one now backup immediately force automatic copy", needs = "a backup folder chosen"),
        SettingEntry("autobackup", "Turn off daily backup", "stop keeping copies turn off automatic backup folder", needs = "a backup folder chosen"),
        SettingEntry("autobackup", "Change the folder", "automatic backup where folder", needs = "a backup folder chosen"),
        SettingEntry("storage", "Send to a TV", "transfer television fire tv android qr code scan phone share wifi tokens settings"),
        SettingEntry("storage", "Receive from your phone", "transfer television qr code", needs = "a TV"),
        SettingEntry("storage", "Restore from a file", "import load backup settings"),

        SettingEntry("about", "Melisma on Google Play", "store listing update play", needs = "the Play build"),
        SettingEntry("about", "Offer beta versions", "prerelease pre-release early preview test version updates", needs = SIDELOADED),
        SettingEntry("about", "Check for updates automatically", "auto update new version release", needs = SIDELOADED),
        SettingEntry("about", "Check for updates", "update new version release upgrade", needs = SIDELOADED),
        SettingEntry("about", "Install updates through Shizuku", "silent install adb update", needs = "Shizuku installed"),
        SettingEntry("about", "Source code and releases", "github repository open source download"),
        SettingEntry("about", "Why the app last closed", "crash crashed log error quit vanished force stop bug"),
        SettingEntry("about", "Copy why it closed", "crash clipboard share", needs = "the report above open"),
        SettingEntry("about", "Report a problem", "bug issue feedback github"),
        SettingEntry("about", "Welcome guide", "read the welcome guide again onboarding intro tutorial setup help"),
        SettingEntry("about", "Credits and licences", "licenses attribution third party open source"),

        SettingEntry("developer", "Developer options", "debug advanced testing server"),
        SettingEntry("developer", "Spotify web access token", "bearer lyrics canvas", needs = DEVELOPER),
        SettingEntry("developer", "Renew the Spotify token automatically", "renew that token automatically spotify refresh webview sp_dc", needs = DEVELOPER),
        SettingEntry("developer", "Renew now", "spotify token refresh", needs = "automatic renewal on"),
        SettingEntry("developer", "Current Spotify token", "the token it fetched spotify access bearer copy", needs = "a token renewed automatically"),
        SettingEntry("developer", "Cache server URL", "self hosted server address endpoint", needs = DEVELOPER),
        SettingEntry("developer", "Cache server key", "self hosted server api token admin", needs = DEVELOPER),
        SettingEntry("developer", "How to use it", "cache server only alongside mode", needs = DEVELOPER),
        SettingEntry("developer", "Get artwork, tempo and Canvas from the server", "ask the server for artwork tempo and canvas cache server extras cover bpm", needs = DEVELOPER),
        SettingEntry("developer", "Artwork and Canvas source", "where the extras come from cache server spotify artwork canvas", needs = "server extras on"),
        SettingEntry("developer", "Test the sources", "probe diagnose check working provider", needs = DEVELOPER),
        SettingEntry("developer", "Test the server", "probe diagnose check cache server", needs = DEVELOPER),
        SettingEntry("developer", "What players publish", "media session metadata dump debug report", needs = DEVELOPER),
        SettingEntry("developer", "Copy the report", "media session clipboard share", needs = "a report made"),
    )

    private val sectionWords: Map<String, List<String>> = sections.mapValues { words(it.value) }

    /** Words that say nothing about which setting is meant. */
    private val filler = setOf(
        "the", "a", "an", "to", "of", "for", "in", "on", "off", "my", "i", "how", "do", "does", "can",
        "is", "it", "change", "set", "turn", "make", "enable", "disable", "where", "what", "and", "or",
        "with", "when",
    )

    /** Lower-case words of [text] with their accents removed: `liǎo` is `liao`, `Education's` one word. */
    fun words(text: String): List<String> =
        marks.replace(Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD), "")
            .replace("'", "").replace("’", "")
            .split(separators)
            .filter { it.isNotEmpty() }

    /**
     * The entries [query] could mean, best first.
     *
     * Every word of the query is looked for and an entry need not have them all, so "text size"
     * leads with Text size and still offers Text animation. A word that fits many entries counts
     * for less than one that fits few: in "lyrics are late" it is "late" that says what is wanted.
     */
    fun search(query: String, limit: Int = 12): List<SettingEntry> {
        val wanted = words(query).filterNot { it in filler }
        if (wanted.isEmpty()) return emptyList()

        val scores = DoubleArray(entries.size)
        for (word in wanted) {
            val strengths = IntArray(entries.size) { index ->
                val entry = entries[index]
                maxOf(
                    strength(word, entry.titleWords, exact = 6, prefix = 5),
                    strength(word, entry.keywordWords, exact = 4, prefix = 3),
                    strength(word, sectionWords.getValue(entry.section), exact = 2, prefix = 2),
                )
            }
            val fits = strengths.count { it > 0 }
            if (fits == 0) continue
            for (index in strengths.indices) scores[index] += strengths[index] / kotlin.math.sqrt(fits.toDouble())
        }
        return entries.indices
            .filter { scores[it] > 0 }
            .sortedWith(compareByDescending<Int> { scores[it] }.thenBy { it })
            .take(limit)
            .map { entries[it] }
    }

    /** How well [word] matches the best of [candidates]: whole, by its start, or one slip away. */
    private fun strength(word: String, candidates: List<String>, exact: Int, prefix: Int): Int {
        var best = 0
        for (candidate in candidates) {
            val here = when {
                candidate == word -> exact
                // A single letter is only ever the whole word: "a" must not find every setting.
                word.length >= 2 && candidate.startsWith(word) -> prefix
                // Not for a short word, where one letter out is as likely another word: "kana"
                // is not a slip for "kanji".
                word.length >= 5 && slip(word, candidate) -> 1
                else -> 0
            }
            if (here > best) best = here
        }
        return best
    }

    /** Whether [word] is one typing slip from the start of [candidate]: `ofset` for `offset`. */
    private fun slip(word: String, candidate: String): Boolean =
        (word.length - 1..word.length + 1).any { length ->
            length in 1..candidate.length && withinOneEdit(word, candidate.substring(0, length))
        }

    private fun withinOneEdit(a: String, b: String): Boolean {
        if (kotlin.math.abs(a.length - b.length) > 1) return false
        var i = 0
        while (i < a.length && i < b.length && a[i] == b[i]) i++
        // The rest must match after dropping, adding or swapping one letter here.
        return a.substring(minOf(i + 1, a.length)) == b.substring(minOf(i + 1, b.length)) ||
            a.substring(minOf(i + 1, a.length)) == b.substring(i) ||
            a.substring(i) == b.substring(minOf(i + 1, b.length))
    }
}
