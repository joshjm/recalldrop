package io.github.joshjm.recalldrop;

import android.content.ActivityNotFoundException;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

public final class DiagnosticsActivity extends Page {
    private Diagnostics log;
    private final ActivityResultLauncher<String> export = registerForActivityResult(
            new ActivityResultContracts.CreateDocument("text/plain"), uri -> log.export(uri));

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        page("Diagnostics", true);
        log = Diagnostics.get(getApplication());
        log.state.observe(this, this::render);
    }

    @Override protected void onResume() {
        super.onResume();
        Diagnostics.trace().checkTime();
    }

    private void render(Diagnostics.State state) {
        body.removeAllViews();
        TextView status = ui.heading(state.message());
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        body.addView(status);
        if (state.busy()) return;
        if (Diagnostics.trace().active()) {
            ui.add(body, ui.text("Use your phone as usual. Once the problem happens, return here to stop and export.",
                    16, R.color.ink), 10);
            ui.add(body, ui.button("Stop recording", true, () -> Diagnostics.trace().stop(Trace.Stop.USER)), 16);
        } else if (state.saved()) {
            ui.add(body, ui.button("Export log", true, this::exportLog), 16);
            ui.add(body, ui.button("Delete log", false, () -> new MaterialAlertDialogBuilder(this)
                    .setTitle("Delete the private log?")
                    .setMessage("This cannot be undone. Exported files will not be deleted.")
                    .setNegativeButton("Cancel", null)
                    .setPositiveButton("Delete", (d, i) -> log.delete()).show()), 6);
            ui.add(body, ui.text("Delete this log before starting another recording.", 15, R.color.secondary_text), 6);
        }
        ui.add(body, ui.heading("What gets recorded"), 24);
        ui.add(body, ui.text("To troubleshoot missing, repeated or short-lived cards, record relative timing, "
                + "app version, Android API level, review settings, app switches without names, scroll counts, "
                + "interruptions, dismissals, repeated cards and rating acknowledgments.", 16, R.color.ink), 8);
        ui.add(body, ui.text("No card or deck details, app names, URLs, typed text or personal identifiers. "
                + "Nothing is uploaded. Only export and share the file if you want to.", 16, R.color.ink), 12);
        ui.add(body, ui.text("Recording stops after 30 minutes, at 512 KiB or if Android closes RecallDrop. "
                + "The private log stays here until you delete it. Recording does not start reviews.",
                15, R.color.secondary_text), 12);
        if (!Diagnostics.trace().active() && !state.saved()) {
            ui.add(body, ui.button("Start recording", true, log::start), 16);
        }
    }

    private void exportLog() {
        try {
            export.launch("RecallDrop-diagnostics.txt");
        } catch (ActivityNotFoundException e) {
            message("Enable Android Files to choose a location for the log.");
        }
    }
}
