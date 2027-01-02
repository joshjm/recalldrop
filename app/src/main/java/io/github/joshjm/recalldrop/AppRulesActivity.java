package io.github.joshjm.recalldrop;

import android.content.Intent;
import android.os.Bundle;
import android.widget.RadioGroup;
import android.widget.TextView;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.materialswitch.MaterialSwitch;

public final class AppRulesActivity extends Page {
    private TextView description;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        page("App rules", true);
    }

    @Override protected void onResume() {
        super.onResume();
        render();
    }

    private void render() {
        body.removeAllViews();
        AppRules rules = settings.appRules();
        body.addView(ui.heading("Where to show pop-ups"));
        RadioGroup modes = new RadioGroup(this);
        modes.addView(ui.choice("Global", false, () -> choose(false)));
        modes.addView(ui.choice("Selected apps only", false, () -> choose(true)));
        modes.check(modes.getChildAt(rules.selectedOnly() ? 1 : 0).getId());
        body.addView(modes);
        description = ui.text("", 15, R.color.secondary_text);
        description.setAccessibilityLiveRegion(TextView.ACCESSIBILITY_LIVE_REGION_POLITE);
        ui.add(body, description, 6);
        describe(rules);

        ui.add(body, ui.heading("App lists"), 24);
        body.addView(ui.option("Selected apps", rules.selected().isEmpty() ? "Choose apps" :
                rules.selected().size() + " selected", () -> edit(Settings.SELECTED)));
        ui.divider(body);
        body.addView(ui.option("Global exclusions", rules.excluded().isEmpty() ? "None" :
                rules.excluded().size() + " excluded", () -> edit(Settings.EXCLUDED)));
        ui.divider(body);
        body.addView(ui.option("Always quiet", "No pop-ups or card audio in either mode", () -> edit(Settings.QUIET)));
        ui.add(body, ui.text("Choosing the YouTube app includes Shorts and other videos. "
                + "Calls and the lock screen always stay quiet.", 15, R.color.secondary_text), 16);

        AppSnooze snoozes = new AppSnooze(this);
        int count = snoozes.count();
        if (count > 0) {
            ui.add(body, ui.heading(count == 1 ? "1 snoozed app" : count + " snoozed apps"), 20);
            body.addView(ui.button("End app snoozes", false, () -> {
                snoozes.endAll();
                render();
            }));
        }

        ui.add(body, ui.heading("Browser scrolling"), 24);
        boolean strict = settings.shortsOnly();
        MaterialSwitch shorts = ui.toggle(R.string.shorts_only, strict);
        shorts.setOnClickListener(v -> {
            if (!shorts.isChecked()) {
                settings.prefs.edit().putBoolean(Settings.SHORTS_ONLY, false).apply();
                render();
                return;
            }
            shorts.setChecked(false);
            new MaterialAlertDialogBuilder(this).setTitle(R.string.shorts_only)
                    .setMessage(getString(R.string.shorts_description)
                            + "\n\nEnable RecallDrop Shorts helper in Accessibility. Without it, Brave stays quiet.")
                    .setPositiveButton("Turn on", (d, i) -> {
                        settings.prefs.edit().putBoolean(Settings.SHORTS_ONLY, true).apply();
                        render();
                        if (!accessibilityEnabled(ShortsService.class)) openAccessibility();
                    }).setNegativeButton("Cancel", null).show();
        });
        body.addView(shorts);
        body.addView(ui.text("In Brave, count only changes between verified YouTube Shorts. "
                + "No timer, due or unlock cards. Allow Brave and turn on Scrolling.", 15, R.color.secondary_text));
        if (strict || accessibilityEnabled(ShortsService.class)) {
            String status = !strict ? "Inactive. You can turn off its access."
                    : !accessibilityEnabled(ShortsService.class) ? "Access required. Brave stays quiet."
                    : !rules.allows(BravePages.PACKAGE) ? "Brave isn’t allowed by your app rules."
                    : settings.interval(false) == 0 ? "Scrolling is off."
                    : "Access enabled. Hidden or unrecognized addresses stay quiet.";
            body.addView(ui.option(getString(R.string.shorts_service), status, this::openAccessibility));
        }
        ui.divider(body);
        MaterialSwitch brave = ui.toggle(R.string.brave_pages, settings.bravePages());
        brave.setEnabled(!strict);
        brave.setOnCheckedChangeListener((button, enabled) ->
                settings.prefs.edit().putBoolean(Settings.BRAVE_PAGES, enabled).apply());
        body.addView(brave);
        body.addView(ui.text(strict ? "Not used while Shorts only in Brave is on." :
                "For Shorts on the web, allow Brave and turn on Scrolling. "
                + "Uses Android event types and timing, not text or URLs. Other page changes "
                + "in any Brave tab may also count.", 15, R.color.secondary_text));
    }

    private void choose(boolean selectedOnly) {
        settings.prefs.edit().putBoolean(Settings.SELECTED_ONLY, selectedOnly).apply();
        describe(settings.appRules());
    }

    private void describe(AppRules rules) {
        if (!rules.selectedOnly()) description.setText(R.string.global_rules);
        else if (rules.selected().isEmpty()) description.setText(R.string.no_selected_apps);
        else if (rules.emptySelection()) description.setText(R.string.all_selected_quiet);
        else description.setText(R.string.selected_rules);
    }

    private void edit(String key) {
        startActivity(new Intent(this, AppListActivity.class).putExtra(AppListActivity.LIST, key));
    }
}
