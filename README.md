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
   access. [Link your media folder](#link-audio-and-images) for pronunciation.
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
copy. Import `.apkg` files in AnkiDroid, not RecallDrop.

AnkiDroid reviews use the deck's HTML and note-type CSS, including furigana
above kanji, highlights, expandable notes, dark-mode styles and inline
images. Rendering uses Android System WebView without JavaScript,
navigation, network access or direct file
access. Interactive templates, external fonts and remote images aren't
supported. Local cards stay plain text.

### Link audio and images

Tap **Choose media folder** on a card, or open **Media folder → Choose
folder** on the home screen. RecallDrop asks Android to open
`AnkiDroid/collection.media` in internal storage the first time. Tap **Use
this folder** and allow access. Android requires your approval; RecallDrop
remembers the selected folder and starts there next time.

If the picker opens elsewhere or AnkiDroid keeps media in a private location,
copy the sounds and pictures to a folder under Documents and choose it
instead. Use matching filenames, including capitalization, directly in the
folder. Subfolders aren't searched. For local cards, use a
`[sound:filename.mp3]` tag on either side.

**Autoplay each side** plays the visible side's clips in order. Tap the
speaker for **Replay**, even with autoplay off. Playback uses Android media
volume and stops on reveal, dismissal or call interruption. If you hear nothing, check media
volume, audio output, the selected folder and Android codec support.

## Privacy and limits

- The accessibility service uses foreground app identifiers and scroll events.
  It doesn't retrieve window contents, perform gestures or store an app usage
  history. The app has no Internet permission. The Android folder picker grants
  read access to the selected folder; **Unlink** releases it.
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
