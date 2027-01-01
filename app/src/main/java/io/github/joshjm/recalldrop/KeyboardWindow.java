package io.github.joshjm.recalldrop;

import static androidx.core.view.accessibility.AccessibilityEventCompat.CONTENT_CHANGE_TYPE_PANE_APPEARED;
import static androidx.core.view.accessibility.AccessibilityEventCompat.CONTENT_CHANGE_TYPE_PANE_DISAPPEARED;

final class KeyboardWindow {
    private boolean visible;
    private String openingPane;

    boolean visible() { return visible; }

    void clear() {
        visible = false;
        openingPane = null;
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
