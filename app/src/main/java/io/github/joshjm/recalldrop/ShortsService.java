package io.github.joshjm.recalldrop;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.TextUtils;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;

import java.util.List;

/** Optional Brave-only observer. Only a change signal crosses into the pop-up service. */
public final class ShortsService extends AccessibilityService {
    private static final String BAR = BravePages.PACKAGE + ":id/url_bar";
    private static final String FIELD = "android.widget.EditText";
    private static final int EVENTS = AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
            | AccessibilityEvent.TYPE_VIEW_FOCUSED;
    private static ShortsService instance;
    private static DropService listener;
    private final BraveShorts shorts = new BraveShorts();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable check = () -> observe(SystemClock.uptimeMillis());
    private boolean scheduled;

    static void watch(DropService service) {
        if (listener == service) return;
        listener = service;
        if (instance != null) instance.configure();
    }

    static boolean confirmed() {
        return instance != null && instance.shorts.known() && instance.verify();
    }

    @Override protected void onServiceConnected() {
        instance = this;
        configure();
    }

    private void configure() {
        cancelCheck();
        shorts.clear();
        AccessibilityServiceInfo info = getServiceInfo();
        if (info == null) return;
        info.eventTypes = listener == null ? 0 : EVENTS;
        setServiceInfo(info);
        if (listener != null) scheduleCheck(150);
    }

    private void scheduleCheck(int delay) {
        if (!scheduled) scheduled = handler.postDelayed(check, delay);
    }

    private void cancelCheck() {
        handler.removeCallbacks(check);
        scheduled = false;
    }

    private void clear() {
        if (shorts.known() && listener != null) listener.shortInterrupted();
        shorts.clear();
    }

    @Override public void onInterrupt() { clear(); }

    @Override public boolean onUnbind(Intent intent) {
        cancelCheck();
        clear();
        instance = null;
        return super.onUnbind(intent);
    }

    private boolean active() {
        return listener != null && listener.canCheckShorts();
    }

    private static boolean addressBar(AccessibilityNodeInfo node) {
        return node != null && BAR.equals(node.getViewIdResourceName())
                && TextUtils.equals(BravePages.PACKAGE, node.getPackageName())
                && TextUtils.equals(FIELD, node.getClassName()) && node.isVisibleToUser()
                && !node.isFocused() && !node.isPassword();
    }

    private record Address(int window, String video) {}

    // A missing view during a toolbar redraw is not the same as a visible
    // non-Short, an ambiguous view or an address being edited.
    private Address address() {
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null) return null;
        if (!TextUtils.equals(BravePages.PACKAGE, root.getPackageName())) return new Address(-1, null);
        List<AccessibilityNodeInfo> bars = root.findAccessibilityNodeInfosByViewId(BAR);
        if (bars.isEmpty()) return null;
        if (bars.size() != 1 || !addressBar(bars.get(0))) return new Address(-1, null);
        AccessibilityNodeInfo bar = bars.get(0);
        CharSequence address = bar.getText();
        return TextUtils.isEmpty(address) ? null : new Address(bar.getWindowId(), BraveShorts.identify(address));
    }

    private boolean verify() {
        if (!active()) return false;
        Address address = address();
        return address != null && shorts.matches(address.window(), address.video());
    }

    // A subtree update can arrive before the address text event. Both paths
    // compare the same current bar so neither steals nor repeats a change.
    private void observe(long time) {
        cancelCheck();
        if (!active()) return;
        Address address = address();
        if (address == null && shorts.retryMissingBar()) {
            scheduleCheck(100);
            return;
        }
        if (address == null || address.video() == null) {
            clear();
            return;
        }
        if (!shorts.sameWindow(address.window())) clear();
        if (shorts.changed(address.window(), address.video())) listener.shortChanged(time);
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent event) {
        if (listener == null || !TextUtils.equals(BravePages.PACKAGE, event.getPackageName())) return;
        boolean text = event.getEventType() == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
                && event.getContentChangeTypes() == AccessibilityEvent.CONTENT_CHANGE_TYPE_TEXT
                && TextUtils.equals(FIELD, event.getClassName());
        if (!text) {
            // A same-window navigation or fullscreen transition can remove the bar.
            if (shorts.known()) scheduleCheck(250);
            return;
        }
        observe(event.getEventTime());
    }
}
