# Developer options

**Nothing here is needed to use the app.** It is a testing surface: a token that has to be replaced
every hour, a caching server of your own, and two buttons that say what each lyrics source actually
did. With the switch off none of it runs — a server URL left in preferences stops being used rather
than quietly answering.

Turn it on: **Settings → App → Developer → Developer options**.

| Option | What it is for |
|---|---|
| [Spotify web access token](#spotify-web-access-token) | Brings back Spotify's lyrics, artwork and tempo for about an hour |
| [Renew the Spotify token automatically](#renew-the-spotify-token-automatically) | Removes the hourly errand |
| [Cache server URL / key](#cache-server) | Points the app at a lyrics server of your own |
| [How to use it](#how-to-use-it) | Lyrics alongside the other sources, or instead of them |
| [Get artwork, tempo and Canvas from the server](#get-artwork-tempo-and-canvas-from-the-server) | Reads the extras it has collected |
| [Artwork and Canvas source](#artwork-and-canvas-source) | After the phone's own tokens, or instead of them |
| [Test the sources](#test-the-sources) | What every source said about the track playing now |
| [Test the server](#test-the-server) | Which of *your server's* own sources and tokens work |

---

## Spotify web access token

An access token copied out of the web player, which restores Spotify's own lyrics plus the full-size
cover, the artist image and the song's tempo. It is here rather than under *Tokens and endpoints*
because something that lasts an hour is not a setting, it is an errand.

[TOKENS.md → Spotify](TOKENS.md#spotify) has the six steps to get one. Paste it with or without the
`Bearer ` prefix. Once accepted, the line underneath says so — or says what is wrong with it.

## Renew the Spotify token automatically

With your `sp_dc` cookie pasted under *Tokens and endpoints*, this loads the web player in a hidden
WebView and reads the token the player is handed, each time the last one is about to run out. Nothing
appears on screen. It runs in a process of its own that ends as soon as there is an answer, because the
player takes some 400 MB while it is loaded: on a television that is enough for Android to start closing
apps. After a failure it waits five minutes, then twice as long each time up to two hours, and a cookie
Spotify does not accept is not tried again until you change it or press **Renew now**.

**Renew now** does it immediately, which is how you find out whether the cookie still works, and the
token it fetched is shown in full with a countdown — a masked field could not tell you that it
worked.

A token you pasted by hand is never overwritten: it is treated as your choice. Clear the field to let
the renewal take over.

Off by default. See the note in [TOKENS.md](TOKENS.md#not-having-to-do-that-every-hour) about why
this is a decision for whoever runs the build rather than a default.

## Cache server

A server of your own that sits in front of the free sources and remembers what it fetched, so an
endpoint run by volunteers is asked once per song instead of once per listener per play.

- **Cache server URL** — leave empty to not use one. The app sends
  `GET {url}/v1/lyrics?title=&artist=&album=&durationMs=&spotifyId=` and accepts TTML, LRC, or JSON
  wrapping either.
- **Cache server key** — only needed if the server is not on your own network. Sent as
  `Authorization: Bearer <key>`. A server on your Wi-Fi should let a lookup through without one; a
  server holding an Apple Music token should not answer strangers.

The full request and response contract is in **[CACHE-SERVER.md](CACHE-SERVER.md)**, and
[melisma-server](https://github.com/MelismaApp/melisma-server) implements it.

### How to use it

| Mode | Behaviour |
|---|---|
| **Alongside the others** | Asked in parallel with every enabled source, and ranked among them in *Where lyrics come from*. The best answer still wins, so the app keeps working whatever the server does. |
| **Only the cache server** | Nothing else is asked. A track with no lyrics means the server could not answer it. |

Two modes because they answer different questions. *Alongside* is for filling the cache while the
server is still being written — real traffic reaches it, and a gap costs nothing. *Only* is for
testing the server itself, where "nothing else could have answered" is the point.

Your own imported files win in either mode, and answers are still cached on the phone for 30 days, so
use **Settings → This song → Look this track up again** to force a fresh request while iterating.

### Get artwork, tempo and Canvas from the server

Off by default. On, the app also asks the server for a cover URL, an artist image, an ISRC, a tempo
and a Canvas video address.

The reason it exists: a Spotify token lasts an hour and an Apple one a few months, but a cover URL,
an ISRC and a tempo, once known, are true forever. The server collects them for itself every time it
looks a track up, so the tokens live on that one machine rather than on every phone. A Canvas video
is still downloaded from Spotify's CDN; only its address comes from the server.

Read-only. The phone sends a title and an artist and has nothing to contribute; there is no write
endpoint to secure.

### Artwork and Canvas source

| Mode | Behaviour |
|---|---|
| **After the phone's own** | The server is asked when no token on the phone can answer. |
| **Only the cache server** | Nothing else is asked for artwork, tempo or Canvas. A track without them means the server does not have them. |

Separate from *How to use it*, which covers the lyrics only, for now; the two are to become one
setting. What the phone already remembers about a track is still used in either mode.

## Test the sources

Asks every source about the track playing now — ignoring the cache — and prints what each one said.

This exists because a source that is switched off, one that cannot reach its endpoint, and one that
reached it and found nothing all look identical from the lyrics screen, which makes "only some of
them work" impossible to act on. It is the fastest way to check a token you have just pasted.

## Test the server

Asks *your server* to test each of its own sources and report back: off, needs a token, token
expired, or working, with the timing.

The test above cannot answer this. Pointing the app at a server puts every source behind one hop, and
"the server returned no lyrics" covers a source switched off, a token that expired last week, and a
track nobody has transcribed. No credential comes back — only whether one works.

No answer at all usually means the URL is wrong, or the server is not on this network and wants the
key.

## What players publish

Lists every media session on the phone with everything it publishes: the fields Melisma reads from
it, its playback state, every metadata key, the session's extras and the queue around the playing
item. Each session says whether the lyrics follow it, and if not, which rule passed it over.

How exactly a track can be looked up depends on this. Spotify names the track by its own id in the
media id, which gives an exact match; most players publish only a title and an artist, and some
publish a second session of their own beside the real player's. The report shows which it is, and
**Copy the report** puts it on the clipboard for a bug report. Nothing is sent anywhere; read it
before posting it, since a player can put anything in its session.

The header also says who installed Melisma. Android skips the confirmation on an update only when
the app asking is the installer of record, so this is why an in-app update did or did not ask; see
[INSTALL.md](INSTALL.md#updates).
