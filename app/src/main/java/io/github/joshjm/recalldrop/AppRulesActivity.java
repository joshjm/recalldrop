package io.github.joshjm.recalldrop;

import android.content.Intent;
import android.os.Bundle;
import android.widget.RadioGroup;
import android.widget.TextView;

import com.google.android.material.materialswitch.MaterialSwitch;

public final class AppRulesActivity extends Page {
    private TextView description;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        page("App rules", true);
    }

    @Override protected void onResume() {
        super.onResume();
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
        ui.add(body, ui.text("Rules cover the whole app. Choosing YouTube includes Shorts and other videos. "
                + "Calls and the lock screen always stay quiet.", 15, R.color.secondary_text), 16);

        ui.add(body, ui.heading("Browser scrolling"), 24);
        MaterialSwitch brave = new MaterialSwitch(this);
        brave.setText(R.string.brave_pages);
        brave.setMinHeight(ui.dp(56));
        brave.setTextSize(17);
        brave.setTextColor(getColor(R.color.ink));
        brave.setChecked(settings.bravePages());
        brave.setOnCheckedChangeListener((button, enabled) ->
                settings.prefs.edit().putBoolean(Settings.BRAVE_PAGES, enabled).apply());
        body.addView(brave);
        body.addView(ui.text("For Shorts on the web, allow Brave and turn on Scrolling. "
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
