package io.github.joshjm.recalldrop;

import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.ArrayAdapter;
import android.widget.CheckedTextView;
import android.widget.ListView;
import android.widget.TextView;

import androidx.appcompat.widget.SearchView;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class AppListActivity extends Page {
    static final String LIST = "list";
    private SearchView search;
    private ListView list;
    private TextView empty;

    private record App(String id, String label) {
        @Override public String toString() { return label; }
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        String key = getIntent().getStringExtra(LIST);
        AppRules rules = settings.appRules();
        String hint;
        Set<String> checked;
        switch (key) {
            case Settings.SELECTED -> {
                page("Selected apps", false);
                hint = "Allow pop-ups here in Selected apps only mode. Always quiet takes priority.";
                checked = new HashSet<>(rules.selected());
            }
            case Settings.EXCLUDED -> {
                page("Global exclusions", false);
                hint = "Hide pop-ups here in Global mode.";
                checked = new HashSet<>(rules.excluded());
            }
            case Settings.QUIET -> {
                page("Always quiet", false);
                hint = "Never interrupt these apps. Messenger, WhatsApp and your phone app start checked when available.";
                checked = new HashSet<>(rules.quiet());
            }
            default -> throw new IllegalArgumentException("Unknown app list");
        }
        search = new SearchView(this);
        search.setIconifiedByDefault(false);
        search.setImeOptions(EditorInfo.IME_ACTION_SEARCH | EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        search.setQueryHint("Find an app");
        if (state != null) search.setQuery(state.getString("query"), false);
        body.addView(search);
        list = new ListView(this);
        list.setChoiceMode(ListView.CHOICE_MODE_MULTIPLE);
        TextView help = ui.text(hint, 15, R.color.secondary_text);
        help.setPaddingRelative(0, ui.dp(12), ui.dp(8), ui.dp(12));
        list.addHeaderView(help, null, false);
        body.addView(list);
        empty = ui.text("Loading apps…", 16, R.color.secondary_text);
        ui.add(body, empty, 16);
        list.setEmptyView(empty);
        Decks.run(this, db -> apps(), apps -> {
            if (isFinishing() || isDestroyed()) return;
            apps.sort(Comparator.comparing(app -> !checked.contains(app.id())));
            ArrayAdapter<App> adapter = new ArrayAdapter<>(this, android.R.layout.simple_list_item_multiple_choice) {
                @Override public View getView(int position, View convertView, ViewGroup parent) {
                    CheckedTextView label = (CheckedTextView) super.getView(position, convertView, parent);
                    label.setSingleLine(false);
                    label.getLayoutParams().height = ViewGroup.LayoutParams.WRAP_CONTENT;
                    label.setMinHeight(ui.dp(56));
                    label.setPaddingRelative(label.getPaddingStart(), ui.dp(6), ui.dp(16), ui.dp(6));
                    if (Settings.SELECTED.equals(key) && rules.quiet().contains(getItem(position).id())) {
                        label.append(" · Always quiet");
                    }
                    return label;
                }
            };
            list.setAdapter(adapter);
            SearchView.OnQueryTextListener filter = new SearchView.OnQueryTextListener() {
                @Override public boolean onQueryTextSubmit(String text) {
                    search.clearFocus();
                    return true;
                }

                @Override public boolean onQueryTextChange(String text) {
                    String query = text.trim().toLowerCase(Locale.ROOT);
                    list.clearChoices();
                    adapter.setNotifyOnChange(false);
                    adapter.clear();
                    for (App app : apps) {
                        if (app.label().toLowerCase(Locale.ROOT).contains(query)) adapter.add(app);
                    }
                    adapter.notifyDataSetChanged();
                    for (int i = 0; i < adapter.getCount(); i++) {
                        list.setItemChecked(i + 1, checked.contains(adapter.getItem(i).id()));
                    }
                    list.setSelection(query.isEmpty() ? 0 : 1);
                    empty.setText(apps.isEmpty() ? "No apps available." : "No matching apps.");
                    return true;
                }
            };
            search.setOnQueryTextListener(filter);
            filter.onQueryTextChange(search.getQuery().toString());
            list.setOnItemClickListener((parent, view, position, id) -> {
                String name = adapter.getItem(position - 1).id();
                if (list.isItemChecked(position)) checked.add(name);
                else checked.remove(name);
                settings.prefs.edit().putStringSet(key, new HashSet<>(checked)).apply();
            });
        }, empty::setText);
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        state.putString("query", search.getQuery().toString());
        super.onSaveInstanceState(state);
    }

    private List<App> apps() {
        PackageManager pm = getPackageManager();
        Intent intent = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        Map<String, App> unique = new HashMap<>();
        for (ResolveInfo info : pm.queryIntentActivities(intent, 0)) {
            String id = info.activityInfo.packageName;
            if (!id.equals(getPackageName())) unique.put(id, new App(id, info.loadLabel(pm).toString()));
        }
        List<App> apps = new ArrayList<>(unique.values());
        apps.sort(Comparator.comparing(App::label, String.CASE_INSENSITIVE_ORDER));
        return apps;
    }
}
