# RecallDrop interface

The home screen answers two questions in order: what can I review now, and
when can I be interrupted? The filled button starts one review. Automatic
reviews have their own setup, start and pause controls, separate from grading.

Use native Material controls and the Android system typeface. The blue accent
marks actions; the tinted deck summary groups the selected deck, availability
and primary action. Keep settings in plain rows with their current value
under the label. Color roles live in `res/values/colors.xml` and
`res/values-night/colors.xml` under `app/src/main`.

Manual reviews and pop-ups share one layout. Replay, Skip and the pop-up
Pause action sit above the scrollable card. AnkiDroid's note type controls
the content styling; the default night card is white text on black.

Show answer spans the bottom bar. After reveal, show four equally weighted
ratings: Again, Hard, Good and Easy, each with its own next interval above
the label. Use the deck's scheduler, not a second estimate. Keep ratings
visible during scrolling and use two rows when the measured labels do not
fit four across. Text uses scaled pixels and controls have at least 48 dp
touch targets.
