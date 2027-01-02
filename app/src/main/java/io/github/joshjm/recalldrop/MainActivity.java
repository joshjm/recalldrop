package io.github.joshjm.recalldrop;

import android.Manifest;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.text.InputType;
import android.view.accessibility.AccessibilityManager;
import android.view.inputmethod.EditorInfo;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.materialswitch.MaterialSwitch;

import java.util.Locale;

import static io.github.joshjm.recalldrop.Trace.Event;

public final class MainActivity extends Page {
    private boolean active;
    private boolean displayedRunning;
    private boolean reviewRequested;
    private int generation;
    private Review review;
    private final ActivityResultLauncher<String> phone = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted) setup();
                else message("Automatic reviews need phone access to pause for calls. Allow it in App info → Permissions.");
            });
    private final ActivityResultLauncher<String> anki = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted) setSource(Card.ANKI);
                else message("Allow AnkiDroid database access in App info → Permissions to review this deck.");
                render();
            });

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        page("RecallDrop", true);
        reviewRequested = state == null && notificationAction(getIntent());
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        reviewRequested = notificationAction(intent);
    }

    private boolean notificationAction(Intent intent) {
        return intent.getComponent() != null && intent.getComponent().getClassName().equals(getPackageName() + ".ReviewOne")
                && (intent.getFlags() & Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) == 0;
    }

    @Override protected void onResume() {
        super.onResume();
        Diagnostics.trace().checkTime();
        active = true;
        render();
        if (new Reminders(this).notification()) StudyNotification.configure(this);
        if (reviewRequested) {
            reviewRequested = false;
            if (new Reminders(this).notification()) reviewNow(Trace.Trigger.NOTIFICATION);
        }
    }

    @Override protected void onPause() {
        active = false;
        generation++;
        if (review != null) review.dismiss(Trace.Reason.APP_PAUSE);
        super.onPause();
    }

    @Override public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        // A notification action doesn't necessarily pause and resume the underlying activity.
        if (hasFocus && active && review == null && displayedRunning != settings.running()) render();
    }

    private void render() {
        if (!active) return;
        int request = ++generation;
        body.removeAllViews();
        int source = settings.source();
        LinearLayout summary = ui.column(20);
        ui.round(summary, R.color.tonal, 16);
        TextView count = ui.text("Checking deck…", 30, R.color.on_tonal);
        TextView detail = ui.text(Card.SOURCES[source], 16, R.color.on_tonal);
        summary.addView(count);
        ui.add(summary, detail, 2);
        MaterialButton now = ui.button("Review now", true, () -> reviewNow(Trace.Trigger.MANUAL));
        now.setEnabled(false);
        ui.add(summary, now, 14);
        body.addView(summary);
        if (source == Card.ANKI && checkSelfPermission(Anki.PERMISSION) != PackageManager.PERMISSION_GRANTED) {
            count.setText(R.string.connect_anki);
            detail.setText(R.string.restore_anki);
        } else {
            Decks.run(this, db -> db.status(source), status -> {
                if (request != generation) return;
                count.setText(status.title());
                detail.setText(status.detail());
                now.setEnabled(status.ready());
                if (status.empty()) {
                    now.setText(R.string.add_cards);
                    now.setEnabled(true);
                    now.setOnClickListener(v -> cards());
                } else if (!status.ready()) body.postDelayed(() -> {
                    if (request == generation && review == null) render();
                }, 60_000);
            }, error -> {
                if (request == generation) {
                    count.setText(R.string.unavailable);
                    detail.setText(source == Card.ANKI ? "Open AnkiDroid and check database access." : error);
                    now.setText(R.string.retry_deck);
                    now.setEnabled(true);
                    now.setOnClickListener(v -> render());
                }
            });
        }
        body.addView(ui.option("Review source", Card.SOURCES[source], this::sources));
        body.addView(ui.option("My cards", "Add, edit or import text", this::cards));
        ui.divider(body);

        boolean enabled = accessibilityEnabled();
        displayedRunning = settings.running();
        boolean running = displayedRunning && enabled && !settings.needsPhoneAccess();
        AppRules rules = settings.appRules();
        ui.add(body, ui.heading("Automatic reviews"), 22);
        String state = running && rules.emptySelection() ? "No pop-ups. Choose an app in App rules that isn't always quiet."
                : running ? "On · Paused during calls and on the lock screen."
                : enabled ? "Paused. Cards only appear when you start reviews."
                : "Show a card over other apps without leaving them.";
        ui.add(body, ui.text(state, 15, R.color.secondary_text), 2);
        ui.add(body, ui.button(running ? "Pause reviews" : enabled ? "Start reviews" : "Set up pop-ups", false, () -> {
            if (running) {
                settings.setRunning(false);
                render();
            } else setup();
        }), 10);
        body.addView(ui.option("Timer", ReviewInterval.label(true, settings.interval(true)), () -> chooseTrigger(true)));
        body.addView(ui.option("Scrolling", ReviewInterval.label(false, settings.interval(false)), () -> chooseTrigger(false)));
        body.addView(ui.option("Study reminders", "When due, On unlock and notification",
                () -> startActivity(new Intent(this, RemindersActivity.class))));
        ScrollRamp.Mode mode = settings.ramp();
        String intensity = mode.label;
        if (mode != ScrollRamp.Mode.OFF && settings.interval(false) == 0) intensity += " · Scrolling is off";
        body.addView(ui.option("Anti-brainrot", intensity, this::chooseRamp));
        body.addView(ui.option("App rules", rules.summary(), this::appRules));
        ui.divider(body);
        ui.add(body, ui.heading("Audio and images"), 22);
        audioSwitch(R.string.pause_media, Settings.PAUSE_MEDIA, settings.pauseMedia());
        body.addView(ui.text("Ask other apps to pause while a card is open. Some players may keep playing.",
                14, R.color.secondary_text));
        audioSwitch(R.string.autoplay, Settings.AUTOPLAY, settings.autoplay());
        body.addView(ui.option("Media folder", "Find collection.media or copy media from .apkg",
                () -> startActivity(new Intent(this, MediaActivity.class))));
        if (enabled) {
            ui.divider(body);
            body.addView(ui.option("Accessibility settings", "Manage RecallDrop access", this::openAccessibility));
        }
        body.addView(ui.option("Diagnostics", Diagnostics.trace().active()
                        ? "Recording · Stop and export" : "Record or export a private review log",
                () -> startActivity(new Intent(this, DiagnosticsActivity.class))));
    }

    private void audioSwitch(int label, String preference, boolean checked) {
        MaterialSwitch toggle = new MaterialSwitch(this);
        toggle.setText(label);
        toggle.setTextSize(17);
        toggle.setTextColor(getColor(R.color.ink));
        toggle.setMinHeight(ui.dp(56));
        toggle.setChecked(checked);
        toggle.setOnCheckedChangeListener((button, enabled) ->
                settings.prefs.edit().putBoolean(preference, enabled).apply());
        body.addView(toggle);
    }

    private void cards() {
        startActivity(new Intent(this, CardsActivity.class));
    }

    private void appRules() {
        startActivity(new Intent(this, AppRulesActivity.class));
    }

    private void reviewNow(Trace.Trigger trigger) {
        if (review != null) return;
        Trace.Run run = Diagnostics.trace().begin(trigger, 1);
        run.event(Event.LOADING);
        int request = ++generation;
        int source = settings.source();
        Decks.run(this, db -> trigger == Trace.Trigger.NOTIFICATION && db.studyQueue(source).ready() == 0
                ? null : db.next(source), card -> {
            if (request != generation || !active) {
                run.event(Event.STALE_LOAD);
                return;
            }
            if (card == null) {
                run.event(Event.EMPTY);
                render();
                message("No cards due right now.");
            } else if (settings.interrupted()) {
                run.event(Event.BLOCKED);
                render();
                message("Reviews are paused during calls and while locked.");
            } else {
                run.event(Event.DUE);
                review = new Review(this, card, false, 1, run, () -> !settings.interrupted(), () -> {
                    review = null;
                    render();
                }, this::message);
                review.show();
            }
        }, error -> {
            run.event(Event.LOAD_FAILED);
            if (active && generation == request) render();
            message(error);
        });
    }

    private void sources() {
        new MaterialAlertDialogBuilder(this).setTitle("Review source")
                .setSingleChoiceItems(Card.SOURCES, settings.source(), (dialog, which) -> {
                    dialog.dismiss();
                    if (which == Card.ANKI) {
                        connectAnki();
                        return;
                    }
                    setSource(which);
                    render();
                }).setNegativeButton("Cancel", null).show();
    }

    private void connectAnki() {
        if (getPackageManager().resolveContentProvider(Anki.AUTHORITY, 0) == null) {
            message("Install AnkiDroid and open a deck first.");
            return;
        }
        new MaterialAlertDialogBuilder(this).setTitle("Review with AnkiDroid")
                .setMessage("Choose a deck in AnkiDroid first. RecallDrop reads the next due card and writes ratings "
                        + "back to that deck. Skip leaves it unchanged.\n\nFor images and sound, use Media folder "
                        + "to link files or copy them from a deck package. "
                        + "Interactive scripts stay off.")
                .setPositiveButton("Connect", (d, i) -> anki.launch(Anki.PERMISSION))
                .setNegativeButton("Cancel", null).show();
    }

    private void chooseRamp() {
        ScrollView scroll = new ScrollView(this);
        LinearLayout choices = ui.column(20);
        scroll.addView(choices);
        choices.addView(ui.text("As you keep scrolling, each step takes one swipe off your chosen count. "
                + "At one swipe, each further step adds one due card. Skip ends the group. "
                + "Timers and manual reviews stay at one card.", 15, R.color.secondary_text));
        AlertDialog dialog = new MaterialAlertDialogBuilder(this).setTitle("Anti-brainrot")
                .setView(scroll).setNegativeButton("Cancel", null).create();
        for (ScrollRamp.Mode mode : ScrollRamp.Mode.values()) {
            String label = mode == ScrollRamp.Mode.OFF ? mode.label : mode.label + " · Every "
                    + mode.minutes + " min · " + mode.maxCards + (mode.maxCards == 1 ? " card max" : " cards max");
            choices.addView(ui.choice(label, mode == settings.ramp(), () -> {
                settings.prefs.edit().putString(Settings.RAMP, mode.name()).apply();
                dialog.dismiss();
                render();
                if (mode != ScrollRamp.Mode.OFF && settings.interval(false) == 0) {
                    message("Choose a scroll count to use Anti-brainrot.");
                }
            }));
        }
        ui.add(choices, ui.text("Gaps up to 30 seconds between swipes count. Longer breaks and time answering don't. "
                + "Resets after five minutes without scrolling, or when you lock, take a call or pause reviews.",
                14, R.color.secondary_text), 12);
        dialog.show();
    }

    private void chooseTrigger(boolean timer) {
        int[] presets = timer ? Settings.SECONDS : Settings.SCROLLS;
        int selected = settings.selection(timer);
        ScrollView scroll = new ScrollView(this);
        LinearLayout choices = ui.column(16);
        scroll.addView(choices);
        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle(timer ? "Time between cards" : "Scrolls between cards")
                .setView(scroll).setNegativeButton("Cancel", null).create();
        String custom = selected == Settings.CUSTOM
                ? "Custom: " + ReviewInterval.label(timer, settings.interval(timer)) : "Custom…";
        for (int i = Settings.CUSTOM; i < presets.length; i++) {
            int index = i;
            String label = index == Settings.CUSTOM ? custom : ReviewInterval.label(timer, presets[index]);
            choices.addView(ui.choice(label, index == selected, () -> {
                dialog.dismiss();
                if (index == Settings.CUSTOM) {
                    customTrigger(timer);
                    return;
                }
                settings.setInterval(timer, index, 0);
                if (!settings.hasTriggers()) {
                    message("Reviews paused. Choose an automatic trigger to start.");
                }
                render();
            }));
            if (!timer && index == Settings.CUSTOM) {
                TextView help = ui.text("Scroll counts are estimates. For feeds that miss swipes, like Instagram Reels, "
                        + "set a timer too. Check reviews are on, cards are due and App rules allow this app.",
                        14, R.color.secondary_text);
                help.setPadding(ui.dp(8), ui.dp(4), ui.dp(8), ui.dp(8));
                choices.addView(help);
            }
        }
        dialog.show();
    }

    private void customTrigger(boolean timer) {
        int current = settings.interval(timer);
        ReviewInterval unit = ReviewInterval.unitFor(timer, current);
        ScrollView scroll = new ScrollView(this);
        LinearLayout fields = ui.column(16);
        scroll.addView(fields);
        EditText value = new EditText(this);
        value.setInputType(InputType.TYPE_CLASS_NUMBER);
        value.setSingleLine();
        value.setImeOptions(EditorInfo.IME_ACTION_DONE);
        value.setHint(timer ? "Duration" : "Number of scrolls");
        value.setMinHeight(ui.dp(52));
        if (current > 0) {
            value.setText(String.format(Locale.getDefault(), "%d", current / unit.multiplier));
            value.setSelectAllOnFocus(true);
        }
        boolean inline = timer && getResources().getConfiguration().screenWidthDp >= 540;
        LinearLayout inputs = inline ? ui.row() : fields;
        if (inline) {
            fields.addView(inputs);
            ui.share(inputs, value);
        } else {
            fields.addView(value);
        }
        Spinner units = new Spinner(this);
        if (timer) {
            units.setContentDescription("Time unit");
            units.setMinimumHeight(ui.dp(48));
            units.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item,
                    new String[]{"Seconds", "Minutes", "Hours"}));
            units.setSelection(unit.ordinal());
            if (inline) ui.share(inputs, units);
            else ui.add(fields, units, 8);
        }
        ui.add(fields, ui.text(timer ? "1 second to 24 hours" : "1 to 10,000 scrolls",
                14, R.color.secondary_text), 8);
        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle(timer ? "Custom timer" : "Custom scroll count")
                .setView(scroll).setNegativeButton("Cancel", null).setPositiveButton("Save", null).show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            ReviewInterval selected = timer ? ReviewInterval.values()[units.getSelectedItemPosition()] : unit;
            try {
                int amount = selected.parse(value.getText().toString());
                settings.setInterval(timer, Settings.CUSTOM, amount);
                dialog.dismiss();
                render();
            } catch (IllegalArgumentException e) {
                value.requestFocus();
                value.setError(e.getMessage());
            }
        });
    }

    private boolean accessibilityEnabled() {
        AccessibilityManager manager = getSystemService(AccessibilityManager.class);
        for (AccessibilityServiceInfo info : manager.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)) {
            if (getPackageName().equals(info.getResolveInfo().serviceInfo.packageName)) return true;
        }
        return false;
    }

    private void setup() {
        if (!settings.hasTriggers()) {
            message("Choose a timer, scroll count or study reminder first.");
        } else if (settings.appRules().emptySelection()) {
            appRules();
        } else if (settings.needsPhoneAccess()) {
            new MaterialAlertDialogBuilder(this).setTitle("Stay quiet during calls")
                    .setMessage("Phone access lets RecallDrop stop cards and audio when your phone rings or a call begins. "
                            + "It does not read your contacts or call history. Without it, you can still review here.")
                    .setPositiveButton("Continue", (d, i) -> phone.launch(Manifest.permission.READ_PHONE_STATE))
                    .setNegativeButton("Cancel", null).show();
        } else if (!accessibilityEnabled()) {
            new MaterialAlertDialogBuilder(this).setTitle("Allow cards over other apps")
                    .setMessage(getString(R.string.service_description)
                            + "\n\nIn Accessibility, select RecallDrop and enable it. Return here and tap Start reviews."
                            + "\n\nIf Android restricts this setting, review the app and its source before granting access.")
                    .setPositiveButton("Open settings", (d, i) -> openAccessibility())
                    .setNegativeButton("Cancel", null).show();
        } else {
            settings.setRunning(true);
            render();
        }
    }

    private void openAccessibility() {
        try {
            startActivity(new Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS));
        } catch (ActivityNotFoundException e) {
            message("Open Accessibility in your device settings.");
        }
    }
}
