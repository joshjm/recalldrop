package io.github.joshjm.recalldrop;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.*;

public class ScrollCounterTest {
    @Test public void aBusyFeedCountsAtMostOncePerWindowAndDispatchesOnce() {
        ScrollCounter counter = new ScrollCounter();
        counter.reset(0);
        List<Integer> triggers = new ArrayList<>();
        for (int t = 0; t <= 10_000; t += 16) {
            if (counter.accept(t, 5, -1)) triggers.add(t);
        }
        assertEquals(1, triggers.size());
        assertTrue(triggers.get(0) >= 5000 && triggers.get(0) < 8000);
        assertEquals(0, counter.delay(10000));
    }

    @Test public void ordinarySwipesCountOnceAndWaitForTheGestureToSettle() {
        ScrollCounter counter = new ScrollCounter();
        counter.reset(0);
        for (int t = 1000; t < 2500; t += 40) assertFalse(counter.accept(t, 2, -1));
        assertTrue(counter.accept(2700, 2, -1));
        assertFalse(counter.accept(2850, 2, -1));
        assertTrue(counter.delay(3000) > 0);
        assertEquals(0, counter.delay(3200));
    }

    @Test public void pendingLayoutFramesExtendSettlementButNotTheHardDeadline() {
        ScrollCounter counter = new ScrollCounter();
        counter.reset(0);
        assertTrue(counter.accept(1000, 1, 1));
        counter.confirmLayoutAt(1250);
        assertEquals(250, counter.delay(1350));
        counter.confirmLayoutAt(2960);
        assertEquals(0, counter.delay(3000));
        counter.resetCount(3100);
        counter.confirmLayoutAt(4100);
        counter.confirmLayoutAt(4250);
        assertTrue(counter.accept(4100, 1, -1, true));
        assertEquals(150, counter.delay(4450));
        counter.navigate(4460);
        assertEquals(0, counter.delay(4460));
    }
    @Test public void initialLayoutAndDisabledScrollDoNotArmAReview() {
        ScrollCounter counter = new ScrollCounter();
        counter.reset(500);
        assertFalse(counter.accept(900, 1, -1));
        assertFalse(counter.accept(1400, 0, -1));
        assertTrue(counter.accept(1500, 1, -1));
        counter.reset(1650);
        assertFalse(counter.accept(1660, 1, -1));
        assertTrue(counter.accept(2600, 1, -1));
    }

    @Test public void openingPostsAndRestoringTheFeedPreservesOnlyActualSwipes() {
        ScrollCounter counter = new ScrollCounter();
        counter.reset(0);
        for (int t : new int[]{900, 1390, 1880}) assertFalse(counter.accept(t, 5, -1));
        counter.navigate(3000);
        assertFalse(counter.accept(2958, 5, -1, true));
        assertFalse(counter.accept(3160, 5, -1, true));
        assertFalse(counter.accept(3680, 5, -1, true));
        assertFalse(counter.accept(4100, 5, -1));
        counter.navigate(5100);
        assertFalse(counter.accept(5260, 5, -1, true));
        assertTrue(counter.accept(6200, 5, -1, true));
    }

    @Test public void navigationDoesNotCancelAnAlreadyEarnedReviewOrRestartTheRamp() {
        ScrollCounter counter = new ScrollCounter();
        counter.startSession(ScrollRamp.Mode.INTENSE);
        counter.reset(0);
        for (int i = 1; i <= 5; i++) {
            counter.navigate(i * 30_000L - 900);
            assertEquals(i == 5, counter.accept(i * 30_000L, 6, -1));
        }
        counter.navigate(150_100);
        assertEquals(250, counter.delay(150_100));
        assertFalse(counter.accept(150_160, 6, -1, true));
        assertEquals(0, counter.delay(150_350));
    }

    @Test public void aWindowAnnouncementDoesNotHideRealPageChanges() {
        ScrollCounter counter = new ScrollCounter();
        counter.reset(0);
        for (int i = 1; i <= 5; i++) {
            long t = 700 + i * 490L;
            counter.navigate(t);
            assertEquals(i == 5, counter.accept(t + 80, 5, i));
        }
    }

    @Test public void returningFocusAfterACardUsesTheNormalPostReviewGuard() {
        ScrollCounter counter = new ScrollCounter();
        counter.resetCount(2000);
        counter.resume(2000);
        counter.navigate(2020);
        assertFalse(counter.accept(2060, 1, -1, true));
        assertTrue(counter.accept(2650, 1, -1, true));
    }

    @Test public void timerResetClearsPartialSwipesAndPendingScrollSettle() {
        for (int swipes : new int[]{4, 5}) {
            ScrollCounter counter = new ScrollCounter();
            counter.reset(0);
            for (int i = 1; i <= swipes; i++) assertEquals(i == 5, counter.accept(i * 1000, 5, i));
            long timer = swipes * 1000L + 100;
            if (swipes == 5) assertTrue(counter.delay(timer) > 0);
            counter.resetCount(timer);
            assertEquals(0, counter.delay(timer));
            for (int i = 1; i <= 5; i++) assertEquals(i == 5, counter.accept(timer + i * 1000, 5, i));
        }
    }

