package io.github.joshjm.recalldrop;

final class ScrollCounter {
    private static final int GAP = 800;
    private static final int CONTINUOUS_GAP = 1000;
    private static final int SETTLE = 350;
    private static final int MAX_WAIT = 2000;
    private long lastCounted;
    private long lastEvent;
    private long deadline;
    private int count;

    void reset(long now) {
        count = 0;
        lastCounted = now;
        lastEvent = now;
        deadline = 0;
    }

    boolean accept(long now, int threshold) {
        if (threshold == 0) return false;
        long gap = now - lastEvent;
        lastEvent = now;
        if (deadline != 0 || now - lastCounted < GAP) return false;
        // A fling produces many frames. Even without a break, count bounded stretches of motion.
        if (count > 0 && gap < SETTLE && now - lastCounted < CONTINUOUS_GAP) return false;
        lastCounted = now;
        if (++count < threshold) return false;
        deadline = now + MAX_WAIT;
        return true;
    }

    long delay(long now) {
        return Math.max(0, Math.min(lastEvent + SETTLE, deadline) - now);
    }
}
