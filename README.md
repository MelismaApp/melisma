<div align="center">

<img src="docs/branding/icon.png" width="104" alt="" />

# Melisma: word-by-word lyrics for Android

**Live karaoke lyrics for Spotify, YouTube Music, Apple Music, SoundCloud and any other player.**

Free, open source, and no account needed. [Try the lyrics in your browser](https://melismalyrics.github.io/).

[![Release](https://img.shields.io/github/v/release/MelismaApp/melisma?display_name=tag&color=6c5ce7)](https://github.com/MelismaApp/melisma/releases/latest)
[![Android 10+](https://img.shields.io/badge/Android-10%2B-3DDC84?logo=android&logoColor=white)](#install)
[![Licence AGPL-3.0](https://img.shields.io/badge/licence-AGPL--3.0-blue)](LICENSE)
[![CI](https://github.com/MelismaApp/melisma/actions/workflows/ci.yml/badge.svg)](https://github.com/MelismaApp/melisma/actions/workflows/ci.yml)

</div>

![Synced lyrics lighting up word by word as a song plays](docs/lyrics-in-motion.webp)

Keep the music app you already use. Melisma sees what is playing, finds the lyrics, and lights up each word as it is
sung, with the album art moving behind it.

## What it does

- 🎤 **Synced lyrics, word by word**, from several sources at once. Most need no account.
- 🈶 **Sing along in other languages**: romaji, pinyin, Jyutping, Tâi-lô, romanized Korean, Russian and Greek, and furigana over kanji.
- 🌍 **Translated lyrics**, made on your phone.
- 🎧 **In time with your headphones**: tap along to a song and the lyrics line themselves up.
- 🪟 **Floating lyrics** over other apps, or full screen beside the cover.
- 🚗 **Android Auto** lyrics, next to your map.
- 📺 **Fire TV and Android TV**, with a screensaver for screens that burn in.
- 📥 **Offline lyrics** for songs you have already played, and for the next four in the queue if you like.

<div align="center">

| Flow, on its calmer background | Chinese lyrics with pinyin | Floating lyrics |
|---|---|---|
| <img src="docs/flow.png" width="240" alt="Japanese lyrics with furigana in the Flow style" /> | <img src="docs/romanization.png" width="240" alt="Chinese lyrics with pinyin above each character" /> | <img src="docs/popup-lyrics.png" width="240" alt="Floating lyrics in a small window over the Android home screen" /> |

</div>

An unofficial Android port of the [Spicy Lyrics](https://github.com/Spikerko/spicy-lyrics) extension for Spicetify. Not affiliated
with Spicy Lyrics, Spotify, Apple or any other service named here.

## Install

For Android 10 or newer.

1. **Download the APK** from the [latest release](https://github.com/MelismaApp/melisma/releases/latest)
   and open it. Android and Play Protect warn about any app from outside the Play Store: choose
   *Install anyway*.
2. **Open Melisma, tap *Open notification access*** and turn Melisma on. If the switch is greyed out, tap it
   anyway, then go to *Settings → Apps → Melisma → ⋮ → Allow restricted settings* and try again.
3. **Play something.** That is all.

**Or from Google Play**, as a tester: join
[the group](https://groups.google.com/g/melisma-test-users), accept the
[opt-in](https://play.google.com/apps/testing/com.melisma.app), and install from
[the listing](https://play.google.com/store/apps/details?id=com.melisma.app), all with the same Google
account. Choose this one for [Android Auto](docs/ANDROID-AUTO.md).

Stuck, or installing on a TV? [docs/INSTALL.md](docs/INSTALL.md) has every step.

## Using it

| | |
|---|---|
| **Tap a line** | Plays from it |
| **Hold a line** | Copies it |
| **Drag** | Scrolls freely; the lyrics take over again a moment after you let go |
| **Tap the song's title** | Shows what plays next; tap a song to play it |
| **⋯** | Everything else: search the song, read freely, copy several lines, correct a reading |

### Lyrics early or late?

**Press ⋯ → Sync by tapping, and tap each time you hear a line start.** Three taps line the lyrics up. Do it
once for each pair of headphones or speaker; Bluetooth nearly always needs it.

You can also set it by hand under *Settings → Playback → Timing → Sync offset*, or for one song under *Settings → This song*.

### Make it yours

- *Settings → Look → View → Overall look* switches between **Bounce** and **Flow**.
- **⋯ → Customize bar buttons** chooses what sits over the lyrics.
- The **?** at the top of the settings explains each one.

[docs/USING.md](docs/USING.md) goes through every feature.

## Everything it does

<details>
<summary>The full list</summary>

**Lyrics**

- Each syllable fills as it is sung, and a note held for over a second moves letter by letter.
- Two styles: **Bounce**, where words swell and glow, and **Flow**, where one light runs along the line at the pace
  of the singing.
- **Search** a song's words as written, romanized or translated, and go to the line.
- **Sync by tapping**, with an offset for each pair of headphones, each song and each car.
- **Copy** one line or several. **Read freely** without the page moving.

**Languages**

- **Romanization** for Japanese, Chinese, Korean, Cyrillic and Greek, syllable by syllable, also when a song
  switches language mid-line. [How each is read](docs/ROMANIZATION.md).
- Hokkien is read in Tâi-lô or POJ and Cantonese in Jyutping or Yale, recognised by the song's words or chosen by
  you. Korean follows the Revised Romanization, and Cyrillic is spelled the way lyric pages do.
- **Furigana** over kanji, from a real dictionary.
- **Correct a reading**: say which language a line is in or how a word is sung, for one line, one song or every song.
- **Translation** on the device with ML Kit, or the official one where there is one in your language.

**Screen**

- **Cinema** view, **popup lyrics**, and compact, minimal and simple modes.
- Backgrounds drawn from the album art and paced by the song, or Spotify's **Canvas** video where a song has one.
- A bar with the buttons you choose, and the rest in its menu.
- **Up next**, from players that share their queue.
- A **screensaver** for screens that burn in: the lyrics drift while music plays, and a clock takes over when it stops.

**Elsewhere**

- **[Android Auto](docs/ANDROID-AUTO.md)**: the same moving lyrics, laid out to sit beside a map, or two plain lines.
- **[Fire TV and Android TV](docs/INSTALL.md#on-a-tv)**, with the remote, from the APK only. Your phone sends over its settings
  and tokens when you take a picture of a code.

**Looking after itself**

- Follows any player, with nothing to connect.
- Stops drawing when the music is paused, and lets go of everything after ten minutes with nothing playing.
- **Backs up** your settings to a file or, once a day, to a folder. Saved lyrics and tokens go in only if you say so.

</details>

<details>
<summary>How the words are drawn</summary>

A port of Spicy Lyrics' renderer, down to its curves:

- A soft light sweeps through each syllable as it lifts, swells and glows. One held for over a second moves letter by letter.
- The other lines blur more the further they are from the one being sung.
- Gaps of three seconds or more become three dots that breathe in turn.
- Duet lines keep to the opposite edge, and backing vocals are smaller, under their lead.
- Songwriters and the lyrics source close the song.
- Backgrounds: Living, Living (classic), Auto, Flow, Cover art, Artist, Colour and Black, with Spotify Canvas over any of them.

</details>

## Where the lyrics come from

Every enabled source is asked at once. Word-by-word lyrics beat line-by-line ones, which beat lyrics with no
timing, and your order settles a tie. Change it by dragging in *Settings → Lyrics sources → Where lyrics come from*.

| Source | Timing | Needs |
|---|---|---|
| **Your own files** | up to word | `.lrc` / `.ttml` you import. Always wins. |
| **lrc.red** | **word** | **Nothing.** Apple Music's lyrics, romanizations and translations. |
| **Spicy Lyrics** | **word** | A free key from [the catalog](https://developers.spicylyrics.org/catalog/melisma). Hand-made community syncs, then Apple Music's and Spotify's lyrics. |
| **AMLL TTML Database** | **word** | **Nothing.** Timed by hand, public domain. |
| **NetEase Cloud Music** | **word** | **Nothing.** Best for Japanese, Korean and Chinese. |
| **LRCLIB** | line, sometimes **word** | **Nothing.** Open community database. |
| **Spotify** | line | An access token. |
| **Apple Music** | **word** | Two tokens and a subscription. Official romanizations and translations. |
| **Your own cache server** | any | [Setting one up](docs/CACHE-SERVER.md). |

The four that need nothing work as soon as you install Melisma. The rest are there for the songs those miss.

## Optional tokens

Skip this unless something is missing. Pasting your own credentials adds:

| | |
|---|---|
| **Spotify** | Its own lyrics, the artist's image, and the song's tempo (the full-size cover already comes free from the Spotify app) |
| **Apple Music** | Word-by-word lyrics with official romanizations and translations |
| **Spicy Lyrics** | Hand-made community syncs, with a free key |
| **NetEase** | Higher rate limits and regional catalogues |

They stay in the app's private storage and each is sent only to the service it belongs to. There is no Melisma account
and no server in between.

**[docs/TOKENS.md](docs/TOKENS.md) has the steps for each**, including how to have the Spotify token renewed
for you instead of replacing it every hour.

## Permissions

| Permission | Why | What leaves your phone |
|---|---|---|
| **Notification access** | The only way Android lets an app see what another is playing. Your notifications are never read. | Nothing |
| **Internet**, network state | Looking lyrics up, and sending your settings to a TV when you ask. | The song's title, artist, album and length, to the sources you have on, and to MusicBrainz and Deezer to identify it. *Match the exact recording*, under *Where lyrics come from*, turns those two off. |
| **Install packages** | Installing an update when you press Install. Only one signed with the release key installs. Not in the Play version. | Nothing |

Melisma has no analytics, no crash reporting and no account. Google's translation library sends Google some
diagnostics about itself. [docs/PRIVACY.md](docs/PRIVACY.md) has all of it.

**Saved lyrics** stay on the device, so a song you have played has its words with no connection. Past the limit you
set, the ones played least recently go first. A song is looked up afresh after 30 days, and Spicy Lyrics' words are
deleted after 28, as its terms require.

## FAQ

### Which music apps does it work with?

Any that shows its song in Android's media controls: Spotify, YouTube Music, Apple Music, SoundCloud, Tidal, Deezer, Amazon
Music, local music players and more. You do not need Spotify Premium, or Spotify at all.

### Why does it want notification access?

It is the only way Android lets one app see what another is playing. Melisma never reads your notifications,
and lets go of the access after ten minutes with nothing playing.

### Is it on Google Play or F-Droid?

On Google Play as a closed test that anyone can join, see [Install](#install). Not on F-Droid. The APK checks
GitHub for updates and offers to install them.

### Can I see lyrics on Android Auto?

Yes, with the same moving lyrics as the phone. Android Auto only lists apps installed from Google Play, so
use the Play test. The other ways are in [docs/ANDROID-AUTO.md](docs/ANDROID-AUTO.md).

### Can I see lyrics on Fire TV or Android TV?

Yes, on Fire TV and Android TV, for music playing on the TV itself. Fire TV needs one command from a computer:
[docs/INSTALL.md](docs/INSTALL.md#on-a-tv).

### What if a song has no lyrics, or the wrong ones?

Try *Settings → This song → Look this track up again*, or pick another source under *Lyrics from* on the same
page. You can also load your own `.lrc` or `.ttml` file from the ⋯ menu.

### How do I stop it looking up podcasts and videos?

Turn that app off under *Settings → Playback → Players to follow*.

### Can I move my settings to a new phone?

Yes: *Settings → App → Storage and backup*. Tokens go in only if you switch on **Include tokens**, and are encrypted
with a passphrase unless you turn that off. **Automatic backup**, on the same page, saves one a day.

### Why is the APK 34 MB?

Mostly the Japanese dictionary and the offline translation engine.

## Building it

```bash
./gradlew :app:assembleDebug      # debug APK
./gradlew :app:assembleRelease    # release APK (unsigned without a keystore)
./gradlew :app:testDebugUnitTest  # unit tests
```

Needs the Android SDK (platform 36) and a JDK 17+. A fresh clone never needs anybody's signing key.
More in **[docs/DEVELOPING.md](docs/DEVELOPING.md)**.

## Docs

| | |
|---|---|
| **[USING.md](docs/USING.md)** | Every feature, and how to use it |
| **[INSTALL.md](docs/INSTALL.md)** | Installing: unknown sources, Play Protect, the greyed-out notification access switch |
| **[TOKENS.md](docs/TOKENS.md)** | Every optional token, step by step |
| **[DEVELOPER-OPTIONS.md](docs/DEVELOPER-OPTIONS.md)** | The developer menu, and what each switch does |
| **[CACHE-SERVER.md](docs/CACHE-SERVER.md)** | The request/response contract for a lyrics server of your own |
| **[ANDROID-AUTO.md](docs/ANDROID-AUTO.md)** | The car screen: setting it up, and what it deliberately will not show |
| **[DEVELOPING.md](docs/DEVELOPING.md)** | Building, architecture, testing without a music app |
| **[RELEASING.md](docs/RELEASING.md)** | Tagging a release, and checking an APK is really yours |
| **[PRIVACY.md](docs/PRIVACY.md)** | What leaves your phone, and what does not |
| **[NOTICE.md](NOTICE.md)** | What came from where |

## The name

A **melisma** is one syllable sung across several notes — the held note that ripples instead of
sitting still. It is the thing this app draws letter by letter, and it is what a lyric sheet cannot
show you.

(Formerly *Better Lyrics*, renamed because [another project](https://github.com/better-lyrics/better-lyrics)
had the name first and does something different with it.)

## Credits

The look, the animation and the lyric model are [**Spicy Lyrics**](https://github.com/Spikerko/spicy-lyrics)
by **Spikerko**. The spring is a port of [Fraktality's `spr`](https://github.com/Fraktality/spr) (MIT) and the curves of `cubic-spline`
(MIT). Most of the word-by-word lyrics that arrive with no account come from the
[**AMLL TTML Database**](https://github.com/amll-dev/amll-ttml-db), hand-timed by its contributors
and dedicated to the public domain, and from [**lrc.red**](https://lrc.red), which serves Apple
Music's lyrics by ISRC and asks only to be credited where they are shown. With a key of your own,
[**Spicy Lyrics' API**](https://developers.spicylyrics.org) adds its community's hand-made syncs,
credited under the words to the people who made them. [**Beautiful Lyrics**](https://github.com/surfbryce/beautiful-lyrics)
by surfbryce is prior art and a reference point; no code from it is used.

**Upstream base: Spicy Lyrics 6.6.10** (`710ce3f`), first ported from 6.3.12. What was taken from
each version, and what does not apply here, is in [docs/UPSTREAM.md](docs/UPSTREAM.md).

Lyrics belong to their writers and publishers. None of the sources here are affiliated with this app.

Licensed **AGPL-3.0** — see [LICENSE](LICENSE), [NOTICE.md](NOTICE.md), and *Settings → App → About → Credits
and licences* in the app itself.
