# RecallDrop

**Your Anki decks, as you scroll.** Review a due card without leaving the
app you're using. Start with a Japanese reading, then try Spanish vocabulary,
heart anatomy or Ohm’s law. Pick a deck on any subject in AnkiDroid, or
write your own cards in RecallDrop. Free and offline on Android 8.1+, with
no ads or accounts.

**[Download the latest APK](https://github.com/joshjm/recalldrop/releases/latest)** ·
[Watch the videos](https://joshjm.github.io/recalldrop/?v=1.5.0) ·
[Try the sample decks](#try-the-sample-decks) · [Set up reviews](#get-started)

<a href="https://joshjm.github.io/recalldrop/?v=1.5.0">
  <picture>
    <source media="(prefers-reduced-motion: reduce)" srcset="docs/social.png?v=1.5.0">
    <img src="docs/preview.gif?v=1.5.0" width="1000" alt="Watch RecallDrop reviews over other apps, from reading 駅 as えき (station) to identifying the mitral valve.">
  </picture>
</a>

[24-second portrait reel](https://joshjm.github.io/recalldrop/RecallDrop-reel.mp4?v=1.5.0) ·
[46-second walkthrough](https://joshjm.github.io/recalldrop/RecallDrop-demo.mp4?v=1.5.0)

## Try the sample decks

**[Japanese by Rail (.apkg)](https://github.com/joshjm/recalldrop/releases/download/v1.5.0/Japanese-by-Rail.apkg)**
teaches five words with Japanese audio, furigana and example sentences.
Try reading **駅で会いましょう。** before tapping **Show answer**. Tap the
speaker to hear the pronunciation again.

| 駅 · Question | えき · Station | 電車 · Question | でんしゃ · Train |
|:---:|:---:|:---:|:---:|
| <img src="docs/question.png?v=1.5.0" width="210" alt="Dark card showing 駅 in 駅で会いましょう。 over a Japanese story."> | <img src="docs/answer.png?v=1.5.0" width="210" alt="Furigana えき above 駅 and the translation Let’s meet at the station."> | <img src="docs/reading.png?v=1.5.0" width="210" alt="Light card showing 電車 in 電車が来ます。 with Replay and Show answer."> | <img src="docs/audio.png?v=1.5.0" width="210" alt="The answer shows でんしゃ above 電車, the translation The train is coming, and the next review intervals."> |

**[Study sampler (.apkg)](https://github.com/joshjm/recalldrop/releases/download/v1.5.0/Study-sampler.apkg)**
has 15 cards: five each for Spanish, anatomy and engineering.

| Spanish · la ventana | Anatomy · Mitral valve | Engineering · Ohm’s law |
|:---:|:---:|:---:|
| <img src="docs/spanish.png?v=1.5.0" width="240" alt="La ventana means window, with the example Abre la ventana, por favor."> | <img src="docs/anatomy.png?v=1.5.0" width="240" alt="A medical flashcard identifies the mitral valve, also called the bicuspid valve."> | <img src="docs/engineering.png?v=1.5.0" width="240" alt="Ohm’s law: V = IR. Voltage equals current times resistance."> |

### Use either deck

1. In **AnkiDroid**, choose **Import → Deck package (.apkg)**, select the
   downloaded file and open the deck. If you already have a deck, just open it.
2. In **RecallDrop**, choose **Review source → AnkiDroid** and allow database
   access. [Link or copy media](#link-audio-and-images) for audio and images.
3. Tap **Review now** or [set up automatic reviews](#get-started).

Each rating shows the next review interval. On the **駅** card above,
**Again** (red) means 1 minute, **Hard** (orange) 6 minutes, **Good** (green)
10 minutes and **Easy** (blue) 3 days. Times come from AnkiDroid for its
cards and from RecallDrop's scheduler for local cards. The ratings and
**Skip** stay in reach while you scroll. Pop-ups also have **Pause**.

### Choose when cards appear

Set a timer, a scroll count or [study reminders](#study-reminders).
Optional [Anti-brainrot](#anti-brainrot) mode brings cards closer together
as you keep scrolling.

| Light mode | Dark mode | Timer | Scrolling |
|:---:|:---:|:---:|:---:|
| <img src="docs/home.png?v=1.5.0" width="210" alt="Study sampler ready to review in light mode, with automatic reviews paused."> | <img src="docs/deck.png?v=1.5.0" width="210" alt="Dark home screen with Study sampler selected in AnkiDroid and a Start reviews button."> | <img src="docs/timer.png?v=1.5.0" width="210" alt="Timer set to Off, with Custom and presets from 15 seconds to one hour."> | <img src="docs/scrolling.png?v=1.5.0" width="210" alt="Scroll count set to one, with Custom and a reminder about timer backup."> |

| Anti-brainrot | Audio and images | Global exclusions (formerly Excluded apps) |
|:---:|:---:|:---:|
| <img src="docs/ramp.png?v=1.5.0" width="240" alt="Standard selected: one step every five active minutes, up to three due cards per swipe."> | <img src="docs/media.png?v=1.5.0" width="240" alt="Pause background media and Autoplay each side switched on above Media folder."> | <img src="docs/exclusions.png?v=1.5.0" width="240" alt="Camera and Messaging excluded from automatic reviews and card audio."> |

## Get started

1. Install the signed APK from the [latest release](https://github.com/joshjm/recalldrop/releases/latest)
   on Android 8.1 or later. The built-in sample deck is Spanish. Use your own
   cards or [import either optional deck](#try-the-sample-decks).
   Manual reviews don't require phone or accessibility access.
2. Under **Automatic reviews**, choose **Timer**, **Scrolling**, **When due**
   or **On unlock**. You can combine them. Open [App rules](#app-rules) to
   choose where pop-ups are allowed.
3. Tap **Set up pop-ups**. On phones, allow phone state access for call
   detection. In Android Accessibility settings, enable **RecallDrop**. Return
   to the app and tap **Start reviews**. To try it quickly, set the timer to
   15 seconds and open an allowed app.
4. Use **Pause** on a pop-up or **Pause reviews** in the app to stop automatic
   reviews. **Skip** and Back dismiss a card immediately without rating it.
   Automatic pop-ups ignore touches that start outside while loading or in
   the first second of each new question, even if you lift your finger later.
   After that, tap outside to dismiss without rating. Dragging outside
   doesn't dismiss a pop-up. A quick second tap on **Show answer** won't
   rate the card or dismiss it as the layout changes. This shorter guard
   uses Android's double-tap interval, not another full second.

Android may restrict accessibility services for apps installed from a file.
Review the app and the permissions first. Only enable the service if you trust
the app and your device permits it. Manual reviews work without the service.

**Choose your own pace.** Tap **Timer → Custom** for a whole number of
seconds, minutes or hours (1 second to 24 hours). **Scrolling → Custom**
accepts 1 to 10,000 scrolls. Tap **Save** to apply the value or **Cancel**
to keep the previous setting. Existing presets still work. Turning off
the last automatic trigger pauses reviews. Turning a trigger on doesn't
restart paused reviews.

**Timer and Scrolling reset together.** Whichever triggers first clears
both counts. Both start fresh when the card or group closes. For example,
if the timer goes off after four of five swipes, it takes five new swipes
to trigger another card. If scrolling wins, you get the full timer again.
This doesn't reset your Anti-brainrot progress.

**While typing**, all automatic pop-ups pause when Android reports the
on-screen keyboard. Closing it starts a full timer and a fresh swipe count.
Scrolls in the editor don't count while the keyboard is open. RecallDrop
checks keyboard visibility, not what you type. Manual reviews still work.

**Snooze one app.** Tap the clock on an automatic card to dismiss it without
grading and keep that app quiet for **30 minutes** or **Until I scroll again**.
The first fresh scroll resumes reviews without counting toward a card.
Android doesn't report when a video ends, and apps that don't report
scrolling may stay snoozed. Use **App rules → End app snoozes** to resume
early. This doesn't start paused reviews, affect other apps when you snooze
one, or change the separate study notification snooze.

### Study reminders

Open **Automatic reviews → Study reminders**. **When due**, **On unlock**
and **Study notification** all start off, including after an upgrade.

- **When due** offers one card when the ready count reaches your minimum.
  If enough cards are already waiting, you can get one initial prompt.
  The count must drop below the minimum and rise again for another.
- **On unlock** waits for Android to unlock and for an allowed app to be
  active for about three seconds. The opportunity expires after 30 seconds.
  RecallDrop never replaces the lock screen or opens itself on unlock.

**Even with 200 cards waiting, either reminder offers one skippable card.**
They never start an Anti-brainrot group. **Skip**, Back and **Pause** work
immediately. Both reminders wait at least **15 minutes** after a review
closes, including after a skip or restart. This cooldown doesn't stop
**Timer** or **Scrolling**. If you only want these reminders, turn off both
older triggers and tap **Start reviews**.

**Minimum ready cards** starts at one. **Quiet hours** can span midnight.
Both apply to due and unlock pop-ups and optional ready alerts, not to
manual review, the silent count, Timer or Scrolling.

#### Study notification

Turn this on for a silent count and shortcuts, even without accessibility
access. On Android 13 or later, allow notifications when prompted. Denying
permission leaves this option off and doesn't prevent other reviews.
Expand the notification to see its actions:

- **Review** checks the current deck again and opens one card if available.
- **Snooze** mutes due and unlock reminders and ready alerts for 15 minutes.
  **End snooze** in Study reminders cancels it early.
- **Pause** stops all automatic pop-ups and turns off **Alert when ready**.
  The count and manual review remain available. Resume each option explicitly.

**Alert when ready** is optional. The first count is silent. Later alerts
require a change from below the minimum to at least that many cards.
The notification shows the last checked count, not a live guarantee.
It refreshes after a grade, when the app opens, and periodically as Android
allows. Android may delay background updates, including after reboot.
RecallDrop uses no exact alarm or continuously running notification service.

For AnkiDroid, **ready** can include new, learning and review cards.
RecallDrop uses the selected deck's counts and checks the scheduler's next
card. It waits for a future intraday learning card instead of prompting
early, even when **Review now** can study ahead. It only shows a next
review time when known. If counts are unavailable, check AnkiDroid and its
database permission rather than assuming there are no cards.

### App rules

For cards only in certain apps, open **Automatic reviews → App rules**, choose
**Selected apps only**, then open **Selected apps**. Search for Instagram,
Reddit and the app you use for Shorts.

**Watching YouTube Shorts in Brave?** Allow **Brave**, turn on **Scrolling**
and choose **App rules → Shorts only in Brave**. Read the disclosure and
enable **RecallDrop Shorts helper** in Android Accessibility, alongside the
regular **RecallDrop** service. Both the option and helper start off.

In this mode, only changes between distinct YouTube Shorts count in Brave.
The first Short sets the starting point. Ordinary scrolling, timers, due
and unlock reminders stay quiet there, including on long videos. If the
helper is off or the address is hidden, being edited or unverifiable, no
card appears. Changes between Shorts can also come from navigation other
than swiping. This option doesn't filter the separate YouTube app.

Turning the switch off restores your previous Brave behavior, including
**Count Brave page changes** if selected. That older option estimates
changes from Android event types and timing, without reading addresses.
Other page changes in **any Brave tab** may count.

| Setting | Where automatic reviews appear |
|:---|:---|
| **Global** (default) | In eligible apps except **Global exclusions**. Your old **Excluded apps** list is kept here. |
| **Selected apps only** | Only in **Selected apps**. An empty list means no pop-ups. Global exclusions don't apply in this mode. |
| **Always quiet** | No pop-ups or card audio in these apps, even if selected. This list overrides both modes. |

Changes save immediately. Switching modes keeps all three lists. Messenger,
WhatsApp and the default phone app (when Android identifies it) start in
**Always quiet**. Edit this list to add other calling or messaging apps.
Calls reported to Android and the lock screen stay protected regardless of
your lists. Changing app rules never starts paused reviews or limits
**Review now**.

Swipes in a feed and its posts count toward the same review. RecallDrop
filters list-position updates around screen changes so opening a post and
going back don't count as extra swipes. Switching to a quiet app cancels
pending pop-ups and stops any open review and its audio.

### Anti-brainrot

This optional mode starts **Off**. Set a scroll count, choose an intensity
under **Automatic reviews → Anti-brainrot**, then start reviews. The longer
you scroll, the more often you see a card. Your saved count stays the same.

| Intensity | Time per step | Maximum cards per swipe |
|:---|---:|---:|
| Gentle | 10 minutes | 1 |
| Standard | 5 minutes | 3 |
| Intense | 2 minutes | 5 |

With **Standard** and a base of five swipes, you start at one card every
five swipes. After five active minutes it takes four swipes, then three,
two and one. Each further step adds one more due card per swipe, up to
three. Rate a card to see the next one. **Skip** or Back ends the group
immediately. An outside tap works after the first second of each card.
Only **Scrolling** can show a group.

The session follows you between eligible apps. Gaps of up to 30 seconds
between swipes count, so watching a short clip counts too. Longer gaps,
excluded apps and time spent answering don't count. The pace resets after
five minutes without scrolling, on lock, call or pause, or when you change
the intensity or scroll count. Progress is kept in memory only.

### If cards stop or appear too often

**No cards?** Check that the selected deck has due cards and **App rules**
permits pop-ups in this app. Look in **Always quiet** too. If an earlier
version paused reviews, tap **Start reviews**.
If Android reconnects the accessibility service while you stay in the same
app, go Home and return. RecallDrop waits for Android to identify the
foreground app so it can respect exclusions.

**Missing swipes?** RecallDrop counts page changes when an app reports them
and estimates swipes from bursts of movement in lists. Some feeds, including
Instagram Reels, may not report either signal. Set **Timer** alongside
**Scrolling** for a backup.

If Android misses the close event for a temporary system panel, Android 12
and later can resume reviews when the same allowed app reports fresh
scrolling and the notification shade is confirmed closed. A brief panel can
preserve partial swipe progress, but it won't replay a pending card. If
Android can't confirm the screen is safe, switch apps and return.

**Two cards together?** A label like **1 of 2** means Anti-brainrot is
showing a group. Turn it off for one card per trigger. Outside a group,
RecallDrop combines closely spaced list and page events from the same
swipe and ignores a repeat of the same page after a card closes. Long
flings and very rapid swipes are still estimates.

**Deck unavailable?** Open the deck in AnkiDroid and return to RecallDrop.
Tap **Check deck again** to refresh its status. This doesn't retry a grade.

### Record a diagnostic log

Recording is **off by default**. Use it to capture a missing, repeated or
unexpectedly dismissed card. It doesn't start reviews or change your timer.

1. Open **Diagnostics** at the bottom of RecallDrop and tap **Start recording**.
2. Use your phone normally until the problem happens. Return to
   **Diagnostics** and tap **Stop recording**.
3. Tap **Export log** and choose where Android should save the `.txt` file.
   Check the file before sharing it. If possible, include what you expected
   and roughly when it happened. Nothing is sent automatically.
4. Use **Delete log** to remove the private copy before starting another
   recording. This doesn't delete files you've exported.

Recording stops at 30 minutes or 512 KiB. If Android ends the process,
recording stays off and previously written events remain available to
export. The last events may be missing after an abrupt shutdown.

The log uses milliseconds since recording began, not the date or time of
day. It includes the app version, Android API level, general review settings,
anonymous app switches, interruption reasons, scroll and timer decisions,
whether a card was due, display and dismissal timing, and rating outcomes.
Repeated ignored events are sampled. `run` identifies one trigger within
that recording, `card=2/3` means the second card of a planned group of
three, and `same_as_previous` compares only consecutive cards in memory.
`GRADE_ACKNOWLEDGED` means the scheduler reported success, not independent
verification that AnkiDroid stored a rating.

The log contains no app names or package IDs, card or deck contents or IDs,
filenames, URLs, typed text, notification text, touch coordinates or device
identifiers. It can reveal patterns of activity and interruptions. The
private file is excluded from backup; exported copies follow the privacy
settings of the destination you choose.

### Add your own cards

Open **My cards** to add a card, tap an existing card to edit or delete it,
or choose **Import text** to paste cards or open a UTF-8 file. Use one card
per line, separating front and back with a tab or `|`. For example:

```text
駅 | えき · station
電車 [sound:densha.mp3] | でんしゃ · train
la ventana | window
Which valve separates the left atrium and left ventricle? | Mitral valve
What is Ohm’s law? | V = IR
```

Files can contain up to one million characters. Each card's front and back
combined must fit in 2 MB of UTF-8 text. If a line is too large, the entire
import is rejected and the message identifies the line. Older oversized
cards remain in **My cards** marked **Too large**. They are skipped during
reviews and can only be deleted after confirmation. Keep your original file.

Rotating the screen preserves an open add, edit or paste draft in memory.
Closing the editor without saving discards the draft.

Imports append to **My cards**. Saving cards switches to that source. Use
**Review source** to switch back. Local reviews start at one minute for
**Again**, ten minutes for **Hard**, one day for **Good**, or four days for
**Easy**. Successful reviews increase the interval up to one year.

### Use AnkiDroid

Open the desired deck in AnkiDroid first, then choose **Review source →
AnkiDroid** and grant database access. RecallDrop gets the next due card from
the selected deck. Ratings go back to AnkiDroid's scheduler, not to a local
copy. Import cards in AnkiDroid. RecallDrop can copy just the media from
the same `.apkg` file.

If AnkiDroid is temporarily unavailable, RecallDrop checks for a due card
again at the next timer or scroll trigger. It never retries a failed rating
automatically. If the problem persists, open AnkiDroid, check the selected
deck and confirm that RecallDrop still has database access.

AnkiDroid reviews use the deck's HTML and note-type CSS, including furigana
above kanji, highlights, expandable notes, dark-mode styles and inline
images. Not every complex template will look or work the same. Rendering
uses Android System WebView without JavaScript, navigation, network access
or direct file access. Interactive templates, external fonts and remote
images aren't supported. Local cards stay plain text.

### Link audio and images

Open **Media folder** on the home screen or **Find folder or copy from
.apkg** on a card. AnkiDroid supplies card text and ratings, but does not
give RecallDrop access to the pictures and recordings. Choose one option:

**Link a shared folder.** In AnkiDroid, look at **Settings → Advanced →
AnkiDroid directory**. Don't change it. `/storage/emulated/0` and `/sdcard`
mean **Internal storage**. In RecallDrop, **Try default AnkiDroid folder**
asks Android to open `AnkiDroid/collection.media`. If the picker opens
elsewhere, follow the path you just checked, open `collection.media`, then
tap **Use this folder**. Android requires your approval. RecallDrop also
detects `collection.media` inside an already linked `AnkiDroid` folder.
Use **Choose another folder** to replace an incorrect selection.

**Copy media from a deck.** If the path includes `Android/data` or the folder
is private, you don't need to browse for it. Tap **Copy media from .apkg**
and select your original deck file or export a deck from AnkiDroid with
media included. Wait for the file count. Repeat for other decks. This works
offline with legacy and modern packages, without importing cards, running
scripts or changing your schedule.

Linked files take priority. For missing files, RecallDrop uses the newest
matching private copy. Filenames must match exactly, including capitalization.
**Clear copied media** removes all copies from RecallDrop, not the original
packages or linked files. Copy again after your media changes. Allow temporary
space for the package and the extracted files. Each import supports up to
2 GiB each of package and extracted media, 64 MiB per file, 100,000 media
entries and a 16 MiB index. For local cards, add `[sound:filename.mp3]` on
either side.

**Autoplay each side** plays the visible side's clips in order. Tap the
speaker for **Replay**, even with autoplay off. Playback uses Android media
volume and stops on reveal, dismissal or call interruption. If you hear nothing, check media
volume, audio output, the selected folder and Android codec support.

**Pause background media** is on by default. RecallDrop requests temporary
Android audio focus for the whole review, including silent cards, and gives
it back when the card closes. Other players decide whether to pause and
resume. RecallDrop never sends a global play or pause command. Turn this
setting off to request focus only during card audio, allowing other players
to lower their volume instead.

In the **Reddit app**, some autoplaying videos can keep playing under an
overlay. With **Pause background media** on, timer, scrolling and when-due
reviews temporarily cover the feed so Android can put it in the background.
Closing the card returns to the existing task without reopening Reddit.
On-unlock reviews still use an overlay, as do reviews when Android blocks
the temporary screen. A player that continues in the background and ignores
audio focus may still be audible. RecallDrop doesn't change device volume.

## Privacy and limits

- The main accessibility service uses foreground app identifiers, scroll
  events and page selection indexes. It can't retrieve window contents.
  App snoozes save only the chosen app and the snooze setting locally.
- Android grants the optional **RecallDrop Shorts helper** screen access.
  It listens only for Brave events and checks only the visible, unfocused
  address bar while eligible. It compares the current Short in memory;
  URLs and video IDs are never saved, logged or sent. Turn off the switch
  to stop checks. You can also disable the helper in Android Accessibility.
- RecallDrop doesn't perform gestures or store an app usage history.
  The app has no Internet permission. The Android folder picker grants
  read access to the selected folder; **Unlink folder** releases it. Deck
  packages are processed in private storage; only supported audio and image
  files are kept after a successful copy.
- Phone state is used to suppress cards while ringing and during calls. The
  app doesn't request contacts, call logs, microphone or dialing permissions.
  Locking the device or switching to an app outside your rules dismisses
  a pop-up. Your app lists are saved locally, not your browsing activity.
- The optional study notification contains no card or deck text. It is
  marked local-only and hidden on the lock screen. Android's boot permission
  lets the system retain its periodic refresh job across restarts. Turning
  off **Study notification** cancels that job and removes the notification.
- The timer runs while an eligible screen is active. Scrolls are estimates
  based on events apps report to Android; some apps report none. Either
  trigger can show a card, then both restart. No cards appear when none are due.
  If Android hides page changes behind a card, a later report of that
  page can look like a new swipe. RecallDrop can't recover events it never receives.
  Android, device policies or battery management may limit background operation.
- Local cards and schedules are stored in the app. Uninstalling clears them;
  keep your source files. AnkiDroid cards and linked media stay separate.

## Build

Use JDK 17 and an Android SDK with platform 35 and Build Tools 35.0.0. Set
`ANDROID_HOME` or configure `sdk.dir` in an untracked `local.properties`.

```sh
./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
./gradlew :app:assembleRelease
```

The installable development build is `app/build/outputs/apk/debug/app-debug.apk`.
The release build at `app/build/outputs/apk/release/app-release-unsigned.apk`
must be signed separately. Keep signing keys out of the repository.

For a device check, try the sample deck, import a two-sided audio card, and
review a due card from AnkiDroid. Test timer and scrolling separately, then
exclude the foreground app, lock the screen, and interrupt playback with an
incoming call. With the timer set to 15 seconds, stay on the same screen
after hanging up or unlocking. A fresh card should appear after the interval,
but not if you switched to an excluded app during the call. Verify **Skip**
leaves the card due and **Good** advances the queue.

With Anti-brainrot off, set 15 seconds and five scrolls. Scroll four times,
let the timer show a card, then press outside immediately. Hold for over a
second and release. The card should stay open until a new outside tap.
Close it and check that one swipe does nothing. Finish the five swipes just
before the timer would fire, then skip the card. The next timed card should
wait a full 15 seconds from Skip.

## Japanese audio credit

Japanese audio for both videos and the Japanese by Rail mini-deck was
synthesized, trimmed and mixed using HTS Voice “Mei” by the
[MMDAgent Project Team, Nagoya Institute of Technology](https://www.mmdagent.jp/)
(2009–2013), [CC BY 3.0](https://creativecommons.org/licenses/by/3.0/).
