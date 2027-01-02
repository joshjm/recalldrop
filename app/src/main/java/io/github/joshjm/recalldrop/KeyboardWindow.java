package io.github.joshjm.recalldrop;

import static androidx.core.view.accessibility.AccessibilityEventCompat.CONTENT_CHANGE_TYPE_PANE_APPEARED;
import static androidx.core.view.accessibility.AccessibilityEventCompat.CONTENT_CHANGE_TYPE_PANE_DISAPPEARED;

final class KeyboardWindow {
    private boolean visible;
    private boolean confirmedVisible;
    private String openingPane;

    boolean visible() { return visible; }

    void shownByInsets() {
        visible = true;
        confirmedVisible = true;
    }

    void clear() {
        visible = false;
        confirmedVisible = false;
        openingPane = null;
    }

    // Insets can be false during the opening animation or unavailable on a device.
    // Only an observed transition can substitute for a missing close event.
    boolean closedByInsets(boolean shown) {
        if (!visible) return false;
        if (shown) confirmedVisible = true;
        if (shown || !confirmedVisible) return false;
        clear();
        return true;
    }

    // Some keyboards announce a pane before SoftInputWindow and only that pane on hide.
    // A nested panel disappearing must not re-enable reviews while the keyboard is up.
    boolean handle(String type, int changes, boolean fullScreen) {
        if ("android.inputmethodservice.SoftInputWindow".equals(type)) {
            visible = true;
        } else if (fullScreen) {
            return false;
        } else if ((changes & CONTENT_CHANGE_TYPE_PANE_APPEARED) != 0) {
            if (!visible) openingPane = type;
            visible = true;
        } else if ((changes & CONTENT_CHANGE_TYPE_PANE_DISAPPEARED) != 0) {
            if (type.equals(openingPane)) clear();
        } else if ("android.view.View".equals(type)) {
            if (openingPane == null) clear();
        } else {
            return false;
        }
        return true;
    }
}
