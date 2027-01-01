# RecallDrop interface

The home screen answers two questions in order: what can I review now, and
when can I be interrupted? The filled button starts one review. Automatic
reviews have their own setup, start and pause controls, separate from grading.

Use native Material controls and the Android system typeface. The teal accent
marks actions; the tinted deck summary groups the selected deck, availability
and primary action. Keep settings in plain rows with their current value
under the label. Color roles live in `res/values/colors.xml` and
`res/values-night/colors.xml` under `app/src/main`.

Manual reviews and pop-ups share one layout. The question or answer takes
the largest type, followed by the audio control if present. Content scrolls
inside the sheet; Skip and grading remain outside that scroll area. Keep
the same rating order across decks. On pop-ups, Pause is available on both
sides. Text uses scaled pixels and controls have at least 48 dp touch targets.
