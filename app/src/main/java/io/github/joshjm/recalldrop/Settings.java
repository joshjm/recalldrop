package io.github.joshjm.recalldrop;

import android.Manifest;
import android.app.KeyguardManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.media.AudioManager;
import android.os.PowerManager;
import android.telecom.TelecomManager;

import java.util.Collections;
import java.util.Set;

final class Settings {
    static final String RUNNING = "running", SOURCE = "source", TIMER = "timer", SCROLL = "scroll",
            EXCLUDED = "excluded", MEDIA = "media", AUTOPLAY = "autoplay", PAUSE_MEDIA = "pause_media";
    static final String SELECTED_ONLY = "selected_only", SELECTED = "selected", QUIET = "quiet";
    static final String BRAVE_PAGES = "brave_pages";
    static final String SHORTS_ONLY = "shorts_only";
    static final String WHEN_DUE = "when_due", ON_UNLOCK = "on_unlock";
    private static final String CUSTOM_SECONDS = "custom_seconds";
    static final String CUSTOM_SCROLLS = "custom_scrolls";
    static final String RAMP = "scroll_ramp";
    static final int CUSTOM = -1;
    static final int[] SECONDS = {0, 15, 60, 300, 600, 900, 1800, 3600};
    static final int[] SCROLLS = {0, 1, 5, 10, 20, 50, 100};

    final SharedPreferences prefs;
    private final Context context;

    Settings(Context context) {
        this.context = context;
        prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE);
    }

    int source() { return prefs.getInt(SOURCE, Card.SAMPLE); }
    int selection(boolean timer) { return prefs.getInt(timer ? TIMER : SCROLL, timer ? 4 : 0); }

    int interval(boolean timer) {
        int index = selection(timer);
        if (index == CUSTOM) return prefs.getInt(timer ? CUSTOM_SECONDS : CUSTOM_SCROLLS, 0);
        return (timer ? SECONDS : SCROLLS)[index];
    }

    void setInterval(boolean timer, int index, int customValue) {
        // Keep the original keys as preset indexes. A custom value lives in its own key.
        SharedPreferences.Editor edit = prefs.edit().putInt(timer ? TIMER : SCROLL, index);
        if (index == CUSTOM) edit.putInt(timer ? CUSTOM_SECONDS : CUSTOM_SCROLLS, customValue);
        if (index == 0 && !hasTriggers(interval(!timer), 0, whenDue(), onUnlock())) edit.putBoolean(RUNNING, false);
        edit.apply();
    }

    boolean whenDue() { return prefs.getBoolean(WHEN_DUE, false); }
    boolean onUnlock() { return prefs.getBoolean(ON_UNLOCK, false); }
    boolean hasTriggers() { return hasTriggers(interval(true), interval(false), whenDue(), onUnlock()); }

    static boolean hasTriggers(int timer, int scrolls, boolean due, boolean unlock) {
        return timer > 0 || scrolls > 0 || due || unlock;
    }

    void setPrompt(String key, boolean enabled) {
        SharedPreferences.Editor edit = prefs.edit().putBoolean(key, enabled);
        boolean due = key.equals(WHEN_DUE) ? enabled : whenDue();
        boolean unlock = key.equals(ON_UNLOCK) ? enabled : onUnlock();
        if (!hasTriggers(interval(true), interval(false), due, unlock)) edit.putBoolean(RUNNING, false);
        edit.apply();
    }

    boolean running() { return prefs.getBoolean(RUNNING, false); }
    boolean autoplay() { return prefs.getBoolean(AUTOPLAY, true); }
    boolean pauseMedia() { return prefs.getBoolean(PAUSE_MEDIA, true); }
    boolean bravePages() { return prefs.getBoolean(BRAVE_PAGES, false); }
    boolean shortsOnly() { return prefs.getBoolean(SHORTS_ONLY, false); }
    ScrollRamp.Mode ramp() {
        return ScrollRamp.Mode.valueOf(prefs.getString(RAMP, ScrollRamp.Mode.OFF.name()));
    }

    AppRules appRules() {
        Set<String> quiet = prefs.getStringSet(QUIET, null);
        if (quiet == null) {
            TelecomManager calls = context.getSystemService(TelecomManager.class);
            quiet = AppRules.defaultQuiet(calls == null ? null : calls.getDefaultDialerPackage());
        }
        return new AppRules(prefs.getBoolean(SELECTED_ONLY, false),
                prefs.getStringSet(SELECTED, Collections.emptySet()),
                prefs.getStringSet(EXCLUDED, Collections.emptySet()), quiet);
    }

    String media() { return prefs.getString(MEDIA, null); }

    void setRunning(boolean running) { prefs.edit().putBoolean(RUNNING, running).apply(); }

    boolean needsPhoneAccess() {
        return context.getPackageManager().hasSystemFeature(PackageManager.FEATURE_TELEPHONY)
                && context.checkSelfPermission(Manifest.permission.READ_PHONE_STATE) != PackageManager.PERMISSION_GRANTED;
    }

    boolean interrupted() {
        return interruption() != Trace.Reason.ELIGIBLE;
    }

    Trace.Reason interruption() {
        if (!context.getSystemService(PowerManager.class).isInteractive()
                || context.getSystemService(KeyguardManager.class).isKeyguardLocked()) return Trace.Reason.LOCKED;
        if (context.getSystemService(AudioManager.class).getMode() != AudioManager.MODE_NORMAL) return Trace.Reason.AUDIO_MODE;
        return inCall() ? Trace.Reason.CALL : Trace.Reason.ELIGIBLE;
    }

    boolean inCall() {
        TelecomManager calls = context.getSystemService(TelecomManager.class);
        return calls != null && context.checkSelfPermission(Manifest.permission.READ_PHONE_STATE)
                == PackageManager.PERMISSION_GRANTED && calls.isInCall();
    }
}
