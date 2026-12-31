# Privacy policy

Last updated: 26 December 2026

Melisma shows lyrics for whatever your phone is already playing. It has no account, no sign-up
and nothing to log in to. This policy says what leaves your phone and what does not, and it is
written against the source code in this repository — all of which you can read.

## What Melisma does not do

- No analytics, telemetry, crash reporting or advertising of its own, and no advertising identifier.
  The one library in the app that reports anything is Google's ML Kit, which translates; what it sends
  is under *Romanization and translation* below.
- No account, and no profile of you anywhere. Melisma has no server of its own.
- Nothing you listen to is recorded or sent anywhere except as a lyrics lookup, described below.
- No contacts, no location, no photos, no microphone, no files beyond ones you choose yourself.

## What is on your phone, and stays there

**What is playing.** Melisma needs notification access to see the media session of the app you are
playing music in — that is how it knows the track, the artist and the position in the song. Android
grants this only when you turn it on yourself, in Settings → Notification access, and it can be
revoked there at any time. Melisma reads the media session; it does not read the content of your
notifications for any other purpose, and nothing it reads is transmitted.

**Your settings and credentials.** Everything you configure, including any tokens or keys you paste
in (a Spotify `sp_dc` cookie, Apple Music tokens, a Spicy Lyrics client key, a NetEase cookie, a
cache-server key), is stored in the app's private storage, which other apps cannot read. Each
credential is sent only to the service it belongs to, and only when that source is enabled.

**Your car's make and model.** Android Auto gives these when Melisma opens on a car's screen, and they
are kept on your phone so that each car can have a sync offset of its own. They are not sent anywhere.
A backup you make carries them with the offsets.

**The names of your headphones and speakers.** Android says what the music is playing through, and the
name of each one you set a sync offset for is kept on your phone for the same reason, and goes no
further than your car's does.

**Lyrics, artwork and the cache.** Lyrics that have been fetched are kept on your phone, so the
same song does not need a second lookup and still has its words with no connection. They are kept
in the app's own storage rather than a scratch directory, which means Android does not delete them
when it wants the space — the cache bounds itself instead, dropping the songs you have played least
recently once it reaches the limit set in Settings → App → Storage and backup → Keep lyrics for offline.
You can delete the lot at any time with Clear the lyrics cache, and words a source only lends are
deleted on their own schedule regardless. None of this is in Android's cloud backup, deliberately.

**Crashes.** If the app crashes, or Android asks it for memory back, it writes down what went wrong or
what it was using in its own storage, and *Settings → App →
About → Why the app last closed* shows that beside Android's own reasons. It is sent nowhere; it leaves
your phone only if you copy it and send it yourself.

**Romanization and translation.** Both run on your phone. Translation uses Google's ML Kit with
on-device models; the lyrics are never sent anywhere to be translated. The models themselves are
downloaded from Google when you first choose a language, which Google sees as an ordinary download.
ML Kit also reports on itself to Google: by [Google's own account](https://developers.google.com/ml-kit/android-data-disclosure)
the kind of device, the app's name and version, how the library performed, and an identifier for this
installation that is not meant to identify you or your phone. Google says it is encrypted on the way and
not passed on to anyone else. The lyrics are not part of it.
A finished translation is kept in a scratch directory (4 MB at most, never in a backup, emptied by
Clear the lyrics cache) so playing the song again does not translate it again; the translations of
words a source only lends are never kept.

**Backups.** A settings backup is written to a file you pick, or — if you choose a folder for it —
to that folder once a day when you open the app. It includes your tokens only if you switch that on,
and the lyrics you have saved only if you switch that on; the lyrics go in plain, since they are
words already on your phone. Words from Spicy Lyrics are never included, because they are lent
rather than given. Melisma does not upload any of it anywhere.

Tokens in a backup are encrypted under a passphrase you choose, and there are two ways that works.
You can type it each time, or let the app keep a copy — wrapped by a key in this phone's keystore,
which is what lets an unattended daily copy encrypt them without asking. The kept copy does not
survive uninstalling the app, so the passphrase is still yours to remember if you want to restore
onto a fresh install.

You can also switch that protection off, in which case the tokens are written in plain text. The app
says so where you switch it off and again in the result, and choosing a new folder asks again rather
than carrying the choice over. If an automatic copy has no saved passphrase and the protection has
not been switched off, the tokens are left out of that copy rather than written bare.

**Sending to a TV.** *Send to a TV* copies your settings, and your tokens unless you switch that off,
to Melisma on a television you point your camera at. They go straight to it over your own network,
encrypted with a key made for that one transfer and shown only in the code on its screen, and pass
through no server. The television listens for them only while it is showing the code. The picture is
taken by your phone's camera app, read on the phone, and deleted.

## What leaves your phone

To find lyrics for a song, Melisma asks the sources you have enabled. A request carries the track
title, artist, album and duration, and where it is known a Spotify track id or an ISRC — what is
needed to identify the recording, and nothing about you or your device. The request identifies the
app as `Melisma/<version> (Android; https://github.com/MelismaApp/melisma)`, which contains no user
or device identifier. As with any request from any app, the service on the other end can see the IP
address it came from; their handling of that is theirs, so their own policies apply:

- Apple Music — <https://www.apple.com/legal/privacy/>
- Spicy Lyrics — <https://spicylyrics.org>
- lrc.red — <https://lrc.red>
- Spotify — <https://www.spotify.com/legal/privacy-policy/>
- AMLL TTML Database — <https://github.com/amll-dev/amll-ttml-db>
- NetEase Cloud Music — <https://music.163.com>
- LRCLIB — <https://lrclib.net>
- MusicBrainz and Deezer, when "Identify the recording" is on — <https://metabrainz.org/privacy>,
  <https://www.deezer.com/legal/personal-datas>

Which of these are asked is your choice: every source can be switched off in Settings → Lyrics sources → Where
lyrics come from, and a song that is already cached, or whose lyrics you imported from a file,
needs no request at all.

**A cache server, if you run one.** Melisma can be pointed at a self-hosted cache server. That is
off unless you configure it, and the server is then yours, not ours.

**Update checks, in the build from GitHub only.** That build can ask GitHub what the newest release
is, or the newest beta if you ask for those — one request, no account — and it only happens if the
setting is on. The Google Play build
neither does nor can: Play delivers its updates.

## Deleting your data

There is no copy of anything for us to delete, because there is nowhere it is sent. On your phone:
Settings → App → Storage and backup clears the cache and Settings → Lyrics sources → Tokens and endpoints clears credentials, and uninstalling
Melisma removes everything it has stored.

## Children

Melisma is not directed at children and collects nothing from anyone, of any age.

## Permissions, and why each exists

| Permission | Why |
| --- | --- |
| Notification access (`BIND_NOTIFICATION_LISTENER_SERVICE`) | To see what is playing. Granted by you, revocable by you. |
| `INTERNET`, `ACCESS_NETWORK_STATE` | To fetch lyrics, to notice when there is no connection, and to send your settings to a TV on your network when you ask. |
| `androidx.car.app.*` | The Android Auto screen. |
| `REQUEST_INSTALL_PACKAGES`, `UPDATE_PACKAGES_WITHOUT_USER_ACTION` | Installing the app's own updates — **in the GitHub build only**. Neither is in the Google Play build. |

## Changes

Any change to this policy is a commit in this repository, so its history is the record of what it
has ever said.

## Contact

Open an issue at <https://github.com/MelismaApp/melisma/issues>.
