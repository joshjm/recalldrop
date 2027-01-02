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
import android.media.AudioManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.telephony.TelephonyManager;
import android.view.ContextThemeWrapper;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.widget.Toast;

import androidx.annotation.RequiresApi;
import androidx.core.content.ContextCompat;
import androidx.core.view.accessibility.AccessibilityEventCompat;

import java.util.Objects;

import static io.github.joshjm.recalldrop.Diagnostics.trace;
import static io.github.joshjm.recalldrop.Trace.Event;
import static io.github.joshjm.recalldrop.Trace.Reason;
import static io.github.joshjm.recalldrop.Trace.Signal;
import static io.github.joshjm.recalldrop.Trace.Trigger;

public final class DropService extends AccessibilityService {
    private enum Pane { NONE, SYSTEM, CALL, SHADE }
    private enum Shade { UNKNOWN, CLOSED, OPEN }

    private static final String SYSTEM_UI = "com.android.systemui";
    private static final String VOLUME_DIALOG = "com.android.systemui.volume.VolumeDialogImpl$CustomDialog";
    private static final String NEW_VOLUME_DIALOG = "com.android.systemui.volume.dialog.VolumeDialog";
    private static final int PANE_CHANGE = AccessibilityEventCompat.CONTENT_CHANGE_TYPE_PANE_APPEARED
            | AccessibilityEventCompat.CONTENT_CHANGE_TYPE_PANE_DISAPPEARED;
    private Settings settings;
    private Reminders reminders;
    private AppSnooze snoozes;
    private final AppSnooze.Gesture wakeGesture = new AppSnooze.Gesture();
    private long snoozedUntil;
    private final Runnable endSnooze = () -> reset(Reason.APP_SNOOZE);
    private final Runnable wakeAfterScroll = this::wakeAfterScroll;
    private long unlockUntil;
    private int probeGeneration;
    private boolean probePending;
    private final Runnable probe = this::checkReminders;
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
        Diagnostics.settingsChanged(settings);
        reset(Reason.SETTINGS);
    };
    private final BroadcastReceiver interruptions = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            boolean unlocked = Intent.ACTION_USER_PRESENT.equals(intent.getAction());
            if (Intent.ACTION_SCREEN_OFF.equals(intent.getAction())) foreground = null;
            unlockUntil = unlocked && settings.running() && settings.onUnlock()
                    ? SystemClock.elapsedRealtime() + Reminders.UNLOCK_WINDOW : 0;
            restartSession();
            // Android 16 may never send PANE_DISAPPEARED for the call banner.
            // Only release that banner, and keep blocking an expanded notification shade.
            if (pane == Pane.CALL && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                    && TelephonyManager.ACTION_PHONE_STATE_CHANGED.equals(intent.getAction())
                    && TelephonyManager.EXTRA_STATE_IDLE.equals(intent.getStringExtra(TelephonyManager.EXTRA_STATE))) {
                pane = shade() == Shade.OPEN ? Pane.SHADE : Pane.NONE;
            }
            reset(Intent.ACTION_SCREEN_OFF.equals(intent.getAction()) ? Reason.LOCKED :
                    Intent.ACTION_USER_PRESENT.equals(intent.getAction()) ? Reason.UNLOCK : Reason.CALL);
        }
    };
    private String foreground;
    private Pane pane = Pane.NONE;
    private final PaneRecovery recovery = new PaneRecovery();
    private Review review;
    private String activityHost;
    private final ScrollCounter scrolls = new ScrollCounter();
    private final BravePages brave = new BravePages();
    private final KeyboardWindow keyboard = new KeyboardWindow();
    private final Runnable checkKeyboard = this::verifyKeyboard;
    private int keyboardChecks;
    private boolean watchingBrave;
    private Runnable cancelModeListener;
    private int generation;
    private boolean loading;
    private boolean loadFailed;
    private boolean connected;
    private boolean timerArmed;
    private long checkingUntil;
    private final Runnable checkPane = this::verifyPane;
    private final Runnable afterScroll = this::dispatchScroll;
    private final Runnable timer = () -> trigger(Trigger.TIMER, 1);

    @Override protected void onServiceConnected() {
        if (connected) return;
        connected = true;
        Diagnostics.service(true);
        settings = new Settings(this);
        reminders = new Reminders(this);
        snoozes = new AppSnooze(this);
        StudyNotification.foregroundCheck(() -> !settings.running() || (allowed() && review == null
                && !loading && checkingUntil == 0));
        if (reminders.notification()) StudyNotification.configure(this);
        rules = settings.appRules();
        watchingBrave = (getServiceInfo().eventTypes & AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED) != 0;
        settings.prefs.registerOnSharedPreferenceChangeListener(changes);
        IntentFilter filter = new IntentFilter(Intent.ACTION_SCREEN_OFF);
        filter.addAction(Intent.ACTION_USER_PRESENT);
        filter.addAction(TelephonyManager.ACTION_PHONE_STATE_CHANGED);
        ContextCompat.registerReceiver(this, interruptions, filter, ContextCompat.RECEIVER_EXPORTED);
        restartSession();
        reset(Reason.SERVICE);
    }

    private void restartSession() {
        trace().event(Event.RAMP_RESET);
        scrolls.startSession(settings.ramp());
    }

    private boolean shortsOnly() {
        return BravePages.PACKAGE.equals(foreground) && settings.shortsOnly();
    }

    boolean canCheckShorts() {
        return shortsOnly() && review == null && snoozedUntil <= 0 && settings.interval(false) > 0
                && checkingUntil == 0 && allowed() && shade() != Shade.OPEN && !detectKeyboard();
    }

    void shortChanged(long time) {
        if (loading) shortInterrupted();
        if (!consumeSnooze(time, true)) count(time, settings.interval(false), -1, false, Signal.BROWSER);
    }

    void shortInterrupted() {
        generation++;
        loading = false;
        handler.removeCallbacks(afterScroll);
        long now = SystemClock.uptimeMillis();
        settleSnooze(now);
        scrolls.resetCount(now);
        scrolls.resumeSession(now);
        trace().reset(Reason.UNVERIFIED);
    }

    private void updateBraveEvents() {
        boolean strict = shortsOnly();
        boolean eligible = connected && review == null && snoozedUntil <= 0 && BravePages.PACKAGE.equals(foreground)
                && (strict || (!loading && settings.bravePages()))
                && (settings.interval(false) > 0 || snoozedUntil == AppSnooze.UNTIL_SCROLL) && eligibleApp();
        Reason reason = eligible ? settings.interruption() : Reason.INTERRUPTED;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && reason == Reason.AUDIO_MODE) {
            if (cancelModeListener == null) waitForNormalAudio();
        } else if (cancelModeListener != null) {
            cancelModeListener.run();
            cancelModeListener = null;
        }
        ShortsService.watch(strict && reason == Reason.ELIGIBLE ? this : null);
        boolean watch = !strict && reason == Reason.ELIGIBLE;
        if (watch == watchingBrave) return;
        trace().event(watch ? Event.BROWSER_ON : Event.BROWSER_OFF);
        brave.reset();
        watchingBrave = watch;
        if (!connected) return;
        AccessibilityServiceInfo info = getServiceInfo();
        if (watch) info.eventTypes |= AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED;
        else info.eventTypes &= ~AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED;
        setServiceInfo(info);
    }

    // The idle phone broadcast can arrive before call audio is released. In
    // scroll-only mode there may be no timer or window change to try again.
    @RequiresApi(Build.VERSION_CODES.S)
    private void waitForNormalAudio() {
        AudioManager audio = getSystemService(AudioManager.class);
        AudioManager.OnModeChangedListener listener = mode -> {
            if (connected && mode == AudioManager.MODE_NORMAL) updateBraveEvents();
        };
        audio.addOnModeChangedListener(getMainExecutor(), listener);
        cancelModeListener = () -> audio.removeOnModeChangedListener(listener);
        if (audio.getMode() == AudioManager.MODE_NORMAL) handler.post(this::updateBraveEvents);
    }

    private boolean eligibleApp() {
        return eligibility() == Reason.ELIGIBLE;
    }

    private Reason eligibility() {
        if (pane == Pane.CALL) return Reason.CALL;
        if (pane == Pane.SHADE) return Reason.SHADE;
        if (pane == Pane.SYSTEM) return Reason.SYSTEM;
        Reason host = hostEligibility();
        return host == Reason.ELIGIBLE && keyboard.visible() ? Reason.KEYBOARD : host;
    }

    private Reason hostEligibility() {
        if (!connected) return Reason.SERVICE;
        if (!settings.running()) return Reason.PAUSED;
        if (foreground == null) return Reason.NO_FOREGROUND;
        if (foreground.equals(SYSTEM_UI) || foreground.equals("com.android.documentsui")
                || foreground.equals("com.google.android.documentsui") || foreground.equals("android")
                || foreground.endsWith(".permissioncontroller")) return Reason.SYSTEM;
        if (foreground.equals(getPackageName())) return Reason.OWN_APP;
        if (!rules.allows(foreground)) return Reason.APP_RULE;
        return settings.needsPhoneAccess() ? Reason.PHONE_PERMISSION : Reason.ELIGIBLE;
    }

    private boolean allowed() {
        return eligibleApp() && !settings.interrupted()
                && (checkingUntil == 0 || review == null || review.focused());
    }

    private Shade shade() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return Shade.UNKNOWN;
        var actions = getSystemActions();
        if (actions.isEmpty()) return Shade.UNKNOWN;
        return actions.stream().anyMatch(action -> action.getId() == GLOBAL_ACTION_DISMISS_NOTIFICATION_SHADE)
                ? Shade.OPEN : Shade.CLOSED;
    }

    @Override public void onSystemActionsChanged() {
        if (!connected || !settings.running() || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return;
        Shade state = shade();
        if (state == Shade.OPEN && (pane == Pane.NONE || pane == Pane.SYSTEM)) {
            pane = Pane.SHADE;
            trace().event(Event.SHADE_OPEN);
            reset(Reason.SHADE);
        } else if (state == Shade.CLOSED && pane == Pane.SHADE) {
            pane = Pane.NONE;
            trace().event(Event.SHADE_CLOSED);
            reset(Reason.SHADE);
        }
    }

    // A heads-up alert and an opening shade can initially have the same window metadata.
    // Hold new triggers until System UI has had time to publish the shade action.
    private boolean checkingBanner(String type, int changes) {
        if (pane != Pane.NONE || !"android.widget.FrameLayout".equals(type)
                || (changes != 0 && changes != AccessibilityEventCompat.CONTENT_CHANGE_TYPE_PANE_APPEARED)
                || !allowed() || (review != null && !review.focused()) || shade() != Shade.CLOSED) return false;
        if (checkingUntil == 0) {
            checkingUntil = SystemClock.uptimeMillis() + 1000;
            handler.postAtTime(checkPane, checkingUntil);
            trace().event(Event.PANE_CHECK);
        }
        return true;
    }

    private void verifyPane() {
        checkingUntil = 0;
        Shade state = shade();
        if (state == Shade.CLOSED && (review == null || review.focused())) {
            trace().event(Event.PANE_TRANSIENT);
            return;
        }
        pane = state == Shade.OPEN ? Pane.SHADE : Pane.SYSTEM;
        reset(state == Shade.OPEN ? Reason.SHADE : Reason.SYSTEM);
    }

    private void recoverPane(long time, boolean movement) {
        long now = SystemClock.uptimeMillis();
        // Called only for the same known foreground, never to infer a missing app.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || keyboard.visible()
                || !recovery.hostMovement(time, now, movement) || hostEligibility() != Reason.ELIGIBLE
                || settings.interrupted() || shade() != Shade.CLOSED || detectKeyboard()) return;
        pane = Pane.NONE;
        resumeHost(now);
        schedule();
    }

    private void resumeHost(long now) {
        recovery.clear();
        scrolls.resumeFromPane(now);
        trace().event(Event.HOST_RESUMED);
    }

    private boolean isInputMethod(String app) {
        if (app == null) return false;
        String id = android.provider.Settings.Secure.getString(getContentResolver(),
                android.provider.Settings.Secure.DEFAULT_INPUT_METHOD);
        ComponentName ime = id == null ? null : ComponentName.unflattenFromString(id);
        return ime != null && app.equals(ime.getPackageName());
    }

    private void verifyKeyboard() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R || !connected || !keyboard.visible()
                || hostEligibility() != Reason.ELIGIBLE || settings.interrupted()) return;
        boolean shown = imeVisible();
        if (keyboard.closedByInsets(shown)) {
            keyboardChanged();
        } else if (shown || ++keyboardChecks < 3) {
            handler.postDelayed(checkKeyboard, 750);
        } else {
            trace().event(Event.KEYBOARD_UNCONFIRMED);
        }
    }

    private void keyboardChanged() {
        trace().event(keyboard.visible() ? Event.KEYBOARD_SHOWN : Event.KEYBOARD_HIDDEN);
        unlockUntil = 0;
        reset(Reason.KEYBOARD);
    }

    @RequiresApi(Build.VERSION_CODES.R)
    private boolean imeVisible() {
        return getSystemService(WindowManager.class).getCurrentWindowMetrics()
                .getWindowInsets().isVisible(WindowInsets.Type.ime());
    }

    // A keyboard can open while a deck query is running, before its window
    // event reaches us. Never interpret a single negative sample as a close.
    private boolean detectKeyboard() {
        if (!keyboard.visible() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && imeVisible()) {
            keyboard.shownByInsets();
            keyboardChanged();
        }
        return keyboard.visible();
    }

    private void checkKeyboardInsets() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && !handler.hasCallbacks(checkKeyboard)) {
            keyboardChecks = 0;
            handler.postDelayed(checkKeyboard, 250);
        }
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent event) {
        if (!connected || !settings.running()) return;
        String app = event.getPackageName() == null ? null : event.getPackageName().toString();
        if (event.getEventType() == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            brave.reset();
            String type = String.valueOf(event.getClassName());
            if (getPackageName().equals(app) && ReviewActivity.class.getName().equals(type)) return;
            if (review != null && getPackageName().equals(app)) {
                if ("android.app.Dialog".equals(type)) return;
                if (!event.isFullScreen() && event.getContentChangeTypes() == 0
                        && "android.widget.FrameLayout".equals(type) && allowed()) {
                    trace().event(Event.SELECTION_MENU);
                    return;
                }
            }
            boolean systemPane = SYSTEM_UI.equals(app) && !event.isFullScreen();
            if (systemPane && (VOLUME_DIALOG.equals(type) || NEW_VOLUME_DIALOG.equals(type)) && allowed()) {
                trace().event(Event.VOLUME_DIALOG);
                return;
            }
            // Keyboard panels belong to the host session, not to the keyboard's own activities.
            if (isInputMethod(app)) {
                boolean wasVisible = keyboard.visible();
                if (!keyboard.handle(type, event.getContentChangeTypes(), event.isFullScreen())) {
                    foreground = null;
                    reset(Reason.KEYBOARD);
                } else if (keyboard.visible() != wasVisible) keyboardChanged();
                return;
            }
            // A call banner or a departing lock-screen pane is not an app switch.
            if (systemPane && checkingBanner(type, event.getContentChangeTypes())) return;
            boolean wasBlocked = pane == Pane.SYSTEM;
            if (!systemPane || (event.getContentChangeTypes()
                    & AccessibilityEventCompat.CONTENT_CHANGE_TYPE_PANE_DISAPPEARED) != 0) {
                // The shade can outlive an individual notification pane.
                if (pane != Pane.SHADE || shade() == Shade.CLOSED) pane = Pane.NONE;
            } else if (pane == Pane.NONE) {
                pane = settings.inCall() ? Pane.CALL : shade() == Shade.OPEN ? Pane.SHADE : Pane.SYSTEM;
            }
            boolean changed = !systemPane && !Objects.equals(app, foreground);
            if (changed) {
                boolean leavingRestricted = shortsOnly() || snoozedUntil != 0;
                // Opening a list can emit layout scrolls before the user touches it.
                scrolls.reset(SystemClock.uptimeMillis());
                handler.removeCallbacks(afterScroll);
                handler.removeCallbacks(checkKeyboard);
                foreground = app;
                recovery.clear();
                keyboard.clear();
                cancelProbe();
                if (activityHost != null || leavingRestricted || shortsOnly() || snoozes.until(app) != 0) {
                    reset(Reason.OTHER_WINDOW);
                }
                if (hostEligibility() == Reason.ELIGIBLE && detectKeyboard()) return;
            } else if (!systemPane && review == null
                    && (event.isFullScreen() || (event.getContentChangeTypes() & PANE_CHANGE) != 0)) {
                if (shortsOnly()) reset(Reason.UNVERIFIED);
                if (!loading) scrolls.navigate(event.getEventTime());
                settleSnooze(SystemClock.uptimeMillis());
                trace().event(Event.NAVIGATION);
            }
            Reason reason = eligibility();
            Reason interruption = settings.interruption();
            if (changed) trace().foreground(reason == Reason.ELIGIBLE ? interruption : reason);
            if (reason == Reason.KEYBOARD && interruption == Reason.ELIGIBLE) {
                // A check interrupted by call audio may need rearming when the host returns.
                checkKeyboardInsets();
            } else if (reason != Reason.ELIGIBLE || interruption != Reason.ELIGIBLE) {
                if (interruption != Reason.ELIGIBLE) restartSession();
                reset(interruption != Reason.ELIGIBLE ? interruption : reason);
            } else {
                if (wasBlocked && !changed) resumeHost(SystemClock.uptimeMillis());
                if (!loading && review == null) scrolls.resumeSession(SystemClock.uptimeMillis());
                if (changed) {
                    scheduleProbe(3000);
                    if (reminders.notification()) StudyNotification.refreshIfStale(this);
                }
                if (!loading && review == null && !timerArmed) schedule();
                else updateBraveEvents();
            }
        } else if (app != null && app.equals(foreground)) {
            if (keyboard.visible()) {
                if (hostEligibility() == Reason.ELIGIBLE) checkKeyboardInsets();
                trace().ignored(Reason.KEYBOARD);
                return;
            }
            int threshold = settings.interval(false);
            long time = event.getEventTime();
            if (event.getEventType() == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED) {
                if (loading || review != null || !watchingBrave || !BravePages.PACKAGE.equals(app)) return;
                if (brave.accept(time, String.valueOf(event.getClassName()), event.getContentChangeTypes())
                        && allowed() && !consumeSnooze(time, true)) count(time, threshold, -1, false, Signal.BROWSER);
                return;
            }
            boolean pager = ScrollCounter.isPager(String.valueOf(event.getClassName()));
            int page = ScrollCounter.pageIndex(pager, event.getCurrentItemIndex(), event.getFromIndex(),
                    event.getToIndex(), event.getItemCount());
            boolean pageSelected = event.getEventType() == AccessibilityEvent.TYPE_VIEW_SELECTED && pager && page >= 0;
            if (event.getEventType() != AccessibilityEvent.TYPE_VIEW_SCROLLED && !pageSelected) return;
            boolean possibleLayout = page < 0 && (Build.VERSION.SDK_INT < Build.VERSION_CODES.P
                    || (noMovement(event.getScrollDeltaY()) && noMovement(event.getScrollDeltaX())));
            if (pane == Pane.SYSTEM) recoverPane(time, !possibleLayout);
            if (shortsOnly()) return;
            if (threshold == 0 && snoozedUntil == 0) {
                trace().ignored(Reason.SCROLL_OFF);
                return;
            }
            if (review != null || loading) {
                if (pager && page >= 0 && allowed()) {
                    scrolls.observePage(time, page);
                    trace().event(Event.PAGE_BASELINE);
                } else trace().ignored(loading ? Reason.LOADING : Reason.REVIEW_OPEN);
                return;
            }
            Reason reason = eligibility();
            if (reason != Reason.ELIGIBLE) {
                trace().ignored(reason);
                return;
            }
            Reason interruption = settings.interruption();
            if (interruption != Reason.ELIGIBLE) {
                restartSession();
                reset(interruption);
                return;
            }
            if (consumeSnooze(time, !possibleLayout)) return;
            Signal signal = pageSelected ? Signal.SELECTION : pager ? Signal.PAGE : Signal.LIST;
            if (possibleLayout) {
                // A new list can report its first layout just before the window change.
                // Keep the original event time so navigation can discard it.
                int request = generation;
                handler.postAtTime(() -> {
                    if (request == generation && review == null && !loading && app.equals(foreground) && allowed()) {
                        count(time, threshold, page, true, signal);
                    }
                }, scrolls.confirmLayoutAt(time));
            } else count(time, threshold, page, false, signal);
        } else if (event.getEventType() == AccessibilityEvent.TYPE_VIEW_SCROLLED) {
            trace().ignored(foreground == null ? Reason.NO_FOREGROUND : Reason.OTHER_WINDOW);
        }
    }

    private void count(long time, int threshold, int page, boolean layout, Signal signal) {
        long lag = trace().active() ? SystemClock.uptimeMillis() - time : 0;
        if (scrolls.accept(time, threshold, page, layout, signal, trace(), lag)) dispatchScroll();
    }

    private boolean consumeSnooze(long time, boolean movement) {
        if (snoozedUntil == 0) return false;
        if (snoozedUntil == AppSnooze.UNTIL_SCROLL && wakeGesture.accept(time, SystemClock.uptimeMillis(), movement)) {
            handler.removeCallbacks(wakeAfterScroll);
            handler.postDelayed(wakeAfterScroll, 350);
        }
        return true;
    }

    private void settleSnooze(long now) {
        handler.removeCallbacks(wakeAfterScroll);
        wakeGesture.settle(now);
    }

    private void wakeAfterScroll() {
        if (snoozedUntil == AppSnooze.UNTIL_SCROLL && checkingUntil == 0 && allowed()
                && shade() != Shade.OPEN && !detectKeyboard() && (!shortsOnly() || ShortsService.confirmed())) {
            snoozes.end(foreground);
            reset(Reason.APP_SNOOZE);
            scrolls.resume(SystemClock.uptimeMillis());
        }
    }

    private static boolean noMovement(int delta) {
        return delta == 0 || delta == -1;
    }

    private void dispatchScroll() {
        long delay = scrolls.delay(SystemClock.uptimeMillis());
        if (delay > 0) {
            trace().settle(delay);
            handler.postDelayed(afterScroll, delay);
        } else trigger(Trigger.SCROLL, scrolls.cards());
    }

    private void schedule() {
        handler.removeCallbacks(endSnooze);
        snoozedUntil = snoozes.until(foreground);
        if (snoozedUntil > 0) handler.postDelayed(endSnooze, snoozedUntil - System.currentTimeMillis());
        if (snoozedUntil != 0 || shortsOnly()) unlockUntil = 0;
        updateBraveEvents();
        scheduleProbe(3000);
        if (timerArmed) trace().event(Event.TIMER_CANCELLED);
        handler.removeCallbacks(timer);
        timerArmed = false;
        int seconds = settings.interval(true);
        // PHONE_STATE can report idle before audio returns to normal. Arm the
        // timer now; trigger() still checks calls and lock state before showing.
        if (seconds > 0 && eligibleApp() && snoozedUntil == 0 && !shortsOnly()) {
            timerArmed = true;
            trace().timer(seconds);
            handler.postDelayed(timer, seconds * 1000L);
        }
    }

    private void cancelProbe() {
        probeGeneration++;
        probePending = false;
        handler.removeCallbacks(probe);
    }

    private void scheduleProbe(long delay) {
        if (snoozedUntil != 0 || shortsOnly()) return;
        if (!settings.whenDue() && unlockUntil <= SystemClock.elapsedRealtime()) return;
        if (probePending || loading || review != null || !eligibleApp()) return;
        probePending = true;
        handler.postDelayed(probe, delay);
    }

    // A due check isn't a trigger: keep the existing timer and swipe count until
    // we know a card is available. A competing trigger invalidates this lookup.
    private void checkReminders() {
        probePending = false;
        long now = SystemClock.elapsedRealtime();
        if (unlockUntil != 0 && now >= unlockUntil) {
            unlockUntil = 0;
            trace().event(Event.UNLOCK_EXPIRED);
        }
        if ((!settings.whenDue() && unlockUntil == 0) || !eligibleApp() || loading || review != null) return;
        if (checkingUntil != 0 || scrolls.delay(SystemClock.uptimeMillis()) > 0) {
            scheduleProbe(3000);
            return;
        }
        if (!allowed() || shade() == Shade.OPEN) {
            scheduleProbe(60_000);
            return;
        }
        if (reminders.muted()) {
            trace().event(Event.REMINDER_MUTED);
            unlockUntil = 0;
            scheduleProbe(60_000);
            return;
        }
        int request = ++probeGeneration;
        int source = settings.source();
        probePending = true;
        Decks.run(this, db -> db.studyQueue(source), queue -> {
            if (request != probeGeneration) return;
            probePending = false;
            if (!allowed() || checkingUntil != 0 || shade() == Shade.OPEN
                    || scrolls.delay(SystemClock.uptimeMillis()) > 0) {
                scheduleProbe(3000);
                return;
            }
            int minimum = reminders.minimum();
            Reminders.Prompt prompt = new Reminders.Prompt(settings.whenDue() && !reminders.dueShown(),
                    unlockUntil, reminders.nextPrompt(), minimum);
            Trigger reason = prompt.trigger(queue.ready(), reminders.muted(), System.currentTimeMillis(),
                    SystemClock.elapsedRealtime());
            unlockUntil = 0;
            if (reason != null) {
                trigger(reason, 1, prompt.unlockUntil());
                return;
            }
            if (queue.ready() < minimum) {
                reminders.belowMinimum();
                trace().event(Event.BELOW_MINIMUM);
            } else trace().event(reminders.coolingDown() ? Event.REMINDER_COOLDOWN : Event.ALREADY_PROMPTED);
            scheduleProbe(reminders.nextCheck(queue.nextAt(), System.currentTimeMillis()));
        }, error -> {
            if (request != probeGeneration) return;
            trace().event(Event.REMINDER_UNAVAILABLE);
            probePending = false;
            unlockUntil = 0;
            scheduleProbe(60_000);
        });
    }

    private void reset(Reason reason) {
        trace().reset(reason);
        ShortsService.watch(null);
        ReviewActivity.cancelPending();
        if (review == null) activityHost = null;
        cancelProbe();
        if (!connected || !settings.running() || !settings.onUnlock()) unlockUntil = 0;
        handler.removeCallbacks(checkKeyboard);
        handler.removeCallbacks(checkPane);
        checkingUntil = 0;
        brave.reset();
        handler.removeCallbacks(afterScroll);
        if (!connected || !settings.running() || foreground == null) {
            foreground = null;
            keyboard.clear();
        }
        generation++;
        loading = false;
        scrolls.suspend();
        long now = SystemClock.uptimeMillis();
        settleSnooze(now);
        if (pane == Pane.SYSTEM && hostEligibility() == Reason.ELIGIBLE) recovery.blocked(now);
        else recovery.clear();
        if (reason == Reason.SYSTEM && pane == Pane.SYSTEM && !keyboard.visible()) {
            scrolls.pauseForPane(now);
            trace().event(Event.SYSTEM_PANE);
        } else scrolls.reset(now);
        if (review != null) review.dismiss(reason);
        schedule();
        if (keyboard.visible()) checkKeyboardInsets();
    }

    private void trigger(Trigger trigger, int limit) {
        trigger(trigger, limit, 0);
    }

    private void trigger(Trigger trigger, int limit, long unlockExpiry) {
        if (detectKeyboard()) return;
        if (snoozedUntil != 0) return;
        if (shortsOnly() && (trigger != Trigger.SCROLL || !ShortsService.confirmed())) {
            reset(Reason.UNVERIFIED);
            return;
        }
        if (checkingUntil != 0) {
            if (allowed()) {
                trace().event(Event.TRIGGER_DEFERRED);
                handler.postAtTime(trigger == Trigger.TIMER ? timer : afterScroll, checkingUntil);
            } else {
                if (settings.interrupted()) restartSession();
                reset(Reason.INTERRUPTED);
            }
            return;
        }
        Trace.Run run = trace().begin(trigger, limit);
        boolean reminder = trigger == Trigger.WHEN_DUE || trigger == Trigger.UNLOCK;
        cancelProbe();
        unlockUntil = 0;
        if (timerArmed && trigger != Trigger.TIMER) trace().event(Event.TIMER_CANCELLED);
        timerArmed = false;
        handler.removeCallbacksAndMessages(null);
        scrolls.resetCount(SystemClock.uptimeMillis());
        if (!allowed() || review != null || loading) {
            run.event(Event.BLOCKED);
            if (settings.interrupted()) restartSession();
            schedule();
            return;
        }
        scrolls.suspend();
        loading = true;
        updateBraveEvents();
        int request = ++generation;
        int source = settings.source();
        String host = foreground;
        run.event(Event.LOADING);
        Decks.run(this, db -> reminder && db.studyQueue(source).ready() < reminders.minimum()
                ? null : db.next(source), card -> {
            if (generation != request) {
                run.event(Event.STALE_LOAD);
                return;
            }
            loading = false;
            loadFailed = false;
            if (detectKeyboard()) {
                run.event(Event.BLOCKED);
                return;
            }
            boolean expired = trigger == Trigger.UNLOCK && SystemClock.elapsedRealtime() >= unlockExpiry;
            boolean useActivity = Review.useActivity(host, settings.pauseMedia(), trigger);
            if (card == null || checkingUntil != 0 || !allowed() || shade() == Shade.OPEN
                    || (shortsOnly() && !ShortsService.confirmed())
                    || ((reminder || useActivity) && !Objects.equals(host, foreground))
                    || (reminder && (expired || reminders.muted() || reminders.coolingDown()))) {
                run.event(card == null ? Event.EMPTY : Event.BLOCKED);
                if (allowed()) scrolls.resumeSession(SystemClock.uptimeMillis());
                schedule();
                return;
            }
            run.event(Event.DUE);
            if (!useActivity) {
                showReview(null, card, limit, run, source);
                return;
            }
            activityHost = host;
            loading = true;
            ReviewActivity.open(this, handler, activity -> {
                loading = false;
                if (detectKeyboard()) return null;
                if (!host.equals(foreground) || !allowed() || checkingUntil != 0 || shade() == Shade.OPEN
                        || (reminder && (reminders.muted() || reminders.coolingDown()))) {
                    run.event(Event.BLOCKED);
                    reset(Reason.INTERRUPTED);
                    return null;
                }
                if (activity == null) activityHost = null;
                run.event(activity == null ? Event.OVERLAY_FALLBACK : Event.REVIEW_ACTIVITY);
                return showReview(activity, card, limit, run, source);
            });
        }, message -> {
            run.event(request == generation ? Event.LOAD_FAILED : Event.STALE_LOAD);
            if (request != generation) return;
            loading = false;
            if (!loadFailed) deckError(source, message);
            loadFailed = true;
            if (allowed()) scrolls.resumeSession(SystemClock.uptimeMillis());
            schedule();
        });
    }

    private Review showReview(ReviewActivity activity, Card card, int limit, Trace.Run run, int source) {
        ShortsService.watch(null);
        Context theme = activity != null ? activity : new ContextThemeWrapper(this, R.style.Theme_RecallDrop);
        String app = foreground;
        review = new Review(theme, card, untilScroll -> snoozes.start(app, untilScroll), limit, run, this::allowed, () -> {
            review = null;
            if (activity != null) {
                // Wait for Android to identify the returning app, which may be
                // Home or another task rather than the original feed.
                if (Objects.equals(activityHost, foreground)) foreground = null;
                activityHost = null;
                activity.close();
            }
            long now = SystemClock.uptimeMillis();
            settleSnooze(now);
            scrolls.resetCount(now);
            if (settings.interrupted()) restartSession();
            else if (eligibleApp()) scrolls.resume(now);
            schedule();
        }, message -> deckError(source, message));
        try {
            review.show();
        } catch (WindowManager.BadTokenException e) {
            run.event(Event.WINDOW_FAILED);
            review = null;
            activityHost = null;
            pauseWithError("Cannot show cards. Reconnect RecallDrop in Accessibility.");
        }
        return review;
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
        if (connected) reset(Reason.INTERRUPTED);
    }

    @Override public boolean onUnbind(Intent intent) {
        if (connected) {
            connected = false;
            StudyNotification.foregroundCheck(null);
            Diagnostics.service(false);
            settings.prefs.unregisterOnSharedPreferenceChangeListener(changes);
            unregisterReceiver(interruptions);
            reset(Reason.SERVICE);
        }
        return super.onUnbind(intent);
    }
}
