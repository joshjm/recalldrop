package io.github.joshjm.recalldrop;

import android.accessibilityservice.AccessibilityService;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.telephony.TelephonyManager;
import android.view.ContextThemeWrapper;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.widget.Toast;

import androidx.core.content.ContextCompat;
import androidx.core.view.accessibility.AccessibilityEventCompat;

import java.util.Objects;

public final class DropService extends AccessibilityService {
    private enum Pane { NONE, SYSTEM, CALL }

    private static final String SYSTEM_UI = "com.android.systemui";
    private static final String VOLUME_DIALOG = "com.android.systemui.volume.VolumeDialogImpl$CustomDialog";
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final SharedPreferences.OnSharedPreferenceChangeListener changes = (prefs, key) -> reset();
    private final BroadcastReceiver interruptions = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            if (Intent.ACTION_SCREEN_OFF.equals(intent.getAction())) foreground = null;
            // Android 16 may never send PANE_DISAPPEARED for the call banner.
            // Only release that banner, and keep blocking an expanded notification shade.
            if (pane == Pane.CALL && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                    && TelephonyManager.ACTION_PHONE_STATE_CHANGED.equals(intent.getAction())
                    && TelephonyManager.EXTRA_STATE_IDLE.equals(intent.getStringExtra(TelephonyManager.EXTRA_STATE))) {
                boolean shadeOpen = getSystemActions().stream()
                        .anyMatch(action -> action.getId() == GLOBAL_ACTION_DISMISS_NOTIFICATION_SHADE);
                pane = shadeOpen ? Pane.SYSTEM : Pane.NONE;
            }
            reset();
        }
    };
    private Settings settings;
    private String foreground;
    private Pane pane = Pane.NONE;
    private Review review;
    private long lastScroll;
    private int scrolls;
    private int generation;
    private boolean loading;
    private boolean connected;
    private boolean timerArmed;
    private final Runnable afterScroll = this::trigger;

    @Override protected void onServiceConnected() {
        if (connected) return;
        connected = true;
        settings = new Settings(this);
        settings.prefs.registerOnSharedPreferenceChangeListener(changes);
        IntentFilter filter = new IntentFilter(Intent.ACTION_SCREEN_OFF);
        filter.addAction(Intent.ACTION_USER_PRESENT);
        filter.addAction(TelephonyManager.ACTION_PHONE_STATE_CHANGED);
        ContextCompat.registerReceiver(this, interruptions, filter, ContextCompat.RECEIVER_EXPORTED);
        reset();
    }

    private boolean eligibleApp() {
        return connected && settings.running() && foreground != null && pane == Pane.NONE
                && !foreground.equals(getPackageName()) && !foreground.equals(SYSTEM_UI)
                && !foreground.equals("com.android.documentsui") && !foreground.equals("com.google.android.documentsui")
                && !foreground.equals("android") && !foreground.endsWith(".permissioncontroller")
                && !settings.excluded().contains(foreground)
                && !settings.needsPhoneAccess();
    }

    private boolean allowed() {
        return eligibleApp() && !settings.interrupted();
    }

    private boolean isInputMethod(String app) {
        if (app == null) return false;
        String id = android.provider.Settings.Secure.getString(getContentResolver(),
                android.provider.Settings.Secure.DEFAULT_INPUT_METHOD);
        ComponentName ime = id == null ? null : ComponentName.unflattenFromString(id);
        return ime != null && app.equals(ime.getPackageName());
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent event) {
        if (!connected || !settings.running()) return;
        String app = event.getPackageName() == null ? null : event.getPackageName().toString();
        if (event.getEventType() == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            String type = String.valueOf(event.getClassName());
            if (review != null && getPackageName().equals(app) && "android.app.Dialog".equals(type)) return;
            if (SYSTEM_UI.equals(app) && !event.isFullScreen() && VOLUME_DIALOG.equals(type) && allowed()) return;
            // Both the IME window and its closing View event belong to the host app's session.
            if (isInputMethod(app)) {
                if ("android.inputmethodservice.SoftInputWindow".equals(type)
                        || (!event.isFullScreen() && "android.view.View".equals(type))) return;
                foreground = null;
                reset();
                return;
            }
            // A call banner or a departing lock-screen pane is not an app switch.
            boolean systemPane = SYSTEM_UI.equals(app) && !event.isFullScreen();
            if (!systemPane || (event.getContentChangeTypes()
                    & AccessibilityEventCompat.CONTENT_CHANGE_TYPE_PANE_DISAPPEARED) != 0) {
                pane = Pane.NONE;
            } else if (pane == Pane.NONE) {
                pane = settings.inCall() ? Pane.CALL : Pane.SYSTEM;
            }
            if (!systemPane && !Objects.equals(app, foreground)) {
                // Opening a list can emit layout scrolls before the user touches it.
                lastScroll = SystemClock.elapsedRealtime();
                handler.removeCallbacks(afterScroll);
                foreground = app;
            }
            if (!allowed()) reset();
            else if (!loading && review == null && !timerArmed) schedule();
        } else if (event.getEventType() == AccessibilityEvent.TYPE_VIEW_SCROLLED
                && settings.scroll() != 0 && app != null && app.equals(foreground)
                && review == null && !loading && allowed()) {
            long now = SystemClock.elapsedRealtime();
            if (now - lastScroll >= 800) scrolls++;
            lastScroll = now;
            if (scrolls >= Settings.SCROLLS[settings.scroll()]) {
                // Let the gesture finish before showing a touchable window.
                handler.removeCallbacks(afterScroll);
                handler.postDelayed(afterScroll, 350);
            }
        }
    }

    private void schedule() {
        handler.removeCallbacksAndMessages(null);
        timerArmed = false;
        int seconds = Settings.SECONDS[settings.timer()];
        // PHONE_STATE can report idle before audio returns to normal. Arm the
        // timer now; trigger() still checks calls and lock state before showing.
        if (seconds > 0 && eligibleApp()) {
            timerArmed = true;
            handler.postDelayed(this::trigger, seconds * 1000L);
        }
    }

    private void reset() {
        if (!connected || !settings.running()) foreground = null;
        generation++;
        loading = false;
        scrolls = 0;
        if (review != null) review.dismiss();
        schedule();
    }

    private void trigger() {
        timerArmed = false;
        handler.removeCallbacksAndMessages(null);
        scrolls = 0;
        if (!allowed() || review != null || loading) {
            schedule();
            return;
        }
        loading = true;
        int request = ++generation;
        int source = settings.source();
        Decks.run(this, db -> db.next(source), card -> {
            if (generation != request) return;
            loading = false;
            if (card == null || !allowed()) {
                schedule();
                return;
            }
            Context theme = new ContextThemeWrapper(this, R.style.Theme_RecallDrop);
            review = new Review(theme, card, true, () -> {
                review = null;
                lastScroll = SystemClock.elapsedRealtime();
                schedule();
            }, this::error);
            try {
                review.show();
            } catch (WindowManager.BadTokenException e) {
                review = null;
                error("Cannot show cards. Reconnect RecallDrop in Accessibility.");
            }
        }, message -> {
            if (request == generation) {
                loading = false;
                error("Check your deck in RecallDrop. " + message);
            }
        });
    }

    private void error(String message) {
        settings.setRunning(false);
        Toast.makeText(this, "Reviews paused. " + message, Toast.LENGTH_LONG).show();
    }

    @Override public void onInterrupt() {
        if (connected) reset();
    }

    @Override public boolean onUnbind(Intent intent) {
        if (connected) {
            connected = false;
            settings.prefs.unregisterOnSharedPreferenceChangeListener(changes);
            unregisterReceiver(interruptions);
            reset();
        }
        return super.onUnbind(intent);
    }
}
