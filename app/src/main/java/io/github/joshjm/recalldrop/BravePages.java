package io.github.joshjm.recalldrop;

import static android.view.accessibility.AccessibilityEvent.CONTENT_CHANGE_TYPE_SUBTREE;
import static android.view.accessibility.AccessibilityEvent.CONTENT_CHANGE_TYPE_TEXT;

final class BravePages {
    static final String PACKAGE = "com.brave.browser";
    private long first = -1;

    void reset() { first = -1; }

    // Brave can signal a page change as two consecutive updates about 100 ms apart.
    // Retain only the timestamp, never the event or the contents of either view.
    boolean accept(long time, String type, int change) {
        long previous = first;
        first = "android.widget.EditText".equals(type) && change == CONTENT_CHANGE_TYPE_TEXT ? time : -1;
        if (previous < 0) return false;
        long gap = time - previous;
        boolean exact = "android.widget.FrameLayout".equals(type) && change == CONTENT_CHANGE_TYPE_SUBTREE;
        boolean matched = exact && gap >= 75 && gap <= 200;
        Diagnostics.trace().browser(matched, exact, gap);
        return matched;
    }
}