    @Test public void repeatedSystemPaneWithNoCloseCanResumeAtFourOfFive() {
        ScrollCounter counter = new ScrollCounter();
        PaneRecovery pane = new PaneRecovery();
        counter.reset(0);
        for (int t = 1000; t <= 4000; t += 1000) assertFalse(counter.accept(t, 5, -1));
        for (int t : new int[]{4200, 4600}) {
            pane.blocked(t);
            counter.pauseForPane(t);
            assertFalse(pane.hostMovement(t + 300, t + 300, true));
        }
        assertFalse(pane.hostMovement(4900, 6200, true));
        assertTrue(pane.hostMovement(6200, 6201, true));
        counter.resumeFromPane(6201);
        assertTrue(counter.accept(6200, 5, -1));
        assertEquals(350, counter.delay(6200));
    }

    @Test public void aPaneCannotReplayPendingTriggersOrOldProgress() {
        ScrollCounter counter = new ScrollCounter();
        counter.reset(0);
        assertTrue(counter.accept(1000, 1, 1));
        counter.pauseForPane(1100);
        assertEquals(0, counter.delay(1200));
        counter.resumeFromPane(2500);
        assertFalse(counter.accept(2600, 1, 1));
        assertFalse(counter.accept(3200, 2, 2));
        counter.pauseForPane(3500);
        counter.resumeFromPane(185_500);
        assertFalse(counter.accept(185_501, 2, 3));
        assertTrue(counter.accept(186_501, 2, 4));
    }

    @Test public void recoveryNeedsRecentMotionNotAnIsolatedLayoutOrAnExpiredHost() {
        PaneRecovery pane = new PaneRecovery();
        assertFalse(pane.hostMovement(2000, 2001, true));
        pane.blocked(2000);
        assertFalse(pane.hostMovement(3000, 3001, false));
        assertFalse(pane.hostMovement(3050, 3051, false));
        assertTrue(pane.hostMovement(3420, 3422, false));
        pane.clear();
        assertFalse(pane.hostMovement(4000, 4010, true));
    }

    @Test public void countsFiveRapidSwipesWhetherTheFeedReportsFramesPagesOrBoth() {
        for (String mode : List.of("frames", "pages", "both", "selected")) {
            ScrollCounter counter = new ScrollCounter();
            counter.reset(0);
            List<Integer> triggered = new ArrayList<>();
            for (int page = 1; page <= 5; page++) {
                int t = 800 + 490 * (page - 1);
                if (!mode.equals("selected")) {
                    for (int frame = 0; frame < 5; frame++) {
                        if (counter.accept(t + frame * 31L, 5, mode.equals("frames") ? -1 : page)) {
                            triggered.add(page);
                        }
                    }
                }
                if (mode.equals("both") || mode.equals("selected")) {
                    if (counter.accept(t + 140, 5, page)) triggered.add(page);
                }
            }
            assertEquals(mode, List.of(5), triggered);
        }
    }

    @Test public void pageChangesIgnoreDuplicatesButAllowMovingBackwards() {
        ScrollCounter counter = new ScrollCounter();
        counter.reset(0);
        assertFalse(counter.accept(100, 2, 0));
        assertFalse(counter.accept(1000, 2, 1));
        assertFalse(counter.accept(3900, 2, 1));
        assertTrue(counter.accept(4100, 2, 0));
        assertEquals(-1, ScrollCounter.pageIndex(false, 5, 5, 9, 50));
        assertEquals(-1, ScrollCounter.pageIndex(true, 5, 5, 5, 5));
        assertEquals(5, ScrollCounter.pageIndex(true, 5, -1, -1, 50));
    }

    @Test public void aListCanScrollWithoutChangingItsVisibleItemIndex() {
        ScrollCounter counter = new ScrollCounter();
        counter.reset(0);
        for (int i = 1; i <= 5; i++) {
            int page = ScrollCounter.pageIndex(false, 1, 1, 1, 50_000);
            assertEquals(i == 5, counter.accept(i * 1000, 5, page));
        }
    }

    @Test public void aListAndPagerReportingTheSameSwipeCountOnceInEitherOrder() {
        for (boolean listFirst : new boolean[]{true, false}) {
            ScrollCounter counter = new ScrollCounter();
            counter.reset(0);
            for (int i = 1; i <= 5; i++) {
                long t = 500 + i * 490L;
                assertEquals(i == 5, counter.accept(t, 5, listFirst ? -1 : i));
                assertFalse(counter.accept(t + 245, 5, listFirst ? i : -1));
            }
        }
    }

    @Test public void aSnappingListWithSlowSettlingFramesCountsEachDragOnce() {
        ScrollCounter counter = new ScrollCounter();
        counter.reset(0);
        int[][] drags = {
                {0, 121, 268, 372},
                {1249, 1396, 1593, 1751, 1958},
                {2884, 3062, 3212, 3427, 3609},
                {4300, 4420, 4570, 4780},
                {5600, 5750, 5930}
        };
        for (int i = 0; i < drags.length; i++) {
            for (int time : drags[i]) {
                assertEquals(i == 4 && time == 5600, counter.accept(1000 + time, 5, -1));
            }
        }
    }

