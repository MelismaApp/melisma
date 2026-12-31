# Credits and licences

Melisma is a **derivative work of [Spicy Lyrics](https://github.com/Spikerko/spicy-lyrics)**
by **Spikerko**, and is licensed under the **GNU Affero General Public License v3.0** as a
result. See [LICENSE](LICENSE).

## Spicy Lyrics — Spikerko

https://github.com/Spikerko/spicy-lyrics · AGPL-3.0

The reason this app looks and moves the way it does. Ported from it, not merely inspired
by it:

| Here | There |
|---|---|
| `core/Spring.kt` | `src/modules/Spring.ts` |
| `core/Spline.kt` | its use of the `cubic-spline` package |
| `ui/lyrics/LyricsAnim.kt` | the spline ranges and spring constants in `src/utils/Lyrics/Animator/` |
| `ui/lyrics/LyricsRenderer.kt` | the fill/glow/defocus model in `src/css/Lyrics/Mixed.css` and `LyricsAnimator.ts` |
| `ui/lyrics/LyricsLayout.kt` | the syllable/word/letter structure of `src/utils/Lyrics/Applyer/` |
| `lyrics/model/Lyrics.kt` | the `Static` / `Line` / `Syllable` lyric model |
| `lyrics/parse/TtmlParser.kt` | the TTML dialect handled by `src/utils/Lyrics/ttml/parser.ts` |
| `lyrics/romanize/` | the script-detection and romanization strategy of `ProcessLyrics.ts` |
| the settings surface | its Settings panel, section for section |

Specific values carried over include the word-scale overshoot to 1.0505 at 70 %, the
letter-scale peak of 1.175, the lift curves, the 4 + 2·glow px text shadow, the 1.25 px
per line defocus capped at 6.83 px, the 0.51 / 0.497 / 1.0 line opacities, the 20 %
gradient band, the three-second interlude threshold and its dot timing padding, and the
one-second letter-emphasis threshold.

The **Spicy Lyrics font** is Spikerko's own asset and is *not* bundled here; the font
setting picks between the fonts already on the device instead.

Two of its features are reached differently. Its **Artist Header** background reads the
artist banner through Spotify's internal GraphQL gateway, which needs a persisted-query
hash tied to a web-player release; this app uses the documented artist endpoint instead.
Its **Spicy Lyrics API** is an optional source, with a key each user gets for themselves — see the
note at the end of this file. Melisma is an unofficial port and is not made, endorsed or supported
by Spicy Lyrics.

## Spring physics — Fraktality

https://github.com/Fraktality/spr · MIT

`core/Spring.kt` is a Kotlin port of `spr`, by way of Spicy Lyrics' TypeScript port. The
analytic damped-harmonic solution, the sleep thresholds and the critically-damped /
under-damped / over-damped branches are all its work.

## cubic-spline — Morgan Herlocker

https://github.com/morganherlocker/cubic-spline · MIT

`core/Spline.kt` reimplements its natural cubic spline — the `getNaturalKs` matrix
construction and the Hermite-form evaluation — so the curves lifted from Spicy Lyrics
bend identically.

## Kawarp — Better Lyrics

https://github.com/better-lyrics/kawarp · MIT

`ui/background/Kawarp.kt` ports the renderer Spicy Lyrics uses for its animated background: the
eight-pass Kawase blur, the two-octave simplex-noise domain warp and the output shader's vignette
and saturation are its work, run with the options Spicy Lyrics gives it.

## Beautiful Lyrics — surfbryce

https://github.com/surfbryce/beautiful-lyrics

A reference point for what good lyrics rendering looks like, and the project that
established much of this space. **No code from it is used here** — it carries no licence
grant, so it was read only as prior art, not as a source.

## AMLL TTML Database — amll-dev and its contributors

https://github.com/amll-dev/amll-ttml-db · **CC0 1.0** (public domain dedication)

The reason this app can show hand-timed, word-by-word lyrics with no account of any kind.
A community corpus of TTML — the same format Apple Music's own lyrics are authored in —
indexed by Spotify, Apple Music, NetEase, QQ Music and ISRC, with syllable timings, duet
agents, background vocals, readings and translations.

The app queries it at runtime rather than shipping any of it, and the contributor who
timed the file you are reading is credited by name under the last line. The one exception is
`app/src/test/resources/amll-sample.ttml`: the opening of a real response, kept verbatim so
the parser is tested against the actual dialect. CC0 asks for nothing, but it was made by
hand and is worth saying so.

Its API server is separate and also free software:
[amll-ttml-api](https://github.com/amll-dev/amll-ttml-api) (MIT / Apache-2.0). The default
endpoint is the project's own instance, run by volunteers — **Settings → AMLL TTML
instance** exists so that heavy users can point the app at their own copy instead.

## Kuromoji — Atilika

https://github.com/atilika/kuromoji · Apache-2.0

Japanese morphological analysis. It is the only reason kanji get the right reading, and
the IPADIC dictionary it ships is the largest single thing in the APK.

## Japanese words and kanji — JMdict, KANJIDIC2

The tables in `app/src/main/resources/japanese/` are built by `tools/japanese/build_tables.py` from
**[JMdict](https://www.edrdg.org/wiki/index.php/JMdict-EDICT_Dictionary_Project)** and
**[KANJIDIC2](https://www.edrdg.org/wiki/index.php/KANJIDIC_Project)**, the property of the
[Electronic Dictionary Research and Development Group](https://www.edrdg.org/), used in conformance with
its [licence](https://www.edrdg.org/edrdg/licence.html) ·
[CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/). They were selected and reformatted,
and the tables are under the same licence.

## phrase-pinyin-data — mozillazg

https://github.com/mozillazg/phrase-pinyin-data · MIT

The source of `pinyin/words.txt`, the table that reads Chinese by the word rather than the
character. Only its own files are used — `pinyin.txt`, `overwrite.txt`, `di.txt` and the two 汉典
files — and not `large_pinyin.txt`, which folds in CC-CEDICT. See `docs/ROMANIZATION.md`.

## Pinyin for single characters — ICU

`app/src/main/resources/pinyin/chars.txt` is what ICU's `Han-Latin` says of each character, regrouped
by `tools/pinyin/build_chars.py`. ICU and its data are Copyright © Unicode, Inc., under the
[Unicode License v3](https://www.unicode.org/license.txt), carried in full in
`app/src/main/resources/pinyin/NOTICE.txt`.

## Cantonese readings — rime-cantonese, Unihan

The tables in `app/src/main/resources/cantonese/` are built by `tools/cantonese/build_tables.py`
from:

- **[rime-cantonese](https://github.com/rime/rime-cantonese)**, by the Cantonese Computational
  Linguistics Infrastructure Development Workgroup (CanCLID) ·
  [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/). Its character and word lists were
  selected, merged and reformatted; its place-name list, which is ODbL, is not used.
- **The Unicode Han Database (Unihan)**, `kCantonese`, Copyright © Unicode, Inc. ·
  [Unicode License v3](https://www.unicode.org/license.txt). Its copyright and permission notice
  is carried in full in `app/src/main/resources/cantonese/NOTICE.txt`, beside the tables.

## Taiwanese Hokkien readings — ChhoeTaigi, iTaigi, Wiktionary, OpenCC

The tables in `app/src/main/resources/hokkien/` are built by `tools/hokkien/build_tables.py` from:

- **台華線頂對照典**, by 鄭良偉 and 楊允言, from the
  [ChhoeTaigi database](https://github.com/ChhoeTaigi/ChhoeTaigiDatabase) ·
  [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/)
- **iTaigi 華台對照典**, by the iTaigi contributors, from the same database · CC0
- **English Wiktionary**'s Hokkien pronunciations, by its editors, via
  [kaikki.org](https://kaikki.org) · [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/)
- **OpenCC**'s `TSCharacters.txt`, by BYVoid and the OpenCC contributors ·
  [Apache-2.0](https://www.apache.org/licenses/LICENSE-2.0)

The readings were selected, merged and reformatted, and the detector weights computed from them.
`words.txt`, `chars.txt`, `poj.txt` and `detect.txt` are therefore adaptations of CC BY-SA 4.0
material and are themselves licensed **CC BY-SA 4.0**, separately from the app's AGPL-3.0 code.
`fold.txt` is from OpenCC, under Apache-2.0.

## 臺灣台語常用詞辭典 — Ministry of Education, R.O.C.

https://sutian.moe.edu.tw · [CC BY-ND 3.0 TW](https://creativecommons.org/licenses/by-nd/3.0/tw/)

Not included in the app or this repository. Downloaded from the Ministry's site by the phone, and
only if you ask for it under Settings → Language.

## ML Kit Translation — Google

https://developers.google.com/ml-kit/language/translation · Google APIs Terms of Service

On-device translation.

## Other libraries

| Library | Licence |
|---|---|
| AndroidX (Core, Activity, Lifecycle, Compose, Palette) | Apache-2.0 |
| Kotlin, kotlinx-coroutines, kotlinx-serialization | Apache-2.0 |
| OkHttp / Okio — Square | Apache-2.0 |
| ZXing core | Apache-2.0 |
| JUnit 4 | Eclipse Public License 1.0 |

## Lyrics sources

Lyrics belong to their writers and publishers. This app stores nothing but a local cache
on your own device, and queries the same community and public sources the desktop
extensions do:

- **[lrc.red](https://lrc.red)** — Apple Music's lyrics, romanizations and translations by
  ISRC, served without a token. Its terms ask for a User-Agent that names the app and for a
  credit linking back wherever its data is shown; the source line under the lyrics is that
  credit, and the app sends the one it asks for.
- **[AMLL TTML Database](https://github.com/amll-dev/amll-ttml-db)** — community-timed,
  public-domain, word-by-word. The first thing tried after your own files, because nothing
  else gives syllable timings without a token.
- **[LRCLIB](https://lrclib.net)** — an open, key-less, community-run database. Please
  read their guidelines before pointing anything high-volume at it.
- **NetEase Cloud Music** — public web endpoints. Also the source of the hand-checked
  romanizations and translations that make East Asian tracks work well.
- **Spotify** (`color-lyrics`) — the lyrics the Spotify app shows. Undocumented, and needs
  your own signed-in cookie.
- **Apple Music** — official syllable-level lyrics, romanizations and translations. Needs
  your own tokens and an active subscription.

- **[Spicy Lyrics API](https://developers.spicylyrics.org)** — community-made syncs, then
  Apple Music's and Spotify's lyrics, by Spotify id or ISRC. Optional, and under its own terms:
  each user holds a client key of their own, issued from Melisma's page in its catalog; the
  provider is always named under the lyrics, and a community sync's maker and uploader are
  named and linked beside it. Nothing it returns is passed on anywhere, and a cached copy is
  never shown past 28 days and deleted the next time the app starts, whether or not the track is
  played again and whether or not there is a connection to replace it with.

None of these are affiliated with this app, and none of them endorse it.

## Artwork

The Melisma icon — a slur over three noteheads — is original to this project. It is
deliberately not derived from Spicy Lyrics' mark: the AGPL covers that project's code, not its
logo, and a port that credits its original should not be wearing its badge. Earlier builds, under
the name Better Lyrics, used an icon adapted from Spicy Lyrics' with Android's robot added; both
are gone as of v2.1.0.

## MIT licence texts

The MIT licence asks for its notice to travel with the code. It is the same text for each; only the
copyright line differs.

- spr — Copyright (c) 2023 Fractality
- cubic-spline — Copyright (c) 2014 Morgan Herlocker
- Kawarp — Copyright (c) 2026 Better Lyrics
- phrase-pinyin-data — Copyright (c) 2017 mozillazg

> Permission is hereby granted, free of charge, to any person obtaining a copy of this software
> and associated documentation files (the "Software"), to deal in the Software without
> restriction, including without limitation the rights to use, copy, modify, merge, publish,
> distribute, sublicense, and/or sell copies of the Software, and to permit persons to whom the
> Software is furnished to do so, subject to the following conditions:
>
> The above copyright notice and this permission notice shall be included in all copies or
> substantial portions of the Software.
>
> THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR IMPLIED, INCLUDING
> BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND
> NONINFRINGEMENT. IN NO EVENT SHALL THE AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM,
> DAMAGES OR OTHER LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
> OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
