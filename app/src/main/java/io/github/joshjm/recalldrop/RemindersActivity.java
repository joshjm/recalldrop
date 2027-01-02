package io.github.joshjm.recalldrop;

import android.Manifest;
import android.app.TimePickerDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.text.format.DateFormat;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.materialswitch.MaterialSwitch;

import java.util.Calendar;
import java.util.function.Consumer;

public final class RemindersActivity extends Page {
    private Reminders reminders;
    private boolean displayedRunning;
    private boolean displayedAlert;
    private long displayedSnooze;
    private final ActivityResultLauncher<String> permission = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted) notification(true);
                else {
                    notification(false);
                    message("Notification off. You can allow notifications in Android settings.");
                }
            });

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        page("Study reminders", true);
        reminders = new Reminders(this);
    }

    @Override protected void onResume() {
        super.onResume();
        render();
        StudyNotification.configure(this);
    }

    @Override public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus && reminders != null && (displayedRunning != settings.running()
                || displayedAlert != reminders.alert() || displayedSnooze != activeSnooze())) render();
    }

    private long activeSnooze() {
        return reminders.snoozeUntil() > System.currentTimeMillis() ? reminders.snoozeUntil() : 0;
    }

    private void render() {
        displayedRunning = settings.running();
        displayedAlert = reminders.alert();
        displayedSnooze = activeSnooze();
        body.removeAllViews();
        body.addView(ui.heading("Automatic pop-ups"));
        toggle("When due", settings.whenDue(), on -> prompt(Settings.WHEN_DUE, on));
        hint("Show one card when enough cards become ready, not repeatedly for the same backlog.");
        toggle("On unlock", settings.onUnlock(), on -> prompt(Settings.ON_UNLOCK, on));
        hint("After unlocking, wait for an allowed app. You can skip immediately. These two triggers "
                + "share a 15-minute break after a review. Timer and Scrolling keep their own pace.");
        if (!settings.running() && (settings.whenDue() || settings.onUnlock())) {
            ui.add(body, ui.text("Pop-ups are paused. Start reviews on the home screen.", 15, R.color.primary), 10);
        }
        ui.add(body, ui.heading("Notification"), 22);
        boolean available = StudyNotification.available(this);
        toggle("Study notification", reminders.notification() && available, this::notification);
        hint("Keep a silent count. Tap Review for one card, even without accessibility. Counts refresh "
                + "after reviews and periodically when Android allows.");
        if (!available) {
            body.addView(ui.option("Android notification settings", "Allow RecallDrop notifications",
                    () -> startActivity(new Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                            .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, getPackageName()))));
        }
        if (reminders.notification() && available) {
            toggle("Alert when ready", displayedAlert, on -> {
                displayedAlert = on;
                reminders.prefs.edit().putBoolean(Reminders.ALERT, on).apply();
                StudyNotification.refresh(this);
            });
            hint("Alert only when the count crosses the minimum. Pause stops all automatic pop-ups and "
                    + "turns off ready alerts. Snooze mutes due, unlock and ready alerts for 15 minutes.");
        }
        ui.add(body, ui.heading("Timing"), 22);
        hint("Applies to When due, On unlock and ready alerts, not Timer, Scrolling or manual reviews.");
        if (displayedSnooze > 0) {
            body.addView(ui.option("End snooze", "Snoozed until " + StudyNotification.time(this, displayedSnooze),
                    () -> {
                        reminders.prefs.edit().remove(Reminders.SNOOZE).apply();
                        changed();
                    }));
        }
        body.addView(ui.option("Minimum ready cards", countLabel(reminders.minimum()), this::minimum));
        toggle("Quiet hours", reminders.quietHours(), on -> {
            reminders.prefs.edit().putBoolean(Reminders.QUIET, on).apply();
            changed();
        });
        if (reminders.quietHours()) {
            body.addView(ui.option("From", time(reminders.from()), () -> pickTime(true)));
            body.addView(ui.option("Until", time(reminders.to()), () -> pickTime(false)));
        }
    }

    private void hint(String text) {
        body.addView(ui.text(text, 15, R.color.secondary_text));
    }

    private void toggle(String title, boolean checked, Consumer<Boolean> change) {
        MaterialSwitch toggle = new MaterialSwitch(this);
        toggle.setText(title);
        toggle.setTextSize(17);
        toggle.setTextColor(getColor(R.color.ink));
        toggle.setMinHeight(ui.dp(56));
        toggle.setChecked(checked);
        toggle.setOnCheckedChangeListener((button, on) -> change.accept(on));
        body.addView(toggle);
    }

    private void prompt(String key, boolean on) {
        settings.setPrompt(key, on);
        render();
    }

    private void notification(boolean on) {
        if (on && Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            permission.launch(Manifest.permission.POST_NOTIFICATIONS);
            return;
        }
        if (on && !StudyNotification.available(this)) {
            message("Allow notifications in Android settings first.");
            render();
            return;
        }
        reminders.setNotification(on);
        StudyNotification.configure(this);
        render();
    }

    private void changed() {
        StudyNotification.refresh(this);
        render();
    }

    private static String countLabel(int n) { return n == 1 ? "1 card" : n + " cards"; }

    private void minimum() {
        ScrollView scroll = new ScrollView(this);
        LinearLayout options = ui.column(16);
        scroll.addView(options);
        var dialog = new MaterialAlertDialogBuilder(this).setTitle("Minimum ready cards")
                .setView(scroll).setNegativeButton("Cancel", null).create();
        for (int value : new int[]{1, 3, 5, 10, 20, 50}) {
            options.addView(ui.choice(countLabel(value), value == reminders.minimum(), () -> {
                if (value != reminders.minimum()) {
                    reminders.prefs.edit().putInt(Reminders.MINIMUM, value).apply();
                    reminders.newSource();
                }
                dialog.dismiss();
                changed();
            }));
        }
        dialog.show();
    }

    private String time(int minute) {
        Calendar clock = Calendar.getInstance();
        clock.set(Calendar.HOUR_OF_DAY, minute / 60);
        clock.set(Calendar.MINUTE, minute % 60);
        return DateFormat.getTimeFormat(this).format(clock.getTime());
    }

    private void pickTime(boolean start) {
        int minute = start ? reminders.from() : reminders.to();
        new TimePickerDialog(this, (picker, hour, minutes) -> {
            int value = hour * 60 + minutes;
            if (value == (start ? reminders.to() : reminders.from())) {
                message("Choose different start and end times.");
                return;
            }
            reminders.prefs.edit().putInt(start ? Reminders.FROM : Reminders.TO, value).apply();
            changed();
        }, minute / 60, minute % 60, DateFormat.is24HourFormat(this)).show();
    }
}
