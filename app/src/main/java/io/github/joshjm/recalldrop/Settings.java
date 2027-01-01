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
            EXCLUDED = "excluded", MEDIA = "media", AUTOPLAY = "autoplay";
    static final int[] SECONDS = {0, 15, 60, 300, 600, 900, 1800, 3600};
    static final String[] TIMES = {"Off", "15 seconds", "1 minute", "5 minutes", "10 minutes",
            "15 minutes", "30 minutes", "1 hour"};
    static final int[] SCROLLS = {0, 1, 5, 10, 20, 50, 100};

    final SharedPreferences prefs;
    private final Context context;

    Settings(Context context) {
        this.context = context;
        prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE);
    }

    int source() { return prefs.getInt(SOURCE, Card.SAMPLE); }
    int timer() { return prefs.getInt(TIMER, 4); }
    int scroll() { return prefs.getInt(SCROLL, 0); }
    boolean running() { return prefs.getBoolean(RUNNING, false); }
    boolean autoplay() { return prefs.getBoolean(AUTOPLAY, true); }
    Set<String> excluded() { return prefs.getStringSet(EXCLUDED, Collections.emptySet()); }
    String media() { return prefs.getString(MEDIA, null); }

    void setRunning(boolean running) { prefs.edit().putBoolean(RUNNING, running).apply(); }

    boolean needsPhoneAccess() {
        return context.getPackageManager().hasSystemFeature(PackageManager.FEATURE_TELEPHONY)
                && context.checkSelfPermission(Manifest.permission.READ_PHONE_STATE) != PackageManager.PERMISSION_GRANTED;
    }

    boolean interrupted() {
        if (!context.getSystemService(PowerManager.class).isInteractive()
                || context.getSystemService(KeyguardManager.class).isKeyguardLocked()) return true;
        return context.getSystemService(AudioManager.class).getMode() != AudioManager.MODE_NORMAL || inCall();
    }

    boolean inCall() {
        TelecomManager calls = context.getSystemService(TelecomManager.class);
        return calls != null && context.checkSelfPermission(Manifest.permission.READ_PHONE_STATE)
                == PackageManager.PERMISSION_GRANTED && calls.isInCall();
    }
}
