package io.github.joshjm.recalldrop;

import org.junit.Test;

import static org.junit.Assert.*;

public class ReviewTest {
    @Test public void onlyEligibleFeedPromptsCanMoveMediaToTheBackground() {
        String feed = "com.reddit.frontpage";
        for (Trace.Trigger trigger : new Trace.Trigger[]{Trace.Trigger.SCROLL, Trace.Trigger.TIMER, Trace.Trigger.WHEN_DUE}) {
            assertTrue(Review.useActivity(feed, true, trigger));
            assertFalse(Review.useActivity(feed, false, trigger));
            assertFalse(Review.useActivity(feed + ".other", true, trigger));
            assertFalse(Review.useActivity(null, true, trigger));
        }
        assertFalse(Review.useActivity(feed, true, Trace.Trigger.UNLOCK));
        assertFalse(Review.useActivity(feed, true, Trace.Trigger.MANUAL));
        assertFalse(Review.useActivity(feed, true, Trace.Trigger.NOTIFICATION));
    }

    @Test public void outsideGestureMustBeginAFullSecondAfterTheCurrentQuestionAppears() {
        assertTrue(Review.blockOutsideTap(-1, 20_000));
        assertTrue(Review.blockOutsideTap(20_000, 19_900));
        assertTrue(Review.blockOutsideTap(20_000, 20_999));
        assertFalse(Review.blockOutsideTap(20_000, 21_000));
        assertTrue(Review.blockOutsideTap(20_800, 21_000));
    }

    @Test public void aDragReturningToItsOriginAndACanceledPressAreNotTaps() {
        OutsideTap tap = new OutsideTap(10);
        tap.start(50, 10, true);
        tap.move(57, 20);
        tap.move(50, 10);
        assertFalse(tap.isTap());
        tap.start(50, 10, true);
        tap.cancel();
        assertFalse(tap.isTap());
        tap.start(50, 10, false);
        assertFalse(tap.isTap());
        tap.start(50, 10, true);
        tap.move(53, 14);
        assertTrue(tap.isTap());
    }
}
