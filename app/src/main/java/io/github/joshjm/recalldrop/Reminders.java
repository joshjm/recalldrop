package io.github.joshjm.recalldrop;

import android.content.Context;
import android.content.SharedPreferences;

import java.time.LocalTime;

/** Reminder bookkeeping is separate from review preferences: status updates must not reset a timer. */
final class Reminders {
    static final long COOLDOWN = 15 * 60_000L;
    static final long UNLOCK_WINDOW = 30_000L;
    static final String NOTIFY = "notify", ALERT = "alert", MINIMUM = "minimum",
            QUIET = "quiet", FROM = "from", TO = "to", SNOOZE = "snooze";
    private static final String NEXT_PROMPT = "next_prompt", DUE_SHOWN = "due_shown", ALERT_READY = "alert_ready";
    final SharedPreferences prefs;

    Reminders(Context context) {
        prefs = context.getSharedPreferences("reminders", Context.MODE_PRIVATE);
    }

    boolean notification() { return prefs.getBoolean(NOTIFY, false); }
    void setNotification(boolean enabled) {
        SharedPreferences.Editor edit = prefs.edit().putBoolean(NOTIFY, enabled).remove(ALERT_READY);
        if (!enabled) edit.putBoolean(ALERT, false);
        edit.apply();
    }

    boolean alert() { return prefs.getBoolean(ALERT, false); }
    int minimum() { return prefs.getInt(MINIMUM, 1); }
    boolean quietHours() { return prefs.getBoolean(QUIET, false); }
    int from() { return prefs.getInt(FROM, 22 * 60); }
    int to() { return prefs.getInt(TO, 7 * 60); }
    long snoozeUntil() { return prefs.getLong(SNOOZE, 0); }

    static boolean quiet(int minute, int from, int to) {
        return from < to ? minute >= from && minute < to : minute >= from || minute < to;
    }

    boolean muted() {
        return System.currentTimeMillis() < snoozeUntil()
                || (quietHours() && quiet(LocalTime.now().toSecondOfDay() / 60, from(), to()));
    }

    long nextPrompt() { return prefs.getLong(NEXT_PROMPT, 0); }
    boolean coolingDown() { return System.currentTimeMillis() < nextPrompt(); }

    long nextCheck(long nextCard, long now) {
        long delay = 300_000;
        if (nextCard > now) delay = Math.min(delay, nextCard - now);
        long gate = nextPrompt();
        if (!dueShown() && gate > now) delay = Math.min(delay, gate - now);
        return Math.max(1000, delay);
    }

    boolean dueShown() { return prefs.getBoolean(DUE_SHOWN, false); }

    void reviewed(boolean opening) {
        SharedPreferences.Editor edit = prefs.edit().putLong(NEXT_PROMPT, System.currentTimeMillis() + COOLDOWN);
        if (opening) edit.putBoolean(DUE_SHOWN, true);
        edit.apply();
    }

    void belowMinimum() {
        if (dueShown()) prefs.edit().remove(DUE_SHOWN).apply();
    }

    void newSource() {
        prefs.edit().remove(DUE_SHOWN).remove(ALERT_READY).apply();
    }

    // Initial counts and recovery from an unknown baseline are silent.
    boolean alertEdge(boolean ready) {
        boolean edge = ready && prefs.contains(ALERT_READY) && !prefs.getBoolean(ALERT_READY, false);
        if (!prefs.contains(ALERT_READY) || prefs.getBoolean(ALERT_READY, false) != ready) {
            prefs.edit().putBoolean(ALERT_READY, ready).apply();
        }
        return edge;
    }

    record Prompt(boolean dueEdge, long unlockUntil, long nextPrompt, int minimum) {
        // Only the cooldown survives process restarts; unlock expiry uses monotonic time.
        Trace.Trigger trigger(int ready, boolean muted, long now, long elapsed) {
            if (muted || now < nextPrompt || ready < minimum) return null;
            if (unlockUntil > elapsed) return Trace.Trigger.UNLOCK;
            return dueEdge ? Trace.Trigger.WHEN_DUE : null;
        }
    }
}
