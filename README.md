# RecallDrop

**Japanese as you scroll.** Review a word from your AnkiDroid deck without
leaving the app you're using. Read the sentence, listen to the pronunciation
and reveal the furigana and meaning. Free and offline on Android 8.1+, with
no ads or accounts.

**[Download the latest APK](https://github.com/joshjm/recalldrop/releases/latest)** ·
[Watch the videos](https://joshjm.github.io/recalldrop/) ·
[Try Japanese by Rail](#try-japanese-by-rail)

<a href="https://joshjm.github.io/recalldrop/">
  <picture>
    <source media="(prefers-reduced-motion: reduce)" srcset="docs/social.png">
    <img src="docs/preview.gif" width="1000" alt="Watch RecallDrop show 駅 over a Japanese story, then reveal the reading えき and the meaning station.">
  </picture>
</a>

## Try Japanese by Rail

**[Download Japanese by Rail (.apkg)](https://github.com/joshjm/recalldrop/releases/download/v1.2.0/Japanese-by-Rail.apkg)**,
an optional five-word mini-deck made for RecallDrop. It includes **駅** (えき,
station) and **電車** (でんしゃ, train), with example sentences and Japanese audio.

1. In **AnkiDroid**, choose **Import → Deck package (.apkg)**, select the
   downloaded file and open **Japanese by Rail**.
2. In **RecallDrop**, choose **Review source → AnkiDroid** and allow database
   access. [Link or copy media](#link-audio-and-images) for pronunciation.
3. Tap **Review now** or [set up automatic reviews](#get-started).

[20-second portrait reel](https://joshjm.github.io/recalldrop/RecallDrop-reel.mp4) ·
[42-second setup walkthrough](https://joshjm.github.io/recalldrop/RecallDrop-demo.mp4)

### Read, listen and rate

Try reading **駅で会いましょう。** before tapping **Show answer**.
Tap the speaker to replay the audio. The rating bar and **Skip** stay in
place as you scroll through a long answer. Pop-ups also keep **Pause** in reach.

| 駅 · Question | えき · Station | 電車 · Question | でんしゃ · Train |
|:---:|:---:|:---:|:---:|
| <img src="docs/question.png" width="210" alt="Dark card showing 駅 in 駅で会いましょう。 over a Japanese story."> | <img src="docs/answer.png" width="210" alt="Furigana えき above 駅, the translation Let’s meet at the station, and four color-coded ratings."> | <img src="docs/reading.png" width="210" alt="Light card showing 電車 in 電車が来ます。 with the speaker and Show answer controls."> | <img src="docs/audio.png" width="210" alt="The answer shows でんしゃ above 電車, the translation The train is coming, and the next review intervals."> |

Each button shows the next interval for that rating. In these examples:
**Again** (red, 1m), **Hard** (orange, 6m), **Good** (green, 10m) and
**Easy** (blue, 3d). The times come from AnkiDroid for its cards and from
RecallDrop's scheduler for local cards. They change as you learn.

### Choose when cards appear

| Light mode | Dark mode | Timer | Excluded apps |
|:---:|:---:|:---:|:---:|
| <img src="docs/home.png" width="210" alt="Japanese by Rail ready to review in light mode, with AnkiDroid selected as the source."> | <img src="docs/deck.png" width="210" alt="Dark home screen with Japanese by Rail selected and automatic reviews on."> | <img src="docs/timer.png" width="210" alt="Dark timer menu with 10 minutes selected and options from 15 seconds to one hour."> | <img src="docs/exclusions.png" width="210" alt="Camera and Messaging checked to prevent cards and audio in those apps."> |

## Get started

1. Install the signed APK from the [latest release](https://github.com/joshjm/recalldrop/releases/latest)
   on Android 8.1 or later. The built-in sample deck is Spanish. For Japanese,
   [import the optional mini-deck](#try-japanese-by-rail) or use your own
   cards. Manual reviews don't require phone or accessibility access.
2. Under **Automatic reviews**, set **Timer**, **Scrolling**, or both. Choose
   **Excluded apps** to keep specific apps free of cards. Check any calling
   apps you use that don't report calls to Android.
3. Tap **Set up pop-ups**. On phones, allow phone state access for call
   detection. In Android Accessibility settings, enable **RecallDrop**. Return
   to the app and tap **Start reviews**. To try it quickly, set the timer to
   15 seconds and go to the home screen.
4. Use **Pause** on a pop-up or **Pause reviews** in the app to stop automatic
   reviews. **Skip**, Back and tapping outside a card dismiss it without rating
   it, so the same card can come up again.

Android may restrict accessibility services for apps installed from a file.
Review the app and the permissions first. Only enable the service if you trust
the app and your device permits it. Manual reviews work without the service.

**Choose your own pace.** Tap **Timer → Custom** for a whole number of
seconds, minutes or hours (1 second to 24 hours). **Scrolling → Custom**
accepts 1 to 10,000 scrolls. Tap **Save** to apply the value or **Cancel**
to keep the previous setting. Existing presets still work. Turning both
triggers off pauses reviews; choosing a new interval doesn't restart them.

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
three. Rate a card to see the next one. **Skip**, Back or tapping outside
ends the group. Timer and manual reviews always show one card.

The session follows you between eligible apps. Gaps of up to 30 seconds
between swipes count, so watching a short clip counts too. Longer gaps,
excluded apps and time spent answering don't count. The pace resets after
five minutes without scrolling, on lock, call or pause, or when you change
the intensity or scroll count. Progress is kept in memory only.

**Missing swipes?** Check that automatic reviews are on, the selected deck
has due cards and the app isn't excluded. RecallDrop counts distinct page
changes when the app reports them, and estimates swipes from bursts of
scroll events otherwise. A long fling or a fast series of swipes may not
match the count exactly. Some feeds, including Instagram Reels, may not
report either signal. Set **Timer** alongside **Scrolling** for a backup.

### Add your own cards

Open **My cards** to add a card, tap an existing card to edit or delete it,
or choose **Import text** to paste cards or open a UTF-8 file. Use one card
per line, separating front and back with a tab or `|`. For example:

```text
駅 | えき · station
電車 [sound:densha.mp3] | でんしゃ · train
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

AnkiDroid reviews use the deck's HTML and note-type CSS, including furigana
above kanji, highlights, expandable notes, dark-mode styles and inline
images. Rendering uses Android System WebView without JavaScript,
navigation, network access or direct file
access. Interactive templates, external fonts and remote images aren't
supported. Local cards stay plain text.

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

## Privacy and limits

- The accessibility service uses foreground app identifiers, scroll events
  and page selection indexes from recognized pagers.
  It doesn't retrieve window contents, perform gestures or store an app usage
  history. The app has no Internet permission. The Android folder picker grants
  read access to the selected folder; **Unlink folder** releases it. Deck
  packages are processed in private storage; only supported audio and image
  files are kept after a successful copy.
- Phone state is used to suppress cards while ringing and during calls. The
  app doesn't request contacts, call logs, microphone or dialing permissions.
  Locking the device or switching to an excluded app dismisses a pop-up.
- The timer runs while an eligible screen is active. Scrolls are estimates
  based on events apps report to Android; some apps report none. Either
  trigger can show a card, then both restart. No cards appear when none are due.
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

## Japanese audio credit

Japanese audio for both videos and the Japanese by Rail mini-deck was
synthesized, trimmed and mixed using HTS Voice “Mei” by the
[MMDAgent Project Team, Nagoya Institute of Technology](https://www.mmdagent.jp/)
(2009–2013), [CC BY 3.0](https://creativecommons.org/licenses/by/3.0/).
