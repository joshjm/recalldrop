package io.github.joshjm.recalldrop;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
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
    private static final int PANE_CHANGE = AccessibilityEventCompat.CONTENT_CHANGE_TYPE_PANE_APPEARED
            | AccessibilityEventCompat.CONTENT_CHANGE_TYPE_PANE_DISAPPEARED;
    private Settings settings;
    private AppRules rules;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final SharedPreferences.OnSharedPreferenceChangeListener changes = (prefs, key) -> {
        if (Settings.RUNNING.equals(key) || Settings.SOURCE.equals(key)) loadFailed = false;
        if (Settings.SELECTED_ONLY.equals(key) || Settings.SELECTED.equals(key)
                || Settings.EXCLUDED.equals(key) || Settings.QUIET.equals(key)) rules = settings.appRules();
        if (Settings.RAMP.equals(key) || Settings.SCROLL.equals(key) || Settings.CUSTOM_SCROLLS.equals(key)
                || Settings.RUNNING.equals(key)) {
            restartSession();
        }
        reset();
    };
    private final BroadcastReceiver interruptions = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            if (Intent.ACTION_SCREEN_OFF.equals(intent.getAction())) foreground = null;
            restartSession();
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
    private String foreground;
    private Pane pane = Pane.NONE;
    private Review review;
    private final ScrollCounter scrolls = new ScrollCounter();
    private final BravePages brave = new BravePages();
    private final KeyboardWindow keyboard = new KeyboardWindow();
    private boolean watchingBrave;
    private int generation;
    private boolean loading;
    private boolean loadFailed;
    private boolean connected;
    private boolean timerArmed;
    private final Runnable afterScroll = this::dispatchScroll;
    private final Runnable timer = () -> trigger(1);

    @Override protected void onServiceConnected() {
        if (connected) return;
        connected = true;
        settings = new Settings(this);
        rules = settings.appRules();
        watchingBrave = (getServiceInfo().eventTypes & AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED) != 0;
        settings.prefs.registerOnSharedPreferenceChangeListener(changes);
        IntentFilter filter = new IntentFilter(Intent.ACTION_SCREEN_OFF);
        filter.addAction(Intent.ACTION_USER_PRESENT);
        filter.addAction(TelephonyManager.ACTION_PHONE_STATE_CHANGED);
        ContextCompat.registerReceiver(this, interruptions, filter, ContextCompat.RECEIVER_EXPORTED);
        restartSession();
        reset();
    }

    private void restartSession() {
        scrolls.startSession(settings.ramp());
    }

    private boolean braveEnabled() {
        return BravePages.PACKAGE.equals(foreground) && settings.bravePages() && settings.interval(false) > 0;
    }

    private void updateBraveEvents() {
        boolean watch = connected && !loading && review == null && braveEnabled() && allowed();
        if (watch == watchingBrave) return;
        brave.reset();
        watchingBrave = watch;
        if (!connected) return;
        AccessibilityServiceInfo info = getServiceInfo();
        if (watch) info.eventTypes |= AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED;
        else info.eventTypes &= ~AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED;
        setServiceInfo(info);
    }

    private boolean eligibleApp() {
        return connected && settings.running() && foreground != null && pane == Pane.NONE
                && !foreground.equals(getPackageName()) && !foreground.equals(SYSTEM_UI)
                && !foreground.equals("com.android.documentsui") && !foreground.equals("com.google.android.documentsui")
                && !foreground.equals("android") && !foreground.endsWith(".permissioncontroller")
                && rules.allows(foreground)
                && !(keyboard.visible() && braveEnabled())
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
            brave.reset();
            String type = String.valueOf(event.getClassName());
            if (review != null && getPackageName().equals(app) && "android.app.Dialog".equals(type)) return;
            if (SYSTEM_UI.equals(app) && !event.isFullScreen() && VOLUME_DIALOG.equals(type) && allowed()) return;
            // Keyboard panels belong to the host session, not to the keyboard's own activities.
            if (isInputMethod(app)) {
                boolean wasVisible = keyboard.visible();
                if (!keyboard.handle(type, event.getContentChangeTypes(), event.isFullScreen())) {
                    foreground = null;
                    reset();
                } else if (braveEnabled() && keyboard.visible() != wasVisible) reset();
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
                scrolls.reset(SystemClock.uptimeMillis());
                handler.removeCallbacks(afterScroll);
                foreground = app;
                keyboard.clear();
            } else if (!systemPane && review == null && !loading
                    && (event.isFullScreen() || (event.getContentChangeTypes() & PANE_CHANGE) != 0)) {
                scrolls.navigate(event.getEventTime());
            }
            if (!allowed()) {
                if (settings.interrupted()) restartSession();
                reset();
            } else if (!loading && review == null && !timerArmed) schedule();
            else updateBraveEvents();
        } else if (app != null && app.equals(foreground) && review == null && !loading) {
            int threshold = settings.interval(false);
            if (threshold == 0) return;
            long time = event.getEventTime();
            if (event.getEventType() == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED) {
                if (!watchingBrave || !BravePages.PACKAGE.equals(app)) return;
                if (brave.accept(time, String.valueOf(event.getClassName()), event.getContentChangeTypes())
                        && allowed() && scrolls.accept(time, threshold, -1)) dispatchScroll();
                return;
            }
            boolean pager = ScrollCounter.isPager(String.valueOf(event.getClassName()));
            int page = ScrollCounter.pageIndex(pager, event.getCurrentItemIndex(), event.getFromIndex(),
                    event.getToIndex(), event.getItemCount());
            boolean pageSelected = event.getEventType() == AccessibilityEvent.TYPE_VIEW_SELECTED && pager && page >= 0;
            if (event.getEventType() != AccessibilityEvent.TYPE_VIEW_SCROLLED && !pageSelected) return;
            if (!eligibleApp()) return;
            if (settings.interrupted()) {
                restartSession();
                reset();
                return;
            }
            boolean possibleLayout = !pager && (Build.VERSION.SDK_INT < Build.VERSION_CODES.P
                    || (noMovement(event.getScrollDeltaY()) && noMovement(event.getScrollDeltaX())));
            if (possibleLayout) {
                // A new list can report its first layout just before the window change.
                // Keep the original event time so navigation can discard it.
                handler.postAtTime(() -> {
                    if (review == null && !loading && app.equals(foreground) && allowed()
                            && scrolls.accept(time, threshold, page, true)) dispatchScroll();
                }, ScrollCounter.confirmLayoutAt(time));
            } else if (scrolls.accept(time, threshold, page)) dispatchScroll();
        }
    }

    private static boolean noMovement(int delta) {
        return delta == 0 || delta == -1;
    }

    private void dispatchScroll() {
        long delay = scrolls.delay(SystemClock.uptimeMillis());
        if (delay > 0) handler.postDelayed(afterScroll, delay);
        else trigger(scrolls.cards());
    }

    private void schedule() {
        updateBraveEvents();
        handler.removeCallbacks(timer);
        timerArmed = false;
        int seconds = settings.interval(true);
        // PHONE_STATE can report idle before audio returns to normal. Arm the
        // timer now; trigger() still checks calls and lock state before showing.
        if (seconds > 0 && eligibleApp()) {
            timerArmed = true;
            handler.postDelayed(timer, seconds * 1000L);
        }
    }

    private void reset() {
        brave.reset();
        handler.removeCallbacks(afterScroll);
        if (!connected || !settings.running()) foreground = null;
        generation++;
        loading = false;
        scrolls.suspend();
        scrolls.reset(SystemClock.uptimeMillis());
        if (review != null) review.dismiss();
        schedule();
    }

    private void trigger(int limit) {
        timerArmed = false;
        handler.removeCallbacksAndMessages(null);
        scrolls.resetCount(SystemClock.uptimeMillis());
        if (!allowed() || review != null || loading) {
            if (settings.interrupted()) restartSession();
            schedule();
            return;
        }
        scrolls.suspend();
        loading = true;
        updateBraveEvents();
        int request = ++generation;
        int source = settings.source();
        Decks.run(this, db -> db.next(source), card -> {
            if (generation != request) return;
            loading = false;
            loadFailed = false;
            if (card == null || !allowed()) {
                schedule();
                return;
            }
            Context theme = new ContextThemeWrapper(this, R.style.Theme_RecallDrop);
            review = new Review(theme, card, true, limit, this::allowed, () -> {
                review = null;
                long now = SystemClock.uptimeMillis();
                scrolls.resetCount(now);
                if (settings.interrupted()) restartSession();
                else if (eligibleApp()) scrolls.resume(now);
                schedule();
            }, message -> deckError(source, message));
            try {
                review.show();
            } catch (WindowManager.BadTokenException e) {
                review = null;
                pauseWithError("Cannot show cards. Reconnect RecallDrop in Accessibility.");
            }
        }, message -> {
            if (request != generation) return;
            loading = false;
            if (!loadFailed) deckError(source, message);
            loadFailed = true;
            schedule();
        });
    }

    private void deckError(int source, String message) {
        if (source != Card.ANKI || checkSelfPermission(Anki.PERMISSION) != PackageManager.PERMISSION_GRANTED) {
            pauseWithError(message);
            return;
        }
        // Never repeat an uncertain grade. The next ordinary trigger reads a fresh due card.
        Toast.makeText(this, message + " Will check again next review.", Toast.LENGTH_LONG).show();
    }

    private void pauseWithError(String message) {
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
