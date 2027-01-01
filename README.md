# RecallDrop

Review a flashcard without leaving the app you're using. Choose a timer or a
scroll count, then answer one card at a time from your own deck or AnkiDroid.
Free and offline on Android 8.1+, with no ads or accounts.

**[Download the latest APK](https://github.com/joshjm/recalldrop/releases/latest)** ·
[Watch both videos](https://joshjm.github.io/recalldrop/) ·
[Set up reviews](#get-started)

<a href="https://joshjm.github.io/recalldrop/">
  <picture>
    <source media="(prefers-reduced-motion: reduce)" srcset="docs/social.png">
    <img src="docs/preview.gif" width="1024" alt="Watch RecallDrop show a Spanish flashcard while scrolling through a travel article.">
  </picture>
</a>

## See it in action

- [20-second portrait reel](https://joshjm.github.io/recalldrop/RecallDrop-reel.mp4) — See a question appear as you scroll, reveal the answer and try an audio card.
- [42-second walkthrough](https://joshjm.github.io/recalldrop/RecallDrop-demo.mp4) — Choose a deck, set the pace, exclude apps and grade a card.

### Review without switching apps

| Question | Answer and rating | Audio replay |
|:---:|:---:|:---:|
| <img src="docs/question.png" width="240" alt="A Spanish question appears over a travel article, with Skip and Show answer."> | <img src="docs/answer.png" width="240" alt="The answer is revealed with Again, Hard, Good and Easy ratings."> | <img src="docs/audio.png" width="240" alt="A dark-mode music card asks which chord is playing and offers Replay."> |

### Choose when cards appear

| Review settings | Timer | Excluded apps |
|:---:|:---:|:---:|
| <img src="docs/home.png" width="240" alt="Home screen with six cards due, automatic reviews on and a Pause reviews button."> | <img src="docs/timer.png" width="240" alt="Timer choices from 15 seconds to one hour, with 10 minutes selected."> | <img src="docs/exclusions.png" width="240" alt="Camera and Messaging are checked so cards will not appear in those apps."> |

## Get started

1. Install the signed APK from the [latest release](https://github.com/joshjm/recalldrop/releases/latest)
   on Android 8.1 or later. Open **RecallDrop → Review now** to try the sample
   Spanish cards. Manual reviews need no special access.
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
What is the capital of Japan? | Tokyo
Listen [sound:hola.mp3] | Hello
```

Imports append to **My cards**. Saving cards switches to that source. Use
**Review source** to switch back. Local reviews start at one minute for
**Again**, ten minutes for **Hard**, one day for **Good**, or four days for
**Easy**. Successful reviews increase the interval up to one year.

### Use AnkiDroid

Open the desired deck in AnkiDroid first, then choose **Review source →
AnkiDroid** and grant database access. RecallDrop gets the next due card from
the selected deck. Ratings go back to AnkiDroid's scheduler, not to a local
copy. Import `.apkg` files in AnkiDroid, not RecallDrop.

AnkiDroid reviews use the deck's HTML and note-type CSS, including ruby
readings above kanji, highlights, expandable notes, dark-mode styles and inline images. Scroll
inside long cards; the review controls stay in place. Rendering uses Android
System WebView without JavaScript, navigation, network access or direct file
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

**Autoplay each side** plays the visible side's clips in order. **Replay**
works even with autoplay off. Playback uses Android media volume and stops
on reveal, dismissal or call interruption. If you hear nothing, check media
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
