<div align="center">

<img src="docs/branding/icon.png" width="104" alt="" />

# Melisma

**Word-by-word karaoke lyrics for whatever your phone is already playing.**

Spotify, YouTube Music, Apple Music, SoundCloud, a local player — anything that plays audio.
No account needed.

[![Release](https://img.shields.io/github/v/release/MelismaApp/melisma?display_name=tag&color=6c5ce7)](https://github.com/MelismaApp/melisma/releases/latest)
[![Android 10+](https://img.shields.io/badge/Android-10%2B-3DDC84?logo=android&logoColor=white)](#install)
[![Licence AGPL-3.0](https://img.shields.io/badge/licence-AGPL--3.0-blue)](LICENSE)
[![CI](https://github.com/MelismaApp/melisma/actions/workflows/ci.yml/badge.svg)](https://github.com/MelismaApp/melisma/actions/workflows/ci.yml)

</div>

![Lyrics beside the album art, lit up to the word being sung](docs/cinema-landscape.png)

Play a song in any app, open Melisma, and the words light up as they are sung. It is an unofficial
Android port of [Spicy Lyrics](https://github.com/Spikerko/spicy-lyrics), free and open source.

## What it does

- 🎤 **Word-by-word lyrics** from several sources at once, most of them with no account.
- 🈶 **Romanization** for Japanese, Chinese, Cantonese, Hokkien, Korean, Cyrillic and Greek, and furigana over kanji.
- 🌍 **Translation** on your phone, so the lyrics never leave it.
- 🎨 **Backgrounds** that move with the album art, and two lyrics styles.
- 🪟 **Popup lyrics** over other apps, and a **Cinema** view beside the cover.
- 📺 **Android Auto, Fire TV and Android TV**, with a screensaver for screens that burn in.
- 📥 **Works offline** for songs you have already played.

<div align="center">

| Flow | Chinese, romanized | Popup lyrics |
|---|---|---|
| <img src="docs/flow.png" width="240" alt="The Flow style, with one light running along the line" /> | <img src="docs/romanization.png" width="240" alt="Pinyin with each character under its syllable" /> | <img src="docs/popup-lyrics.png" width="240" alt="Lyrics in a floating window over the home screen" /> |

</div>

[Everything it does](#everything-it-does) is further down.

## Install

For Android 10 or newer.

1. **Download the APK** from the [latest release](https://github.com/MelismaApp/melisma/releases/latest)
   and open it. Android and Play Protect warn about any app from outside the Play Store: choose
   *Install anyway*.
2. **Open Melisma, tap *Open notification access*** and turn Melisma on. If the switch is greyed out, tap it
   anyway, then go to *Settings → Apps → Melisma → ⋮ → Allow restricted settings* and try again.
3. **Play something.** That is all.

**Or from Google Play**, as a tester: join
[melisma-test-users](https://groups.google.com/g/melisma-test-users), accept the
[opt-in](https://play.google.com/apps/testing/com.melisma.app), then install from
[the listing](https://play.google.com/store/apps/details?id=com.melisma.app), all with the same Google
account. There are no warnings, and it is the easiest way to get [Android Auto](docs/ANDROID-AUTO.md).

Stuck, or installing on a TV? [docs/INSTALL.md](docs/INSTALL.md) has every step.

## Using it

| | |
|---|---|
| **Tap a line** | Plays from it |
| **Hold a line** | Copies it |
| **Drag** | Scrolls freely; the lyrics take over again a moment after you let go |
| **The ⋯ menu** | Everything else: search the song, read freely, copy several lines, correct a reading |

**Lyrics early or late?** Use *Sync by tapping* in the ⋯ menu, or set *Settings → Playback → Timing → Sync
offset*. Bluetooth usually needs a negative value, because it plays 150 to 250 ms behind.

**Want to know what a setting does?** Tap the **?** at the top of the settings. [docs/USING.md](docs/USING.md)
goes through the rest: offsets, search, Up next, the screensaver, fixing a song.

## Everything it does

🎤 **Word-by-word karaoke**, not a scrolling teleprompter — each syllable fills as it is sung, lifts,
swells and glows, and a note held over a second breaks into individually animated letters.

🎧 **Follows any player.** It reads the media session Android makes every audio app publish, so
there is nothing to connect and no service to log into.

🈶 **Romanization and furigana** for Japanese (through a real dictionary, so kanji get the right
reading), Chinese, Korean, Cyrillic and Greek — per syllable, so the karaoke fill still works, and
per *script*, so a song that switches language mid-line is romanized throughout rather than halfway.
Taiwanese Hokkien songs are recognised and read in Tâi-lô or POJ rather than pinyin, and Cantonese
ones in Jyutping or Yale. Korean is read in the Revised Romanization — 사랑해 as *saranghae*, 같이 as
*gachi* — and Cyrillic the way a lyric page spells it, *khorosho* rather than *horošo*.

🌍 **Translation on the device** via ML Kit. The lyrics never leave your phone.

🪟 **Popup lyrics** in a floating window over other apps, plus **Cinema** view with the album art
beside the words, and a **compact**, **minimal** and **simple** mode.

🎨 **Living background** drawn from the album art — Spicy Lyrics' own renderer, ported — paced by
the song's tempo. Or Spotify's **Canvas** video, full or blurred, on tracks that have one (blurred
only in the car).

🌊 **Two lyrics styles**: **Bounce**, where words swell and glow, and **Flow**, where one light runs
along the line at the pace of the singing, slowing into held words and stopping for breaths.

⋯ **A bar of your own**: choose which buttons sit over the lyrics; the rest are one tap away in its menu.

⏭️ **Up next**: what the player has queued, near the end of a song, when you tap its name, or from the ⋯ menu. Tap one to play it.

🎧 **In step with whatever you listen on**: each pair of headphones or speaker keeps its own offset, and
*Sync by tapping* finds it by ear.

🔎 **Search a song's lyrics** as they are written, romanized or translated, and jump to the line.

📺 **A screensaver** for screens that burn in: the lyrics, drifting and a little dimmer, while something plays, and a
wandering clock when nothing does. Start it from the ⋯ menu, or have it start when the app is left alone. Where the
system allows it, it can be the device's own screensaver too; Fire TV and some other televisions only offer theirs.

📋 **Copy a line** by holding it, or pick out several and copy them together.

🗣️ **Correct a reading.** In a song that mixes Mandarin with Hokkien or Cantonese, say which one a line is. Say how a character or a word is sung — 了 as *liǎo*, 宇宙 as *sora* — in one
line, one song or every song, and share it with your other phones through your own cache server.

🚗 **Android Auto** — the same renderer on the car screen, moving words and all, following the
settings on your phone, and laid out to share the screen with a map. The car's buttons turn
romanization and translation on or off and shift the lyrics for speakers that run late. With a
watch-the-road reminder each drive, and a plain two-line mode if the animation pulls at your eyes.
[docs/ANDROID-AUTO.md](docs/ANDROID-AUTO.md).

📺 **On a TV**, for whatever is playing on it: Fire TV and Android TV, driven with the remote. From
the APK only. Your phone sends it your settings and tokens by taking a picture of a code.
[docs/INSTALL.md](docs/INSTALL.md#on-a-tv).

🔋 **Stops when the music does.** Nothing animates, nothing polls, and after ten idle minutes the app
lets go of everything keeping it alive.

💾 **Backs itself up**, if you like: a daily copy of your settings in a folder you choose, with the
saved lyrics and your tokens in it only if you say so.

<details>
<summary>The rendering, in detail</summary>

A port of Spicy Lyrics' visual language, down to the curve constants:

- Each syllable is filled by a soft gradient sweeping down through it as it is sung, while it lifts,
  swells past its resting size, and glows.
- A syllable held for over a second breaks into **individually animated letters**, so a held note
  ripples instead of sitting bright.
- Every other line is drawn as a **blur of itself**, with the radius growing the further it is from
  the current line. That is what gives the page its depth.
- Instrumental gaps of three seconds or more become **three dots** that breathe in turn.
- Duet lines pin to the opposite edge; backing vocals render smaller under their lead.
- Sung lines fade out rather than snapping back, so a breath between lines reads as one.
- Scrolling is spring-driven and hands control back to you the moment you drag.
- Songwriters and the lyrics source close the song, inside the scroll rather than in the chrome.
- Backgrounds: **Living**, **Living (classic)** (the older drifting colour field), **Auto**,
  **Flow** (the cover turning slowly as soft, dark light), **Cover art** with a blur slider, **Artist**, **Colour**, **Black** — and **Spotify Canvas** over
  any of them, which falls back to your chosen style on tracks without a video.

</details>

## Where the lyrics come from

Every enabled source is asked **at once**, and then: word-by-word beats line-by-line beats unsynced,
most of a song beats a scrap of one, and **after that your order decides**. Hold a row's handle in
*Settings → Lyrics sources → Where lyrics come from* and drag it — moving a source up really does change which lyrics
you get, for every song where two sources answer equally well.

"Word-by-word" is checked rather than taken on trust, because a source can claim it and not mean it.
A line whose every word arrives in one block is line timing however it is labelled — which some
sources return for a lot of Chinese and Japanese — and timings that run past the end of the track
belong to some other recording. Either one drops a source a rank for that song, so a source that
really is word-timed wins even if you put it last.

| Source | Timing | Needs |
|---|---|---|
| **Your own files** | up to word | `.lrc` / `.ttml` you import. Always wins. |
| **lrc.red** | **word** | **Nothing.** Apple Music's lyrics, romanizations and translations by ISRC — exact for any song the app has identified. |
| **Spicy Lyrics** | **word** | A free key of your own, one press from [the catalog](https://developers.spicylyrics.org/catalog/melisma) — see [tokens](#optional-tokens). Hand-made community syncs, then Apple Music's and Spotify's lyrics, by the exact recording. |
| **AMLL TTML Database** | **word** | **Nothing.** Community-timed, hand-made, public domain. |
| **NetEase Cloud Music** | **word** | **Nothing.** Best for Japanese, Korean and Chinese — ships hand-checked romanization and translation. |
| **LRCLIB** | line | **Nothing.** Open community database. |
| **Spotify** | line | An access token — see [tokens](#optional-tokens). |
| **Apple Music** | **word** | Two tokens. The best data there is: official romanizations and translations. |
| **Your own cache server** | any | Optional, for putting one server in front of the free ones — [CACHE-SERVER.md](docs/CACHE-SERVER.md). |

**Four sources need no account at all** — lrc.red, AMLL, NetEase and LRCLIB — and they are the ones switched on
when you install it. The rest are there for the tracks the free ones miss.

## Optional tokens

Skip this unless something is missing. Pasting your own credentials adds:

| | |
|---|---|
| **Spotify** | Its own lyrics, the artist's image, and the song's tempo (the full-size cover already comes free from the Spotify app) |
| **Apple Music** | Word-by-word lyrics with official romanizations and translations |
| **NetEase** | Higher rate limits and regional catalogues |

They are read out of a browser session you are already signed in to — there is no Melisma
account and no server in between. They stay in the app's private storage and each is sent only to the
service it belongs to.

**→ [docs/TOKENS.md](docs/TOKENS.md) has step-by-step instructions for every one of them**, including
how to stop having to replace the Spotify token every hour.

A source with nothing to authenticate with is skipped rather than queried, so leaving one enabled
while you go and find its token costs nothing.

## Permissions

| Permission | Why | What leaves your phone |
|---|---|---|
| **Notification access** | The only way Android lets an app read another app's media session. The service that holds it ignores notifications entirely. | Nothing |
| **Internet**, network state | Looking lyrics up, and noticing when there is no connection to look with. Also sending your settings to a TV on your own network, when you choose to. | The track title, artist, album and duration, to the lyrics sources you have enabled, and to MusicBrainz and Deezer to identify the recording (a Deezer track's id, for Deezer's own) — *Settings → Lyrics sources → Where lyrics come from → Match the exact recording* switches the last part off |
| **Install packages** | Only when you press Install on an in-app update. On Android 12 and up it installs without Android's own confirmation screen when Android allows it, and shows that screen when not. Optionally through [Shizuku](docs/INSTALL.md#updating-through-shizuku), which asks nothing. Only an update signed with the release key installs. | Nothing |

Melisma has no analytics, no crash reporting and no account; Google's translation library sends Google
some diagnostics about itself ([what it sends](docs/PRIVACY.md)). Lyrics are kept on the device and nowhere
else — in the app's own storage, so Android does not clear them when it wants the space, which is
what makes a song on a plane still have its words. The cache bounds itself instead: once it reaches
the limit you set, the songs played least recently go first. After 30 days a song is looked up
afresh the next time it plays, and the old copy is what shows if there is no connection. Words from
Spicy Lyrics are the exception its terms require: once 28 days old they are never shown again, and
are deleted the next time the app starts, played again or not. A settings backup can carry the rest
of them, so a reinstall does not start from nothing.

## FAQ

**Do I need Spotify, or Spotify Premium?**

No. Melisma follows whatever your phone is playing, and talks to Spotify only if you add a token yourself.

**Why does it want notification access?**

It is the only way Android lets one app see what another is playing. Melisma never reads your notifications,
and lets go of the access after ten minutes with nothing playing.

**Is it on Google Play or F-Droid?**

On Google Play as a closed test that anyone can join, see [Install](#install). Not on F-Droid. The APK checks
GitHub for updates and offers to install them.

**Does it work with Android Auto?**

Yes, with the same moving lyrics as the phone. Android Auto only lists apps installed from Google Play, so
use the Play test. The other ways are in [docs/ANDROID-AUTO.md](docs/ANDROID-AUTO.md).

**Does it work on a TV?**

Yes, on Fire TV and Android TV, for music playing on the TV itself. Fire TV needs one command from a computer:
[docs/INSTALL.md](docs/INSTALL.md#on-a-tv).

**A song has no lyrics, or the wrong ones.**

Try *Settings → This song → Look this track up again*, or pick another source under *Lyrics from* on the same
page. You can also load your own `.lrc` or `.ttml` file from the ⋯ menu.

**A podcast or video is being looked up as a song.**

Turn that app off under *Settings → Playback → Players to follow*.

**Can I move my settings to a new phone?**

Yes: *Settings → App → Storage and backup*. Tokens go in only if you switch on **Include tokens**, and are encrypted
with a passphrase unless you turn that off. **Automatic backup**, on the same page, saves one a day.

**Why is the APK 34 MB?**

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

This is [**Spicy Lyrics**](https://github.com/Spikerko/spicy-lyrics) by **Spikerko**, read onto
Android — its look, its animation curves, its lyric model and its TTML dialect. The spring is a port
of [Fraktality's `spr`](https://github.com/Fraktality/spr) (MIT) and the curves of `cubic-spline`
(MIT). The word-by-word lyrics that arrive with no account come from the
[**AMLL TTML Database**](https://github.com/amll-dev/amll-ttml-db), hand-timed by its contributors
and dedicated to the public domain, and from [**lrc.red**](https://lrc.red), which serves Apple
Music's lyrics by ISRC and asks only to be credited where they are shown. With a key of your own,
[**Spicy Lyrics' API**](https://developers.spicylyrics.org) adds its community's hand-made syncs,
credited under the words to the people who made them. [**Beautiful Lyrics**](https://github.com/surfbryce/beautiful-lyrics)
by surfbryce is prior art and a reference point; no code from it is used.

**Upstream base: Spicy Lyrics 6.6.10** (`710ce3f`), first ported from 6.3.12. What was taken from
each version, and what does not apply here, is in [docs/UPSTREAM.md](docs/UPSTREAM.md).

Lyrics belong to their writers and publishers. None of the sources here are affiliated with this app.

Licensed **AGPL-3.0** — see [LICENSE](LICENSE), [NOTICE.md](NOTICE.md), and *Settings → Credits and
licences* in the app itself.
