package io.github.joshjm.recalldrop;

import org.junit.Test;

import static androidx.core.view.accessibility.AccessibilityEventCompat.CONTENT_CHANGE_TYPE_PANE_APPEARED;
import static androidx.core.view.accessibility.AccessibilityEventCompat.CONTENT_CHANGE_TYPE_PANE_DISAPPEARED;
import static org.junit.Assert.*;

public class KeyboardWindowTest {
    private final KeyboardWindow keyboard = new KeyboardWindow();

    @Test public void matchingPaneDismissalRestoresTheHostWithoutAnotherActivityEvent() {
        String layout = "android.widget.LinearLayout";
        assertTrue(keyboard.handle(layout, CONTENT_CHANGE_TYPE_PANE_APPEARED, false));
        assertTrue(keyboard.visible());
        assertTrue(keyboard.handle("android.inputmethodservice.SoftInputWindow", 0, true));
        assertTrue(keyboard.handle("android.widget.FrameLayout", CONTENT_CHANGE_TYPE_PANE_APPEARED, false));
        assertTrue(keyboard.handle("android.widget.FrameLayout", CONTENT_CHANGE_TYPE_PANE_DISAPPEARED, false));
        assertTrue(keyboard.handle("android.view.View", 0, false));
        assertTrue(keyboard.visible());
        assertTrue(keyboard.handle(layout, CONTENT_CHANGE_TYPE_PANE_DISAPPEARED, false));
        assertFalse(keyboard.visible());
    }

    @Test public void simpleKeyboardClosesWithAViewButAnImeActivityIsNotAKeyboard() {
        assertTrue(keyboard.handle("android.view.View", 0, false));
        assertTrue(keyboard.handle("android.inputmethodservice.SoftInputWindow", 0, true));
        assertTrue(keyboard.visible());
        assertTrue(keyboard.handle("android.view.View", 0, false));
        assertFalse(keyboard.visible());
        assertFalse(keyboard.handle("example.SettingsActivity", 0, true));
        assertFalse(keyboard.handle("android.widget.LinearLayout", CONTENT_CHANGE_TYPE_PANE_APPEARED, true));
    }

    @Test public void missingCloseNeedsAPositiveInsetsObservationInTheSameKeyboardSession() {
        String type = "android.inputmethodservice.SoftInputWindow";
        assertTrue(keyboard.handle(type, 0, true));
        assertFalse(keyboard.closedByInsets(false));
        assertFalse(keyboard.closedByInsets(false));
        assertTrue(keyboard.visible());
        assertFalse(keyboard.closedByInsets(true));
        keyboard.clear();
        assertTrue(keyboard.handle(type, 0, true));
        assertFalse(keyboard.closedByInsets(false));
        assertFalse(keyboard.closedByInsets(true));
        assertFalse(keyboard.closedByInsets(true));
        assertTrue(keyboard.closedByInsets(false));
        assertFalse(keyboard.visible());
        assertFalse(keyboard.closedByInsets(false));
    }

    @Test public void insetsCanCatchKeyboardOpeningDuringLoadWithoutWaitingForAWindowEvent() {
        keyboard.shownByInsets();
        assertTrue(keyboard.visible());
        assertFalse(keyboard.closedByInsets(true));
        assertTrue(keyboard.closedByInsets(false));
        assertFalse(keyboard.visible());
    }
}
