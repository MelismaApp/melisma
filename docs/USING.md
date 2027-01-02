# Using Melisma

What there is beyond playing a song and reading along. Every setting also has an explanation of its own:
tap the **?** at the top of the settings.

- [The bar and its menu](#the-bar-and-its-menu)
- [Lyrics early or late](#lyrics-early-or-late)
- [How it looks](#how-it-looks)
- [Finding your place](#finding-your-place)
- [Up next](#up-next)
- [Copying lines](#copying-lines)
- [Fixing a song](#fixing-a-song)
- [Popup lyrics](#popup-lyrics)
- [Screensaver](#screensaver)
- [Backups](#backups)
- [Trying betas](#trying-betas)

## The bar and its menu

The bar over the lyrics starts with romanization, translation, Cinema view and settings. Everything else is in
the **⋯** menu at its end, and **Customize bar buttons**, last in that menu, moves things between the two. A
dimmed button is one this song or player has no use for.

## Lyrics early or late

Headphones, speakers and players each add a delay of their own, and Bluetooth is usually 150 to 250 ms behind.

**The quick way is ⋯ → Sync by tapping.** Tap each time you hear a line start. After three taps the lyrics move
to match, and each tap after that makes it surer; press **Keep it** when they look right. It needs lyrics with
timings. A tap that was early or late does little harm, because the middle one counts.

**By hand** it is *Settings → Playback → Timing → Sync offset*. Go negative when the highlight reaches a word
before you hear it. Tap the number to type one.

| Offset | Where | Applies to |
|---|---|---|
| **Sync offset** | *Playback → Timing* | What you are listening on now. Each pair of headphones or speaker keeps its own. |
| **Offset for this song** | *This song* | One song, added to the one above. For a live version, or lyrics timed to another release. |
| **Car sync offset** | *Screens → Android Auto* | The car's screen, added to the first. Each car keeps its own. |

## How it looks

*Settings → Look → View → Overall look* changes the lyrics and the background together:

- **Bounce**: words swell and glow as they are sung, over the moving colours of the cover.
- **Flow**: one light runs along the line at the pace of the singing, slowing into held words and stopping for
  breaths, over something darker and softer.

The two halves can be mixed: the lyrics style is under *Lyrics display* and the background under *Background*.
**Cinema** view puts the cover and the player's controls beside the words, or above them on an upright phone.

## Finding your place

- **Tap a line** to play from it. **Drag** to look around; the lyrics take over again a moment after you let go.
- **⋯ → Search this song** looks through the words as written, romanized and translated. Choosing a line plays from it.
- **⋯ → Read freely** keeps the page where you put it, with every line lit, while the song goes on. If the line
  being sung is off the page, a pill points to it; tap that to go there. Searching only scrolls while this is on.

## Up next

The next song shows near the end of the one playing. Tap the song's title, or choose **⋯ → Up next**, to see up to
four at any time, and tap one to play it.

It needs a player that shares its queue with Android. Spotify does on a phone, and has not been seen to on a TV. A
player that can only skip is sent there one song at a time, so you may see the ones between go by. To switch it
off: *Settings → Look → View → Show next song*.

The next song's lyrics are looked up while this one plays, so they are there when it starts. *Settings → Lyrics
sources → Look up more of the queue* does that for all four, which helps before you lose signal.

## Copying lines

Hold a line to copy it. **⋯ → Select lines** picks out several, or all of them; the page stays still meanwhile.

## Fixing a song

- **Wrong words, or none:** *Settings → This song → Look this track up again*, or choose another source under **Lyrics
  from** on the same page. **⋯ → Load a lyrics file** takes your own `.lrc` or `.ttml`, which always wins.
- **Read in the wrong language**, such as Hokkien as Mandarin: **⋯ → Source, timing or language**, then *Read
  this song as*. For a song in Chinese, the menu says what it is read as now.
- **A line in another language, or a word read wrongly:** **⋯ → Correct a reading**, then tap the line.
  [ROMANIZATION.md](ROMANIZATION.md) has the detail.

## Popup lyrics

Leave the app while something plays and the lyrics carry on in a small window over other apps. **⋯ → Popup lyrics**
opens it too. *Settings → Screens → Popup lyrics* has its shape, and whether it opens by itself.

## Screensaver

For screens that burn in. The lyrics and the cover drift slowly and change sides with each song, and a clock
takes their place a minute after the music stops. The screen can then turn off as it normally would.

Start it with **⋯ → Screensaver**, or have it start by itself with *Settings → Screens → Screensaver → Start
automatically after*. Tap to end it, or press any button on a remote but the volume and the player's own.

**Use as system screensaver**, on the same page, is for when you are not in the app. Fire TV and some other TVs only
offer their own there; the other two ways work on any of them.

## Backups

*Settings → App → Storage and backup → Back up settings to a file* asks what to include and where to save it. Saved
lyrics and tokens are left out unless you switch them on, and tokens are encrypted with a passphrase unless you
turn that off, which leaves them readable by anyone with the file.

**Automatic backup**, on the same page, saves one to a folder you choose when you open the app and a day has
passed. Opening a backup from a file manager offers to restore it.

## Trying betas

The version from GitHub can offer the next release early: *Settings → App → About → Offer beta versions*. Switch
it off again and you keep the beta you have until the finished version is out.

If Melisma closes by itself, *Why the app last closed* on that page says what happened. It stays on your device
unless you copy it into [a report](https://github.com/MelismaApp/melisma/issues).
