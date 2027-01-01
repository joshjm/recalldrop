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

    @Test public void timerResetClearsPartialSwipesAndPendingScrollSettle() {
        for (int swipes : new int[]{4, 5}) {
            ScrollCounter counter = new ScrollCounter();
            counter.reset(0);
            for (int i = 1; i <= swipes; i++) assertEquals(i == 5, counter.accept(i * 1000, 5, i));
            long timer = swipes * 1000L + 100;
            if (swipes == 5) assertTrue(counter.delay(timer) > 0);
            counter.reset(timer);
            assertEquals(0, counter.delay(timer));
            for (int i = 1; i <= 5; i++) assertEquals(i == 5, counter.accept(timer + i * 1000, 5, i));
        }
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
}
