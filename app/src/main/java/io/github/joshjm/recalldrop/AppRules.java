package io.github.joshjm.recalldrop;

import java.util.HashSet;
import java.util.Set;

record AppRules(boolean selectedOnly, Set<String> selected, Set<String> excluded, Set<String> quiet) {
    static Set<String> defaultQuiet(String dialer) {
        Set<String> apps = new HashSet<>();
        apps.add("com.facebook.orca");
        apps.add("com.whatsapp");
        if (dialer != null && !dialer.isEmpty()) apps.add(dialer);
        return apps;
    }

    boolean allows(String app) {
        return app != null && !quiet.contains(app)
                && (selectedOnly ? selected.contains(app) : !excluded.contains(app));
    }

    boolean emptySelection() {
        return selectedOnly && selected.stream().noneMatch(this::allows);
    }

    String summary() {
        if (!selectedOnly) return excluded.isEmpty() ? "Global" : "Global · " + excluded.size() + " excluded";
        long count = selected.stream().filter(this::allows).count();
        return "Selected apps only · " + (count == 0 ? "No pop-ups" : count + " allowed");
    }
}
