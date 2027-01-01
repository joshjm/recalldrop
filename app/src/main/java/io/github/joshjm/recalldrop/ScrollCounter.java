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
    private final ScrollRamp ramp = new ScrollRamp();
    private ScrollRamp.Mode mode = ScrollRamp.Mode.OFF;
    private int cards = 1;

    void startSession(ScrollRamp.Mode mode) {
        this.mode = mode;
        ramp.clear();
    }

    void suspend() { ramp.suspend(); }

    void resume(long now) { ramp.resume(now); }

    int cards() { return cards; }

    void reset(long now) {
        count = 0;
        started = lastCounted = lastEvent = now;
        lastPage = -1;
        deadline = 0;
        cards = 1;
    }

    static boolean isPager(String type) {
        return "androidx.viewpager.widget.ViewPager".equals(type)
                || "androidx.viewpager2.widget.ViewPager2".equals(type)
                || "android.support.v4.view.ViewPager".equals(type);
    }

    static int pageIndex(boolean pager, int current, int from, int to, int total) {
        if (total < 2) return -1;
        if (pager && current >= 0 && current < total) return current;
        return from == to && from >= 0 && from < total ? from : -1;
    }

    boolean accept(long now, int base, int page) {
        if (base == 0 || now < started) return false;
        if (ramp.expired(now)) {
            ramp.clear();
            count = 0;
            lastPage = -1;
        }
        long gap = now - lastEvent;
        lastEvent = now;
        if (deadline != 0) return false;
        if (page >= 0) {
            // Scrolled and selected can both describe the same page. Establish a
            // baseline for the initial layout without counting its first page.
            int previous = lastPage;
            lastPage = page;
            if (page == previous || (previous == -1 && (page == 0 || now - started < INITIAL_LAYOUT))) return false;
            if (previous == -1 && count > 0 && now - lastCounted < SETTLE) return false;
        } else {
            if (now - started < INITIAL_LAYOUT) return false;
            // Distinct bursts can be faster than one second. Treat tightly
            // spaced animation frames as one fling, with a bounded fallback.
            if (count > 0 && gap < BURST_GAP && now - lastCounted < CONTINUOUS_GAP) return false;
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
