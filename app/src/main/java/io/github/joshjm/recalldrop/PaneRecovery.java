package io.github.joshjm.recalldrop;

/** Only a previously identified host can end an unpaired, non-fullscreen System UI interruption. */
final class PaneRecovery {
    private long blockedAt = -1;
    private long firstFrame = -1;

    void blocked(long now) {
        blockedAt = now;
        firstFrame = -1;
    }

    void clear() {
        blockedAt = -1;
        firstFrame = -1;
    }

    boolean hostMovement(long time, long now, boolean movement) {
        // A shade can announce the pane before the dismiss-shade action becomes available.
        if (blockedAt < 0 || time - blockedAt < 1000 || time > now || now - time > 500) {
            firstFrame = -1;
            return false;
        }
        if (movement) return true;
        // Some lists omit deltas. One isolated layout/restore is not enough evidence.
        if (firstFrame < 0 || time - firstFrame > 2000) firstFrame = time;
        return time - firstFrame >= 350;
    }
}