    @Test public void intermediatePageIndicesAreOneSwipeButTheNextSwipeStillCounts() {
        ScrollCounter counter = new ScrollCounter();
        counter.reset(0);
        for (int i = 0; i <= 6; i++) assertFalse(counter.accept(1000 + i * 36, 2, i + 1));
        assertTrue(counter.accept(1490, 2, 8));
    }

    @Test public void returningToANonzeroPageDoesNotCountTheDragAndTheLandingTwice() {
        ScrollCounter counter = new ScrollCounter();
        counter.reset(0);
        for (int swipe = 0; swipe < 5; swipe++) {
            long start = 1000 + swipe * 1400L;
            boolean triggered = false;
            for (int offset : new int[]{0, 117, 246, 348, 483, 616, 718}) {
                int index = 48 + swipe + (offset < 483 ? 0 : 1);
                int page = ScrollCounter.pageIndex(true, -1, index, index, 100);
                triggered |= counter.accept(start + offset, 5, page);
            }
            assertEquals(swipe == 4, triggered);
        }
    }

    @Test public void anIsolatedRepeatDoesNotHideTheNextFastSwipe() {
        ScrollCounter counter = new ScrollCounter();
        counter.reset(0);
        assertFalse(counter.accept(1000, 2, 48));
        assertFalse(counter.accept(1410, 2, 48));
        assertTrue(counter.accept(1490, 2, 49));
    }

    @Test public void aPageReportedAgainAfterReviewIsNotANewSwipe() {
        ScrollCounter counter = new ScrollCounter();
        counter.reset(0);
        assertTrue(counter.accept(1000, 1, 6));
        assertFalse(counter.accept(1050, 1, 7));
        counter.resetCount(2000);
        counter.resume(2000);
        assertFalse(counter.accept(2700, 1, 7));
        assertTrue(counter.accept(2800, 1, 8));
        counter.reset(3000);
        assertTrue(counter.accept(4000, 1, 8));
    }

    @Test public void pagerWhileReviewingUpdatesTheBaselineButNotTheCount() {
        ScrollCounter counter = new ScrollCounter();
        counter.reset(0);
        assertTrue(counter.accept(1000, 1, 6));
        counter.resetCount(1400);
        counter.observePage(1910, 7);
        counter.observePage(1800, 6);
        counter.resetCount(2300);
        counter.resume(2300);
        assertFalse(counter.accept(3580, 1, 7));
        assertTrue(counter.accept(4100, 1, 8));
    }

    @Test public void samePageTailAfterReviewDoesNotStartANewListGesture() {
        ScrollCounter counter = new ScrollCounter();
        counter.reset(0);
        assertTrue(counter.accept(1000, 1, 6));
        counter.resetCount(2000);
        counter.resume(2000);
        for (int t = 2050; t <= 2550; t += 100) assertFalse(counter.accept(t, 1, 6));
        assertFalse(counter.accept(2600, 1, -1));
        assertTrue(counter.accept(3100, 1, -1));
    }

    @Test public void distinctSelectionsStillCountAtTheEndOfContinuousDepartureFrames() {
        ScrollCounter counter = new ScrollCounter();
        counter.reset(0);
        for (int page = 1; page <= 5; page++) {
            int time = page * 1000;
            assertEquals(page == 5, counter.accept(time, 5, page, false, Trace.Signal.SELECTION, Trace.OFF, 0));
            for (int offset = 150; offset <= 900; offset += 150) {
                assertFalse(counter.accept(time + offset, 5, page));
            }
        }
    }

    @Test public void firstSelectionAfterWarmResumeDoesNotDoubleCountTheDeparturePage() {
        ScrollCounter counter = new ScrollCounter();
        counter.reset(0);
        for (int time : new int[]{1000, 1117, 1246, 1348}) assertFalse(counter.accept(time, 2, 48));
        assertFalse(counter.accept(1483, 2, 49, false, Trace.Signal.SELECTION, Trace.OFF, 0));
        assertTrue(counter.accept(2000, 2, 50, false, Trace.Signal.SELECTION, Trace.OFF, 0));
    }

    @Test public void aFlingBehindTheCardNeedsANewBurstOrSustainedScrolling() {
        for (boolean continuous : new boolean[]{false, true}) {
            ScrollCounter counter = new ScrollCounter();
            counter.reset(0);
            assertTrue(counter.accept(1000, 1, -1));
            counter.resetCount(3000);
            counter.resume(3000);
            for (int t = 3050; t < 5700; t += 90) assertFalse(counter.accept(t, 1, -1));
            if (continuous) {
                int triggers = 0;
                for (int t = 5700; t < 9500; t += 90) {
                    if (counter.accept(t, 1, -1)) triggers++;
                }
                assertEquals(1, triggers);
                assertEquals(0, counter.delay(9500));
            } else {
                assertTrue(counter.accept(6000, 1, -1));
            }
        }
    }
}
