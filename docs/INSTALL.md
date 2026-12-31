# Installing Melisma

There are two ways in, and which one you pick decides whether the car screen works.

- **[Google Play, as a tester](#google-play-as-a-tester)** — nothing to allow, nothing to warn you,
  updates arrive on their own, and it is the only install Android Auto will list. Needs you to join
  a group first, which is how Google gates a closed test.
- **[The APK](#the-apk)** from [GitHub Releases](https://github.com/MelismaApp/melisma/releases/latest)
  — no account, no group, no waiting. Android puts three things in the way, each with a switch, and
  Android Auto will not show the app.

Either way, the last step is the same: [notification access](#notification-access), then play
something. Lyrics appear. [USING.md](USING.md) goes on from there.

## Google Play, as a tester

Melisma is on Play as a closed test, so access is by invitation rather than open to anyone who finds
it. Three steps, once:

1. Join **[melisma-test-users](https://groups.google.com/g/melisma-test-users)**. Membership *is*
   the invitation; Play checks the group.
2. Open the **[opt-in link](https://play.google.com/apps/testing/com.melisma.app)** and accept.
3. Install from **[the Play listing](https://play.google.com/store/apps/details?id=com.melisma.app)**.

Use the same Google account for all three, and the one your phone's Play Store is signed in with —
joining the group as one account and installing as another is the thing that goes wrong most often.
Until step 2 is done the listing reports the app as unavailable, which is Play saying "not a tester",
not a broken link.

The Play build does not update itself: Play does that, which is also what keeps it on the car screen.
See [ANDROID-AUTO.md](ANDROID-AUTO.md).

## The APK

Android puts three things in the way of an app that did not come from a store. None of them is a
fault; each has a switch.

1. [Allow the install](#allow-the-install)
2. [Play Protect](#play-protect)
3. [Notification access, and the greyed-out switch](#notification-access)

## Allow the install

Open the downloaded `melisma-x.y.z.apk`. If Android says the browser or file manager is not allowed
to install unknown apps, tap **Settings**, turn on **Allow from this source**, and go back. It is a
per-app switch on Android 8 and newer, also under *Settings → Apps → Special app access → Install
unknown apps*; the exact names vary by phone maker.

## Play Protect

Play Protect may warn about the APK, or offer to send it for scanning. It does this because the app
asks for notification access, which Android treats as sensitive — see below for what that access is
used for. Choose **Install anyway** (sometimes behind **More details**), and answer the scanning
question either way.

Do not turn Play Protect off. The exception is for this one app, and only for an APK from the
Releases page. Every release is signed with the project key; [RELEASING.md](RELEASING.md) says how
to check one.

## Notification access

Android shares what is playing in other apps — the title, artist, cover and live position of a
media session — only with apps that hold **notification access**. That is all Melisma uses it for.
The service that holds the permission never reads a notification: its `onNotificationPosted` is
empty. You can turn the access off any time; the app asks again when opened.

Tap **Open notification access** in the app, find Melisma in the list, turn it on, and come back.
The app notices on its own.

### The switch is greyed out, or says "Restricted setting"

On Android 13 and newer, Android blocks notification access for apps installed from a browser or a
file manager until you allow it once:

1. Tap the greyed-out switch anyway, so Android shows the restriction message.
2. Open Android's *Settings → Apps → Melisma*.
3. Tap the **⋮** menu at the top, then **Allow restricted settings**, and confirm with your PIN or
   fingerprint. The item only appears after step 1.
4. Back in the app, tap **Open notification access** again. The switch now works.

The in-app gate has an **Open Melisma's app settings** button that lands on step 2's screen. Apps
installed through an updater such as Obtainium are usually not restricted.

## Updates

From Play: Play updates it, and *Settings → App → About* offers the listing rather than an update button.
That build cannot install anything itself — it holds neither install permission — which is
deliberate: Play's policy forbids it, and an install we performed would take the app off the car
screen.

From the APK: the app checks GitHub for new releases itself and offers to install them (*Settings → App →
About*). Only an update signed with the release key installs. [Obtainium](https://obtainium.imranr.dev)
works too, pointed at this repository, for anyone who already updates their sideloaded apps that way.

*Offer beta versions*, under it and off to begin with, has pre-releases offered as well. Switched off
again, the beta you have stays until the finished version is out.

The two are signed by different keys — Play signs its own copy — so neither can replace the other in
place. Moving between them means uninstalling first, which loses the app's settings unless you back
them up (*Settings → App → Storage and backup*).

Android asks you to confirm an update unless the app asking is the one recorded as having installed
the current copy. The first in-app update therefore asks; from then on Melisma is the installer of
record and later updates go through without that question, until something else installs the app
again. *Settings → App → Developer → What players publish* says who the recorded installer is.

Play Protect is the other interruption, and a separate one: it offers to scan any APK it has not
seen, which is every new release. Answering it is one tap.

### Updating through Shizuku

With [Shizuku](https://shizuku.rikka.app) running, *Settings → App → About → Install updates through
Shizuku* takes both taps away. Shizuku holds an ADB-level identity that you grant it yourself, and
an install made with that identity is not asked about, the same as installing from a computer. The
row only appears when Shizuku is on the device, the switch asks Shizuku for permission the first
time, and an update falls back to Android's installer whenever Shizuku is not running. Nothing else
about the update changes: it is the same APK from the same Releases page, and Android still refuses
one signed with a different key.

If you installed the APK so that Google Play is recorded as the installer — the Android Auto case,
see [ANDROID-AUTO.md](ANDROID-AUTO.md) — the app notices, and **Install** hands the downloaded APK
to whatever installs packages on this phone rather than installing it itself. Pick the same
installer you used before and the record survives; let the app or Shizuku do it and Melisma becomes
the installer again, which takes it off the car screen until the next Play-recorded install.
*Settings → Screens → Android Auto* says which record this copy has.

## On a TV

The same APK runs on Fire TV and Android TV, 32-bit ones included. The Play build does not list
itself for televisions. It follows what is playing *on the TV*, so the music has to come from an app
there, and keep going once you leave that app.

From a computer with [adb](https://developer.android.com/tools/adb), with ADB debugging switched on
in the TV's developer options:

```bash
adb connect <the TV's address>:5555
adb install melisma-x.y.z.apk
adb shell cmd notification allow_listener com.melisma.app/com.melisma.app.media.MediaNotificationListener
```

The last line grants notification access, which is one app's permission and can be taken back with
`disallow_listener`. An Android TV may have a screen for it in its settings instead; Fire TV is not known to.
Turn ADB debugging off again afterwards.

| Remote | |
|---|---|
| **OK** | Brings up the controls, on play and pause |
| **Left**, **right** | Brings them up on previous or next, so that **OK** skips, again and again |
| **Up**, **down** | Reads ahead or back; the lyrics take over again after a moment |
| **Back** | Puts the controls away, which they do on their own after a few seconds |

To bring your settings over, tokens included, with nothing to type:

1. On the TV: *Settings → App → Storage and backup → Receive from your phone*. It shows a code.
2. On your phone: *Settings → App → Storage and backup → Send to a TV*, and take a picture of the code.

Both have to be on the same home network; guest networks often keep devices apart. The settings go
straight from one to the other, encrypted with a key that is only in the code. The TV listens while
that screen is open and for one transfer, then stops. What belongs to the phone's own screen and
headphones — the view, the text size, the sync offset — stays behind.

A backup file already on the TV can be opened from a file manager such as X-plore: choose Melisma to
open it with, and it asks before restoring.

It opens in Cinema view, with the screensaver in the bar as well: Fire TV only offers its own in its settings,
and [Melisma's](USING.md#screensaver) works without them. What a remote cannot do, or a TV has no use for, is left
out: popup lyrics, picking out lines, reading freely, searching a song or the settings, correcting a reading,
loading a file, and the battery and car settings.

## If the app closes by itself

*Settings → App → About → Why the app last closed* says what happened, and *Copy why it closed* puts it on
the clipboard for [a report](https://github.com/MelismaApp/melisma/issues).

## If lyrics do not appear

- **"Nothing playing"** with music on: the player may be switched off under *Settings → Playback → Players to
  follow*, or notification access was revoked — the gate comes back when it is.
- **The player's name at the top is not your music app:** another app is publishing a media
  session of its own and winning. Switch it off under *Players to follow*, and *Settings → App →
  Developer → What players publish* shows everything each session says.
- **"No lyrics found":** *Settings → This song → Look this track up again* asks every source
  afresh, and *Settings → App → Developer → Test the sources* says what each one answered. If nothing has
  the song, a `.lrc` or `.ttml` file of your own always wins.
