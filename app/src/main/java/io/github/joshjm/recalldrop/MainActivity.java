package io.github.joshjm.recalldrop;

import android.Manifest;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.view.accessibility.AccessibilityManager;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.materialswitch.MaterialSwitch;

public final class MainActivity extends Page {
    private boolean active;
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
    }

    @Override protected void onResume() {
        super.onResume();
        active = true;
        render();
    }

    @Override protected void onPause() {
        active = false;
        generation++;
        if (review != null) review.dismiss();
        super.onPause();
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
        MaterialButton now = ui.button("Review now", true, this::reviewNow);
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
                }
            });
        }
        body.addView(ui.option("Review source", Card.SOURCES[source], this::sources));
        body.addView(ui.option("My cards", "Add, edit or import text", this::cards));
        ui.divider(body);

        boolean enabled = accessibilityEnabled();
        boolean running = settings.running() && enabled && !settings.needsPhoneAccess();
        ui.add(body, ui.heading("Automatic reviews"), 22);
        String state = running ? "On · Paused during calls and on the lock screen."
                : enabled ? "Paused. Cards only appear when you start reviews."
                : "Show a card over other apps without leaving them.";
        ui.add(body, ui.text(state, 15, R.color.secondary_text), 2);
        ui.add(body, ui.button(running ? "Pause reviews" : enabled ? "Start reviews" : "Set up pop-ups", false, () -> {
            if (running) {
                settings.setRunning(false);
                render();
            } else setup();
        }), 10);
        body.addView(ui.option("Timer", Settings.TIMES[settings.timer()], () -> chooseTrigger(true)));
        body.addView(ui.option("Scrolling", scrollOptions()[settings.scroll()], () -> chooseTrigger(false)));
        int excluded = settings.excluded().size();
        body.addView(ui.option("Excluded apps", excluded == 0 ? "Choose where to hide cards" : excluded + " excluded",
                () -> startActivity(new Intent(this, ExclusionsActivity.class))));
        ui.divider(body);
        ui.add(body, ui.heading("Audio and images"), 22);
        MaterialSwitch auto = new MaterialSwitch(this);
        auto.setText(R.string.autoplay);
        auto.setTextSize(17);
        auto.setTextColor(getColor(R.color.ink));
        auto.setMinHeight(ui.dp(56));
        auto.setChecked(settings.autoplay());
        auto.setOnCheckedChangeListener((button, checked) ->
                settings.prefs.edit().putBoolean(Settings.AUTOPLAY, checked).apply());
        body.addView(auto);
        body.addView(ui.option("Media folder", "Find collection.media or copy media from .apkg",
                () -> startActivity(new Intent(this, MediaActivity.class))));
        if (enabled) {
            ui.divider(body);
            body.addView(ui.option("Accessibility settings", "Manage RecallDrop access", this::openAccessibility));
        }
    }

    private void cards() {
        startActivity(new Intent(this, CardsActivity.class));
    }

    private void reviewNow() {
        if (review != null) return;
        int request = ++generation;
        int source = settings.source();
        Decks.run(this, db -> db.next(source), card -> {
            if (request != generation || !active) return;
            if (card == null) {
                render();
                message("No cards due right now.");
            } else if (settings.interrupted()) {
                message("Reviews are paused during calls and while locked.");
            } else {
                review = new Review(this, card, false, () -> {
                    review = null;
                    render();
                }, this::message);
                review.show();
            }
        }, this::message);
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

    private String[] scrollOptions() {
        String[] choices = new String[Settings.SCROLLS.length];
        choices[0] = "Off";
        choices[1] = "After 1 scroll";
        for (int i = 2; i < choices.length; i++) choices[i] = "After " + Settings.SCROLLS[i] + " scrolls";
        return choices;
    }

    private void chooseTrigger(boolean timer) {
        MaterialAlertDialogBuilder dialogBuilder = new MaterialAlertDialogBuilder(this);
        if (timer) dialogBuilder.setTitle("Time between cards");
        else {
            LinearLayout title = ui.column(20);
            title.addView(ui.text("Scrolls between cards", 21, R.color.ink));
            ui.add(title, ui.text("Some feeds, including Instagram Reels, may not report scrolls. "
                    + "Set a timer as backup. Check reviews are on, cards are due and the app isn't excluded.",
                    14, R.color.secondary_text), 8);
            dialogBuilder.setCustomTitle(title);
        }
        dialogBuilder.setSingleChoiceItems(timer ? Settings.TIMES : scrollOptions(),
                timer ? settings.timer() : settings.scroll(), (dialog, which) -> {
                    if (which == 0 && (timer ? settings.scroll() : settings.timer()) == 0) {
                        settings.setRunning(false);
                        message("Reviews paused. Turn on a timer or scrolling to start.");
                    }
                    settings.prefs.edit().putInt(timer ? Settings.TIMER : Settings.SCROLL, which).apply();
                    dialog.dismiss();
                    render();
                }).setNegativeButton("Cancel", null).show();
    }

    private boolean accessibilityEnabled() {
        AccessibilityManager manager = getSystemService(AccessibilityManager.class);
        for (AccessibilityServiceInfo info : manager.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)) {
            if (getPackageName().equals(info.getResolveInfo().serviceInfo.packageName)) return true;
        }
        return false;
    }

    private void setup() {
        if (settings.timer() == 0 && settings.scroll() == 0) {
            message("Choose a timer or scroll count first.");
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
