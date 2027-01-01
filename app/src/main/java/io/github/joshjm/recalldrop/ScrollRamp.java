package io.github.joshjm.recalldrop;

final class ScrollRamp {
    enum Mode {
        OFF("Off", 0, 1), GENTLE("Gentle", 10, 1), STANDARD("Standard", 5, 3), INTENSE("Intense", 2, 5);

        final String label;
        final int minutes;
        final int maxCards;

        Mode(String label, int minutes, int maxCards) {
            this.label = label;
            this.minutes = minutes;
            this.maxCards = maxCards;
        }
    }

    private static final long IDLE_RESET = 5 * 60_000L;
    private static final long ACTIVE_GAP = 30_000;
    private long active;
    private long lastSwipe = -1;
    private long since = -1;

    void clear() {
        active = 0;
        lastSwipe = since = -1;
    }

    void suspend() {
        since = -1;
    }

    void resume(long now) {
        if (lastSwipe >= 0 && since < 0) since = now;
    }

    boolean expired(long now) {
        return lastSwipe >= 0 && now - lastSwipe >= IDLE_RESET;
    }

    // Time spent watching short clips counts, but time spent answering does not.
    void swipe(long now) {
        if (expired(now)) clear();
        if (since >= 0 && now >= since && now - since <= ACTIVE_GAP) active += now - since;
        lastSwipe = since = now;
    }

    int step(Mode mode) {
        return mode == Mode.OFF ? 0 : (int) (active / (mode.minutes * 60_000L));
    }

    int threshold(Mode mode, int base) {
        return base == 0 ? 0 : Math.max(1, base - step(mode));
    }

    int cards(Mode mode, int base) {
        if (base == 0) return 0;
        return Math.min(mode.maxCards, 1 + Math.max(0, step(mode) - (base - 1)));
    }
}
