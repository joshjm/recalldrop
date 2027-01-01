package io.github.joshjm.recalldrop;

final class ScrollCounter {
    private static final int INITIAL_LAYOUT = 500;
    // Snapping lists can pause for over 210 ms between frames of a single drag.
    private static final int BURST_GAP = 230;
    private static final int CONTINUOUS_GAP = 1700;
    private static final int SETTLE = 350;
    private static final int MAX_WAIT = 2000;
    private long layoutUntil;
    private long lastCounted;
    private long started;
    private long lastEvent;
    private long deadline;
    private int count;
    private int lastPage;
    private boolean afterReview;
    private final ScrollRamp ramp = new ScrollRamp();
    private ScrollRamp.Mode mode = ScrollRamp.Mode.OFF;
    private int cards = 1;

    void startSession(ScrollRamp.Mode mode) {
        this.mode = mode;
        ramp.clear();
    }

    void suspend() { ramp.suspend(); }

    void resume(long now) {
        ramp.resume(now);
        afterReview = true;
    }

    int cards() { return cards; }

    void reset(long now) {
        lastPage = -1;
        resetCount(now);
    }

    // A card doesn't change the underlying page. Keep its identity, not its swipe count.
    void resetCount(long now) {
        count = 0;
        started = lastCounted = lastEvent = now;
        afterReview = false;
        layoutUntil = now;
        deadline = 0;
        cards = 1;
    }

    // An activity or pane can restore its list position without a user swipe.
    // Keep the count, ramp and any real swipe already waiting to settle.
    void navigate(long now) {
        // Focus returning from our own dialog already has the normal post-review guard.
        if (afterReview && now - started < BURST_GAP) return;
        layoutUntil = Math.max(layoutUntil, now + INITIAL_LAYOUT + SETTLE);
    }

    static long confirmLayoutAt(long eventTime) {
        return eventTime + BURST_GAP;
    }

    static boolean isPager(String type) {
        return "androidx.viewpager.widget.ViewPager".equals(type)
                || "androidx.viewpager2.widget.ViewPager2".equals(type)
                || "android.support.v4.view.ViewPager".equals(type);
    }

    static int pageIndex(boolean pager, int current, int from, int to, int total) {
        // A scrolling list can report the same visible item for many different swipes.
        if (!pager || total < 2) return -1;
        if (current >= 0 && current < total) return current;
        return from == to && from >= 0 && from < total ? from : -1;
    }

    boolean accept(long now, int base, int page) {
        return accept(now, base, page, false);
    }

    boolean accept(long now, int base, int page, boolean possibleLayout) {
        if (base == 0 || now < started || now < lastEvent || (possibleLayout && now < layoutUntil)) return false;
        if (ramp.expired(now)) {
            ramp.clear();
            count = 0;
            lastPage = -1;
        }
        int previous = lastPage;
        if (page >= 0) {
            lastPage = page;
            if (deadline == 0 && page == previous) {
                // A pager can keep reporting the departure page until the drag lands.
                // Extend a live burst, but don't start one for an isolated repeat.
                if (count > 0 && now - lastEvent < BURST_GAP) lastEvent = now;
                return false;
            }
            if (deadline == 0 && previous == -1 && page == 0) return false;
        }
        long gap = now - lastEvent;
        lastEvent = now;
        if (deadline != 0 || now - started < INITIAL_LAYOUT) return false;
        // One gesture can move a list and select several intermediate pager indices.
        if (count > 0 && now - lastCounted < SETTLE) return false;
        if (gap < BURST_GAP && (count > 0 || afterReview)) {
            // A fling can continue behind a card. Let its tail settle, but still
            // count a continuously moving feed if it never goes quiet.
            if (count == 0 && now - started < MAX_WAIT) lastCounted = now;
            if (now - lastCounted < CONTINUOUS_GAP) return false;
        }
        lastCounted = now;
        if (mode != ScrollRamp.Mode.OFF) ramp.swipe(now);
        if (++count < ramp.threshold(mode, base)) return false;
        cards = ramp.cards(mode, base);
        deadline = now + MAX_WAIT;
        return true;
    }

    long delay(long now) {
        return Math.max(0, Math.min(lastEvent + SETTLE, deadline) - now);
    }
}
