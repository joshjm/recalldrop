package io.github.joshjm.recalldrop;

/** The platform may cancel a dialog on either down or up. Only a completed tap should close an overlay. */
final class OutsideTap {
    private final int slopSquared;
    private float startX, startY;
    private boolean outside;
    private boolean tap;

    OutsideTap(int slop) { slopSquared = slop * slop; }

    void start(float x, float y, boolean outside) {
        this.outside = outside;
        tap = outside;
        startX = x;
        startY = y;
    }

    void move(float x, float y) {
        float dx = x - startX, dy = y - startY;
        if (dx * dx + dy * dy > slopSquared) cancel();
    }

    void cancel() { tap = false; }
    boolean isTap() { return tap; }
    boolean startedOutside() { return outside; }
}
