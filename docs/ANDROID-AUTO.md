# Android Auto

The car screen is the phone's screen. Same renderer, same syllable fill, same drifting background,
same album art beside the words in Cinema view — because it is literally the same Compose code drawn
on a surface the car hands over, not a second implementation of it.

Everything it shows follows the settings on your phone. The car has buttons for the player,
romanization, translation and shifting the lyrics, and nothing else, because a car is the worst possible place to be changing anything.

> ⚠️ Moving words are as easy to stare at as they are to glance at. The app says so at the start of
> every drive, and it is worth saying here too: if the animation pulls at your eyes, **Settings →
> Screens → Android Auto → Plain text in the car** replaces it with two lines of static text.

## Setting it up

**Install it from Google Play and this looks after itself.** Android Auto loads a Car App Library app
— which is what the car screen here is built with — only when the phone's record of the install says
it came from Google Play, and a Play install says exactly that. Melisma is on Play as a closed test:
join [melisma-test-users](https://groups.google.com/g/melisma-test-users), accept the
[opt-in](https://play.google.com/apps/testing/com.melisma.app), install from
[the listing](https://play.google.com/store/apps/details?id=com.melisma.app). See
[INSTALL.md](INSTALL.md). Updates keep the record, because Play performs them.

The rest of this section is for the APK from the releases page, which Android Auto will not list
unless something else produces that record. It is the harder road and it is not a setting.

Android Auto's **Unknown sources** developer setting is not the answer, however many guides say it
is. [Google's own testing guide](https://developer.android.com/training/cars/testing#unknown-sources)
is explicit: the setting "applies to media, messaging notifications, and parked apps but doesn't
apply to apps built using the Android for Cars App Library". Turning it on costs nothing and is
worth having on for other sideloaded car apps, but it will not make this one appear.

(To find those settings at all: **Settings → Connected devices → Android Auto**, tap **Version and
permission info** about ten times until it offers development settings, then the **⋮** menu →
**Developer settings**. One time per phone, and it is also where **Start head unit server** lives,
which the Desktop Head Unit below needs.)

When Android Auto has refused the app, `adb logcat` shows:

```
CAR.VALIDATOR: Package DENIED; failed all other checks [com.melisma.app]
```

### What the record has to say

Android keeps two names for an install. The **installer of record** is the package credited with it,
which anyone can ask for. The **initiating package** is whoever actually began it, which an ordinary
app cannot choose. Android Auto looks at both, so both have to point at Play:

```
Installed by:        com.android.vending
Install started by:  com.google.android.packageinstaller
```

*Settings → Screens → Android Auto* shows this phone's record and says whether it qualifies, and **Copy the
Android Auto report** puts it on the clipboard for a bug report. From a computer the same thing is
`adb shell dumpsys package com.melisma.app | grep -iE "installer|initiat"`, which catches both
fields whichever name this Android build gives them.

### Getting that record

**[KingInstaller](https://github.com/Mahmud0808/KingInstaller)**, choosing Google Play as the source,
is the route people report working — its Shizuku method if the classic one does not take. It opens
Android's own installer, so the initiating package is the system installer and the installer of
record is Play. Install over the existing copy if it takes; if it refuses, **back your settings up
first** (*Settings → App → Storage and backup → Back up settings to a file*, with **Include tokens**
switched on — tokens are deliberately left out of Android's own backup, so uninstalling loses them) and
then uninstall and install afresh. Either way, check the report above afterwards.
A phone that needed this needs it for **every update**, but the app helps: once the record says
Play, **Install** on an in-app update hands the APK over to an installer rather than installing it
itself, so KingInstaller is one tap away and the release does not have to be fetched by hand. Choose
the same source again and the record survives. A plain sideload, an `adb install -r`, or letting
Shizuku install it still resets the record and the app disappears from the car.

`adb install -i com.android.vending melisma.apk` does **not** work, and earlier versions of this
document wrongly suggested it. It sets only the installer of record and leaves `com.android.shell`
as the initiating package, which is the half Android Auto checks. Reported on Android Auto 17.7
through 18.1 ([autotube#1](https://github.com/zntrimi/autotube/issues/1),
[Fermata#846](https://github.com/AndreyPavlenko/Fermata/issues/846)) and the reason
[issue #5](https://github.com/MelismaApp/melisma/issues/5) stayed broken after following the old
advice. The app cannot set the record for itself either: Android drops the installer name from a
caller without `INSTALL_PACKAGES`, and pretending to be Play from inside the app is not something
this project will ship.

Two routes avoid the question entirely: the **closed test on Play** above, which is the supported
way Google names for a car app and now the recommended one here, and the **Desktop Head Unit** below,
which skips the install checks altogether.

## What you get

<div align="center">

| Android Auto, beside a map | At night |
|---|---|
| <img src="android-auto-day.png" width="380" alt="Lyrics on a car screen, sharing it with Google Maps" /> | <img src="android-auto-night.png" width="380" alt="The same screen dimmed at night" /> |

</div>

| | |
|---|---|
| **The lyrics, moving** | The real renderer: the syllable sweep, the letter emphasis on a held note, the depth blur, the interlude dots. Your font, romanization, furigana, translation and sync offset, exactly as set on the phone. |
| **Larger type** | A quarter larger than the phone's setting to begin with, since a dashboard is further away: *Settings → Screens → Android Auto → Car text size*. It stops growing where the lines before and after the current one would no longer fit. |
| **The background** | The same background from the album art, paced by the song's tempo — held still if battery saver is on and you have left that switch alone. It is dimmed when the car says it is night; the words are not. |
| **Spotify Canvas, blurred** | If Canvas is set to *Blurred*, the blurred video plays behind the words, as on the phone (Android 12 or later). *Full* does not play in the car: a video is something to watch, and blurred it is only colour in motion. |
| **Cinema view** | If the phone is in Cinema view, the car shows the cover, the title, the artist and a progress line beside the words, on the side the phone was told to use. |
| **Beside a map** | With the screen shared, the words go under the song card at full width, and Cinema view leaves its cover out: the strip beside the card would hold two or three words a line. |
| **Buttons for the words** | One opens into romanization and translation, and folds away again by itself; a song with only one of them gets that one directly. They change the phone's own settings. Two more shift the lyrics a tenth of a second earlier or later, for the car alone, since a car's speakers trail the phone by an amount of their own. The same number is *Settings → Screens → Android Auto → Car sync offset*. Each car keeps its own, told apart by the make and model it gives Android Auto; cars that give none share one. |
| **The controls** | Play, pause, previous and next, drawn by the car rather than by us — bigger targets, in the place the driver already looks for them. Only the ones the player actually accepts. |
| **A warning** | At the start of every drive, not once ever. It is not a licence agreement to click past. |

## What it will not do

**Only one button can have a label.** `PaneTemplate.setActionStrip` validates against
`ACTIONS_CONSTRAINTS_SIMPLE`, which permits exactly one action with a custom title and throws on the
second — so play/pause carries the title, being the one whose meaning changes, and the skips are
icon-only. `Action` has no content description of its own, so that limit is also the accessibility
ceiling; it is the library's, not a preference.

**Nothing on the surface is tappable, and that is the platform being right.** A car host does not
deliver touches to an app's surface as ordinary events — it sends map gestures through
`SurfaceCallback` instead — so a button drawn there would be a button that does nothing. Every
control therefore lives in the car's own action strip. The same rule removes tap-to-seek: that is a
phone gesture, and reaching for a lyric line at 70mph is not a feature.

**No other settings.** The rest is chosen on the phone, before the drive.

## Two screens, and when you get which

| | |
|---|---|
| **The full renderer** | The default, when the host hands over a surface *and* understands car API level 7 — the level `MapWithContentTemplate` needs. On anything older the app does not even ask for a surface, since no template it could return would carry one. |
| **Two lines of text** | Everything else: an older host, a head unit that declines a surface, or *Plain text in the car*. The words now, the words next, and play and next: this template takes two buttons and throws on a third. |

The fallback is a complete answer rather than a broken one, and it is worth knowing that the logic
deciding *which* words appear is shared with neither screen's drawing:
[`CarGlance`](../app/src/main/java/com/melisma/app/car/CarGlance.kt) is a pure function of the
playhead and the settings, so it can be tested without a car — which is where the interesting cases
live. An interlude says "Instrumental" rather than leaving the last line up for thirty seconds; a
gap under three seconds leaves the words where they are, because blanking between two lines would be
a flicker in the corner of your eye; a background vocal never becomes the current line, because it
sits inside its lead line's window and would flip the row twice a second.

## How it works

The Car App Library gives most apps templates and nothing else — rows and panes the host draws. One
template is different: `MapWithContentTemplate` hands the app a `Surface` to render a map onto, and
that is a canvas like any other. So:

```
host Surface ──► VirtualDisplay ──► Presentation ──► ComposeView ──► CarLyricsContent
                                                                     (LyricsView + DynamicBackground)
```

`VirtualDisplay` + `Presentation` + `ComposeView` is the documented way to put Views on a car
surface, and it is why the car screen cannot drift out of step with the phone: there is one renderer,
one background, one settings object. A `ComposeView` outside an activity needs a `LifecycleOwner` and
a `SavedStateRegistryOwner`; the car `Session` is both, so the composition lives and dies with the
connection to the car.

The lyrics are laid out inside the rectangle the host reports through `onVisibleAreaChanged`, so they
sit in the gap rather than under the header and the action strip.

### The category, and why this stays a closed test

The library admits apps in nine categories — navigation, parking, charging, POI, IoT, settings,
messaging, calling, weather — and there is no category for lyrics. `MEDIA` is not it: that one is for
apps that browse and play their own catalogue through a `MediaBrowserService`, and Melisma owns no
catalogue and plays nothing. (A media app would in fact pass Android Auto's install check, since the
Unknown sources setting does cover that kind — but it would also mean claiming to be a player and
giving up the drawn surface, which is the whole feature.)

So the manifest declares **POI**, because POI is the category that can reach
`MapWithContentTemplate`. The category is chosen for the template it unlocks rather than for
describing the app, and drawing lyrics on a surface meant for a map is a liberty taken deliberately:
it is the only way a car screen can show the same words moving the same way the phone does.

Stated plainly so nobody has to discover it: **the category is the part of this that might not last.**
Google has no shelf for a lyrics car app, and a POI declaration on an app that is not a point of
interest is a claim a review would be within its rights to question. Today Melisma is a closed test,
which is enough to give the car screen a Play-recorded install; a wider listing is wanted and is
waiting on Play's own requirements. If the category is ever refused, the phone and the APK keep every
feature — it is only the car screen that depends on this.

### Four things that are easy to get wrong

**The car screen is not a window.** The app releases its notification listener after ten quiet
minutes, where quiet means "nothing playing and no window of ours on screen". A car session is not a
window, so it sets `AppContainer.carConnected` and the idle watch treats either as a reason to keep
watching. Without that, the app would stand itself down mid-drive and the lyrics would stop for good.

**The car screen may be the only thing that ever opens the app.** Plug the phone in on the way to
work and no activity of ours is ever created, so the session starts the media repository and rebinds
the notification listener exactly as `MainActivity.onStart` does.

**Nothing emits when a playhead advances.** A media session publishes a position and a timestamp;
everything after that is arithmetic. The surface path gets this for free — it is a frame loop, like
the phone. The templated fallback recomputes on a half-second tick and asks the host to redraw only
when the rendered content changed, which is once a line: template updates are throttled by the host,
and an app that invalidates on a timer rather than on a change gets throttled for nothing. There is
also a one-second floor, because a fast verse can put two lines inside a second.

**A surface that is taken back has to be asked for again.** The host reclaims it whenever another app
covers this one, and returns it only to a template that shows one. Falling back to the two-line screen
until it comes back means it never does, so once a surface has been drawn on, the full screen's
template is kept.

The phone does all the drawing, for the length of a drive, so the car screen is drawn less often than
the phone's: the words at thirty frames a second and the background at fifteen.

## Testing it without a car

The Desktop Head Unit runs the car screen on your computer:

```bash
adb forward tcp:5277 tcp:5277
$ANDROID_HOME/extras/google/auto/desktop-head-unit
```

That needs **Start head unit server** in Android Auto's developer settings (see
[above](#setting-it-up)). The head unit skips the install checks, so the car screen can be developed
and seen without a Play-recorded install — which is also why a sideloaded app working on the Desktop
Head Unit says nothing about whether a real car will list it. Pair it with
`:fakeplayer` (see [DEVELOPING.md](DEVELOPING.md)) and you have lyrics on a car screen with no car
and no music service.

`CarGlanceTest` covers the part that can be tested without any of that: the intro, the instrumental
break, the breath between two lines, background vocals, romanization composed per syllable, the sync
offset, and every state that is not words at all.
