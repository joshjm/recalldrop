package io.github.joshjm.recalldrop;

final class ScrollCounter {
    enum Decision { OFF, STALE, RESTORING, SAME_PAGE, INITIAL_PAGE, PENDING, LAYOUT, SETTLING, BURST, COUNTED }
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
    private long awaitingLayout;
    private long deadline;
    private int count;
    private int lastPage;
    private int lastSelection;
    private boolean afterReview;
    private final ScrollRamp ramp = new ScrollRamp();
    private ScrollRamp.Mode mode = ScrollRamp.Mode.OFF;
    private int cards = 1;

    void startSession(ScrollRamp.Mode mode) {
        this.mode = mode;
        ramp.clear();
    }

    void suspend() { ramp.suspend(); }

    // Keep only unfinished progress across a brief system overlay. A pending
    // dispatch, its group size and the frames that earned it must not replay.
    void pauseForPane(long now) {
        int partial = deadline == 0 ? count : 0;
        long last = lastCounted;
        resetCount(now);
        count = partial;
        lastCounted = last;
    }

    void resumeFromPane(long now) {
        if (now - lastCounted >= 30_000) count = 0;
        resumeSession(now);
    }

    void resumeSession(long now) { ramp.resume(now); }

    void resume(long now) {
        resumeSession(now);
        afterReview = true;
    }

    void observePage(long time, int page) {
        if (page >= 0 && time >= started && time >= lastEvent) {
            lastPage = page;
            lastEvent = time;
        }
    }

    int cards() { return cards; }

    void reset(long now) {
        lastPage = -1;
        resetCount(now);
    }

    // A card doesn't change the underlying page. Keep its identity, not its swipe count.
    void resetCount(long now) {
        count = 0;
        lastSelection = -1;
        started = lastCounted = lastEvent = now;
        afterReview = false;
        layoutUntil = now;
        awaitingLayout = 0;
        deadline = 0;
        cards = 1;
    }

    // An activity or pane can restore its list position without a user swipe.
    // Keep the count, ramp and any real swipe already waiting to settle.
    void navigate(long now) {
        // Focus returning from our own dialog already has the normal post-review guard.
        if (afterReview && now - started < BURST_GAP) return;
        layoutUntil = Math.max(layoutUntil, now + INITIAL_LAYOUT + SETTLE);
        awaitingLayout = 0;
    }

    long confirmLayoutAt(long eventTime) {
        // Let a received frame extend the settle window even before its delayed classification.
        if (eventTime >= layoutUntil) awaitingLayout = Math.max(awaitingLayout, eventTime);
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
        return accept(now, base, page, possibleLayout, Trace.Signal.LIST, Trace.OFF, 0);
    }

    boolean accept(long now, int base, int page, boolean possibleLayout, Trace.Signal signal, Trace trace, long lag) {
        Decision decision = decide(now, base, page, possibleLayout, signal == Trace.Signal.SELECTION);
        if (trace.active()) {
            trace.swipe(signal, decision, count, ramp.threshold(mode, base), ramp.step(mode), cards, lag);
        }
        return decision == Decision.COUNTED && deadline != 0;
    }

    private Decision decide(long now, int base, int page, boolean possibleLayout, boolean selected) {
        if (base == 0) return Decision.OFF;
        if (now < started || now < lastEvent) return Decision.STALE;
        if (possibleLayout && now < layoutUntil) return Decision.RESTORING;
        if (ramp.expired(now)) {
            ramp.clear();
            count = 0;
            lastPage = -1;
            lastSelection = -1;
        }
        // A prior selection anchors the drag. Without it, the first frame on a
        // resumed pager and the later selection can both belong to its first drag.
        boolean changedSelection = selected && lastSelection >= 0 && lastSelection != page;
        if (selected) lastSelection = page;
        int previous = lastPage;
        if (page >= 0) {
            lastPage = page;
            if (deadline == 0 && page == previous) {
                // A pager can keep reporting the departure page until the drag lands.
                // Extend a live burst, but don't start one for an isolated repeat.
                if ((count > 0 || afterReview) && now - lastEvent < BURST_GAP) lastEvent = now;
                return Decision.SAME_PAGE;
            }
            if (deadline == 0 && previous == -1 && page == 0) return Decision.INITIAL_PAGE;
        }
        long gap = now - lastEvent;
        lastEvent = now;
        if (deadline != 0) return Decision.PENDING;
        if (now - started < INITIAL_LAYOUT) return Decision.LAYOUT;
        // One gesture can move a list and select several intermediate pager indices.
        if (count > 0 && now - lastCounted < SETTLE) return Decision.SETTLING;
        // A confirmed selection can arrive immediately after the previous page's last frame.
        if (!changedSelection && gap < BURST_GAP && (count > 0 || afterReview)) {
            // A fling can continue behind a card. Let its tail settle, but still
            // count a continuously moving feed if it never goes quiet.
            if (count == 0 && now - started < MAX_WAIT) lastCounted = now;
            if (now - lastCounted < CONTINUOUS_GAP) return Decision.BURST;
        }
        lastCounted = now;
        if (mode != ScrollRamp.Mode.OFF) ramp.swipe(now);
        if (++count >= ramp.threshold(mode, base)) {
            cards = ramp.cards(mode, base);
            deadline = now + MAX_WAIT;
        }
        return Decision.COUNTED;
    }

    long delay(long now) {
        return Math.max(0, Math.min(Math.max(lastEvent, awaitingLayout) + SETTLE, deadline) - now);
    }
}
