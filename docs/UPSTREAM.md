# Upstream: Spicy Lyrics

Melisma is a port of [Spicy Lyrics](https://github.com/Spikerko/spicy-lyrics) by Spikerko. This records
which version it is based on, so a later sync knows where to start comparing.

**Current base: 6.6.10**, commit `710ce3fdce` (2026-12-02).

To see what upstream has changed since:

```
git clone --filter=blob:none https://github.com/Spikerko/spicy-lyrics.git
git -C spicy-lyrics log --oneline 710ce3fdce..main -- src/utils/Lyrics src/utils/Scrolling
```

## History

### Synced with 6.6.10 (2026-12-10)

Compared `c22a9d7324..710ce3fdce`, 140 commits. Most of it is Spotify-client work — the Now Playing
card, the playbar, a frame-rate cap, a TTML reviewer, bug reports — with no counterpart here.

Taken, all three found by comparing the TTML parsers and all three worse here than upstream:

- **An HTML entity no longer loses the song.** XML defines five entities and an unknown one is
  fatal, so a hand-written file containing `&nbsp;` parsed to nothing and the track read as "no
  lyrics found". Upstream only had a stray literal. (6.4.x, "Read &nbsp; in TTML as a no-break
  space" — done here for the eight HTML names someone typing lyrics reaches for.)
- **A span with no `end`, or an `end` before its `begin`, is given a length.** It had none, so the
  word never filled. A run of untimed spans shares the gap to the next real start evenly.
  (6.4.x, "Give TTML spans with no end, or an end before their begin, a length")

Not taken at the time. Korean and Cyrillic have since been read by rules of their own
([ROMANIZATION.md](ROMANIZATION.md)), and each song can have its own offset:

- **Korean romanization.** Upstream's "Place Korean consonants on the syllable that sings them"
  points at something worse here: ICU's `Hangul-Latin` is a reversible transliteration, not the
  Revised Romanization a reader expects. 좋아 comes out `joh-a` rather than *joa*, 같이 `gat-i`
  rather than *gachi*, and 사랑해 `salanghae` rather than *saranghae* — ㄹ is `r` at the start of a
  syllable. Its syllable hyphens also land inside words. Needs jamo decomposition and the
  assimilation rules rather than a port.
- **Cyrillic х.** Upstream spells it `kh`; ICU gives `h`, so хлеб is `hleb`, and it keeps carons
  (`horošo`). Same shape of problem, much smaller.
- **Romanization sentence capitals** (6.6.x): upstream now capitalizes the first word of a sentence.
  A visible change in taste rather than a fix; not asked for.
- **Per-song lyrics offset** (6.4.x, "Give each song its own lyrics offset"): the offset here was one
  global setting. Worth having, but a feature rather than a sync.
- **Pinned credits**, **scroll-to-active button**, **unsynced lyrics scrolling through the song**,
  **lyrics size setting**: either already here under another name (the scroll-back button, text
  size) or client-specific.

### Ported from 6.3.12 (2026-09-08)

A shallow clone of `main` at `1b6124667d` (2026-09-06): tag 6.3.12 plus one commit, "Fall back to
player state when getPositionState stalls". The renderer, animation curves, lyric model and TTML
dialect come from here.

### Synced with 6.3.98 (2026-09-28)

Compared `1b6124667d..c22a9d7324`. Most of it is Spotify-client work with no counterpart here.

Taken:

- **A backing vocal's romanization stays with the backing vocal.** Apple writes a line's
  transliteration in one `<text>`, backing vocal included; it was appended to the lead's romanization
  and the backing vocal had none. (6.3.20, "Keep romanized-only lines")
- **A line written only as its romanization is kept.** A `<p>` holding nothing but an `x-roman` span
  was dropped. (6.3.20)

Already handled here:

- Spaces between per-word transliteration spans, and entries with no spans: the parser here keeps
  every text node, so the bug upstream fixed never applied.
- Several backing vocals on one line: all are kept, merged into one backing line.
- A response left with no lines is treated as not found.
- Spring-driven auto-scroll that keeps its velocity when the target moves (6.3.50 "Smooth Scrolling"):
  the scroll here has always been a spring.

Not taken:

- **Early scroll** (6.3.50, off by default upstream): starts scrolling to a line before it lights up.
  Would be a new setting; not asked for.
- **Seek fade-in compensation** (6.3.50): seeks 300 ms early because the Spotify desktop client
  fades audio in after a seek. Not measured on Android players.
- Everything tied to the Spotify desktop client or Spicy Lyrics' own service: the DOM animator and
  virtualizer, playbar and Now Playing view buttons, position-source stall recovery, the lyrics API
  session and its 401 retry, update and notice dialogs, CSS.
