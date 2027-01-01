package io.github.joshjm.recalldrop;

import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.ListView;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class ExclusionsActivity extends Page {
    private record App(String id, String label) {
        @Override public String toString() { return label; }
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        page("Excluded apps", false);
        body.addView(ui.text("Checked apps never show cards or play audio. Calls and the lock screen are always excluded.",
                16, R.color.secondary_text));
        ListView list = new ListView(this);
        list.setChoiceMode(ListView.CHOICE_MODE_MULTIPLE);
        ui.add(body, list, 18);
        Set<String> excluded = new HashSet<>(settings.excluded());
        Decks.run(this, db -> apps(), apps -> {
            list.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_list_item_multiple_choice, apps));
            for (int i = 0; i < apps.size(); i++) list.setItemChecked(i, excluded.contains(apps.get(i).id()));
            list.setOnItemClickListener((parent, view, position, id) -> {
                String name = apps.get(position).id();
                if (list.isItemChecked(position)) excluded.add(name);
                else excluded.remove(name);
                settings.prefs.edit().putStringSet(Settings.EXCLUDED, new HashSet<>(excluded)).apply();
            });
        }, this::message);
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
