package io.github.joshjm.recalldrop;

import android.content.Context;
import android.content.SharedPreferences;

/** App-specific choices are separate from both Pause and the study notification's snooze. */
final class AppSnooze {
    static final long UNTIL_SCROLL = -1;
    static final long DURATION = 30 * 60_000L;
    private final SharedPreferences prefs;

    AppSnooze(Context context) {
        prefs = context.getSharedPreferences("app_snoozes", Context.MODE_PRIVATE);
    }

    void start(String app, boolean untilScroll) {
        prefs.edit().putLong(app, untilScroll ? UNTIL_SCROLL : System.currentTimeMillis() + DURATION).apply();
    }

    long until(String app) {
        if (app == null) return 0;
        long until = prefs.getLong(app, 0);
        if (until > 0 && until <= System.currentTimeMillis()) {
            prefs.edit().remove(app).apply();
            return 0;
        }
        return until;
    }

    int count() {
        int count = 0;
        for (String app : prefs.getAll().keySet()) if (until(app) != 0) count++;
        return count;
    }

    void end(String app) { prefs.edit().remove(app).apply(); }
    void endAll() { prefs.edit().clear().apply(); }

    static final class Gesture {
        private long last;
        private long first;
        private int frames;

        void settle(long now) {
            last = now;
            frames = 0;
        }

        // Lists without deltas also report single layout restores. Require a
        // fresh burst after quiet, then wait for its last frame before waking.
        boolean accept(long time, long now, boolean movement) {
            if (time <= last || time > now || now - time > 500) return false;
            long gap = time - last;
            last = time;
            if (gap >= 750) {
                first = time;
                frames = 1;
            } else if (gap > 250) {
                frames = 0;
            } else if (frames > 0) frames++;
            return frames > 0 && (movement || (frames >= 3 && time - first >= 70));
        }
    }
}
