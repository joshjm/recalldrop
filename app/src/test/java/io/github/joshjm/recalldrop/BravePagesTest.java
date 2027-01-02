package io.github.joshjm.recalldrop;

import org.junit.Test;

import java.util.List;

import static android.view.accessibility.AccessibilityEvent.CONTENT_CHANGE_TYPE_SUBTREE;
import static android.view.accessibility.AccessibilityEvent.CONTENT_CHANGE_TYPE_TEXT;
import static org.junit.Assert.*;

public class BravePagesTest {
    private static final String FIELD = "android.widget.EditText";
    private static final String FRAME = "android.widget.FrameLayout";
    private final BravePages pages = new BravePages();

    @Test public void addressMustBeAnExactYoutubeShortAndNeverJustContainOne() {
        String id = "a1B_3d-eFGh";
        for (String base : List.of("m.youtube.com", "https://www.youtube.com", "YOUTUBE.COM")) {
            assertEquals(id, BraveShorts.identify(base + "/shorts/" + id + "?feature=share"));
        }
        assertNull(BraveShorts.identify(null));
        for (String invalid : List.of("youtube.com/watch?v=" + id, "example.org/?youtube.com/shorts/" + id,
                "https://youtube.com.example/shorts/" + id, "youtube.com@elsewhere.test/shorts/" + id,
                "https://user@youtube.com/shorts/" + id, "http://youtube.com/shorts/" + id,
                "m.youtube.com/shorts/short", "youtube.com/shorts/" + id + "/more",
                "youtube.com/shorts/" + id + "a", "youtube.com/Shorts/" + id)) {
            assertNull(invalid, BraveShorts.identify(invalid));
        }
    }

    @Test public void openingRevisitingAndLosingTheAddressNeverCountAsASwipe() {
        BraveShorts shorts = new BraveShorts();
        assertFalse(shorts.changed(1, "a"));
        assertFalse(shorts.changed(1, "a"));
        assertTrue(shorts.changed(1, "b"));
        assertTrue(shorts.matches(1, "b"));
        assertFalse(shorts.matches(1, "a"));
        assertFalse(shorts.matches(2, "b"));
        assertFalse(shorts.changed(2, "c"));
        assertFalse(shorts.changed(2, null));
        assertFalse(shorts.changed(2, "d"));
        shorts.clear();
        assertFalse(shorts.changed(2, "e"));
        assertTrue(shorts.changed(2, "f"));
    }

    @Test public void incidentalUpdateBeforeTextAndTransientMissingBarCannotStealOrRepeatShorts() {
        BraveShorts shorts = new BraveShorts();
        assertFalse(shorts.changed(1, "initial"));
        for (int i = 1; i <= 13; i++) {
            if (i % 4 == 0) {
                assertTrue(shorts.retryMissingBar());
                assertFalse(shorts.matches(1, String.valueOf(i - 1)));
            }
            assertTrue(shorts.changed(1, String.valueOf(i)));
            assertFalse(shorts.changed(1, String.valueOf(i)));
        }
        assertTrue(shorts.retryMissingBar());
        assertTrue(shorts.retryMissingBar());
        assertFalse(shorts.retryMissingBar());
        shorts.clear();
        assertFalse(shorts.changed(1, "return"));
    }

    @Test public void exactPairCountsOnceAndSharesTheNormalScrollThreshold() {
        ScrollCounter counter = new ScrollCounter();
        counter.reset(0);
        for (int i = 1; i <= 5; i++) {
            long start = 1000L * i;
            assertFalse(pages.accept(start, FIELD, CONTENT_CHANGE_TYPE_TEXT));
            long end = start + (i % 2 == 0 ? 99 : 127);
            assertTrue(pages.accept(end, FRAME, CONTENT_CHANGE_TYPE_SUBTREE));
            assertEquals(i == 5, counter.accept(end, 5, -1));
            assertFalse(pages.accept(end + 10, FRAME, CONTENT_CHANGE_TYPE_SUBTREE));
            assertFalse(counter.accept(end + 120, 5, -1));
        }
    }

    @Test public void unrelatedUpdatesAndInterruptedPairsDoNotCount() {
        assertFalse(pages.accept(10, FRAME, 0));
        assertFalse(pages.accept(120, FRAME, CONTENT_CHANGE_TYPE_SUBTREE | CONTENT_CHANGE_TYPE_TEXT));
        assertFalse(pages.accept(200, FIELD, CONTENT_CHANGE_TYPE_TEXT));
        assertFalse(pages.accept(210, FRAME, CONTENT_CHANGE_TYPE_SUBTREE));
        assertFalse(pages.accept(400, FIELD, CONTENT_CHANGE_TYPE_TEXT));
        assertFalse(pages.accept(900, FRAME, CONTENT_CHANGE_TYPE_SUBTREE));
        assertFalse(pages.accept(1200, FIELD, CONTENT_CHANGE_TYPE_TEXT));
        assertFalse(pages.accept(1250, "android.view.View", CONTENT_CHANGE_TYPE_SUBTREE));
        assertFalse(pages.accept(1310, FRAME, CONTENT_CHANGE_TYPE_SUBTREE));
        assertFalse(pages.accept(1500, FIELD, CONTENT_CHANGE_TYPE_TEXT));
        pages.reset();
        assertFalse(pages.accept(1610, FRAME, CONTENT_CHANGE_TYPE_SUBTREE));
    }

    @Test public void measuredJitterIsAcceptedOnlyWithinTheExactPairWindow() {
        for (int gap : new int[]{74, 75, 183, 200, 201}) {
            long start = gap * 1000L;
            assertFalse(pages.accept(start, FIELD, CONTENT_CHANGE_TYPE_TEXT));
            assertEquals("gap " + gap, gap >= 75 && gap <= 200,
                    pages.accept(start + gap, FRAME, CONTENT_CHANGE_TYPE_SUBTREE));
        }
        assertFalse(pages.accept(300_000, FIELD, CONTENT_CHANGE_TYPE_TEXT));
        assertFalse(pages.accept(300_183, FRAME, CONTENT_CHANGE_TYPE_TEXT | CONTENT_CHANGE_TYPE_SUBTREE));
    }
}
