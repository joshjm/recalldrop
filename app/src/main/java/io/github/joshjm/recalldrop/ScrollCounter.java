package io.github.joshjm.recalldrop;

final class ScrollCounter {
    private static final int INITIAL_LAYOUT = 500;
    private static final int BURST_GAP = 200;
    private static final int CONTINUOUS_GAP = 1700;
    private static final int SETTLE = 350;
    private static final int MAX_WAIT = 2000;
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
        deadline = 0;
        cards = 1;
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
        if (base == 0 || now < started) return false;
        if (ramp.expired(now)) {
            ramp.clear();
            count = 0;
            lastPage = -1;
        }
        int previous = lastPage;
        if (page >= 0) {
            lastPage = page;
            if (deadline == 0 && (page == previous || (previous == -1 && page == 0))) return false;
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
