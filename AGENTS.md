# Working in this repository

For anyone changing Melisma — a person or a coding agent. [docs/DEVELOPING.md](docs/DEVELOPING.md)
says how to build and where things live; this says what is expected of a change.

## Before you finish

```bash
./gradlew :app:testDebugUnitTest :app:lintDebug
```

Both must be clean. A behaviour change needs a test that fails without it: there is no device in
CI, so a unit test is the only thing standing between a change and a release. Tests use
Robolectric where Android itself has to be real (the TTML parser goes through `android.util.Xml`).

Before a release, also `./gradlew :app:assembleRelease` and `:app:bundlePlayRelease` — the two
shipped builds differ, and only one of them is covered by `testDebugUnitTest`.

## Facts that live in two places

The repository states some things more than once, for readers who will only look in one place.
Change one and the other is wrong — this has happened, which is why the list exists. Grep for the
old value before calling a change done.

| Fact | Everywhere it is written |
| --- | --- |
| The upstream Spicy Lyrics version it is ported from | `README.md` ("Upstream base") **and** `docs/UPSTREAM.md` ("Current base") |
| Every settings row's title | `SettingsSheet.kt` **and** the index in `SettingsSearch.kt` — `SettingsSearchTest` reads the sheet's own source and fails on either a row missing from the index or an index entry that is no longer a row |
| What each permission is for | `AndroidManifest.xml` comments, the permission table in `README.md`, and `docs/PRIVACY.md` |
| Which lyrics sources exist, and what each needs | the source table in `README.md`, `docs/TOKENS.md`, `NOTICE.md`, `docs/PRIVACY.md` |
| What romanization does per language | `docs/ROMANIZATION.md` and the feature list in `README.md` |
| Which words pinyin reads by the word | `tools/pinyin/words.txt` is the list to edit; `app/src/main/resources/pinyin/words.txt` is made from it by `tools/pinyin/build_words.py`. `SortedRowsTest` fails when it was not run |
| What each feature does and where it is | `docs/USING.md`, and in short the feature list in `README.md` |
| The install story | `docs/INSTALL.md` and `docs/ANDROID-AUTO.md` (the car screen depends on how the app was installed), and in short the website |
| The Play closed-test links — the group, the opt-in, the listing | `README.md`, `docs/INSTALL.md`, `docs/ANDROID-AUTO.md`. All three say "same Google account", because that is what goes wrong |

The website, <https://melismalyrics.github.io>, is a repository of its own
([MelismaLyrics/melismalyrics.github.io](https://github.com/MelismaLyrics/melismalyrics.github.io)) and repeats some of this too:
the sources, the languages, what leaves the phone and how to install.

A new user-visible feature belongs in `README.md`'s feature list as well as wherever it is
documented in full. A new setting needs its row, its index entry, and a line in the relevant doc.

## The two builds

| | `release` | `playRelease` |
| --- | --- | --- |
| Goes to | the GitHub releases page | Google Play |
| Updates itself | yes — downloads and installs its own APK | **never**: Play does it |
| Install permissions | `REQUEST_INSTALL_PACKAGES`, `UPDATE_PACKAGES_WITHOUT_USER_ACTION` | neither; removed in `app/src/playRelease/AndroidManifest.xml` |
| `BuildConfig.SELF_UPDATE` | true | false |
| On a television's home screen | yes | no; the entry is removed in the same manifest, or Play reviews it as a TV app |

Play rejects an upload declaring `UPDATE_PACKAGES_WITHOUT_USER_ACTION`, and its policy forbids an
app installing its own updates at all. So nothing in the Play build may reach the updater: gate on
`BuildConfig.SELF_UPDATE` (or `Updater.selfUpdates`) rather than on the permission being absent,
and keep the permission removals as the second line of defence. `PlayBuildTest` is what holds this.

It is a build type and not a product flavour on purpose: a flavour renames every variant task in
the project, and every script and document naming one.

## Never commit

- `keystore.properties`, any `.jks`, or anything else that would let someone else sign a release.
- Any token, cookie or key — including in a test. Tests use obviously fake values.
- Real lyrics. They are somebody's copyright; tests use placeholder text or invented sentences.
- The debug network-security config, which exists to let a proxy see traffic on a test device.
- Tooling directories: `.claude/`, `.codegraph/`, `.cursor/`, `.mcp.json`, `.playwright-mcp/`. Stage
  explicit paths rather than `git add -A`.

## What the project owes other people

Keep these true when touching anything near them; they are conditions, not courtesies.

- **AGPL-3.0.** Melisma is a port of [Spicy Lyrics](https://github.com/spikerko/spicy-lyrics)' renderer
  and carries its licence. `NOTICE.md` accounts for what came from where; add to it when you take
  something new.
- **Say it is unofficial.** Melisma is not affiliated with Spicy Lyrics, Spotify, Apple, or any
  service it reads from, and no listing or document may suggest otherwise.
- **lrc.red** asks for a `User-Agent` naming the app with a link and a contact, and a visible credit
  that links back. Both exist; do not quietly drop either.
- **Spicy Lyrics' API terms**: attribute by the `source` the API returns, do not redistribute their
  lyrics or build a downloader, and do not cache beyond thirty days.
- Provider credentials belong to the person who pasted them. They stay in the app's private
  storage, are sent only to the service they belong to, and never appear in a log. They leave it in
  two ways, and only because the person asked. *Send to a TV* sends them to the television whose
  code was pictured, sealed with that code's one-time key, and only to a home-network address. A
  backup holds them encrypted under their passphrase, or
  — if they switch the protection off, which both backup paths warn about where it is switched off
  — in the clear. That is an explicit `plainCredentials` argument rather than an absent passphrase,
  so no caller can reach it by forgetting something, and an unattended backup with no saved
  passphrase leaves the tokens out rather than writing them bare.

## Style

The prose here — comments, commit messages, documentation — explains *why* something is the way it
is, and reads as though written to a colleague. A comment that restates the code is noise; a
comment recording the thing that was tried and did not work is worth keeping. Match the voice of
the file you are editing rather than introducing a second one.

Commit subjects say what changed in plain words, in the imperative, with no prefix tag: *"Read
Korean in the Revised Romanization"*, not *"feat(romanize): add Korean"*. The body says why, and
what it does not cover.

## Releasing

[docs/RELEASING.md](docs/RELEASING.md). A release is a tag; the workflow builds and signs it. Never
hand-edit a published release's artefacts.
