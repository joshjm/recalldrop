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
        for (int t = 0; t <= 7_000; t += 16) {
            if (counter.accept(t, 5)) triggers.add(t);
        }
        assertEquals(1, triggers.size());
        assertTrue(triggers.get(0) >= 4000 && triggers.get(0) < 6000);
        assertEquals(0, counter.delay(7300));
    }

    @Test public void ordinarySwipesCountOnceAndWaitForTheGestureToSettle() {
        ScrollCounter counter = new ScrollCounter();
        counter.reset(0);
        for (int t = 1000; t < 2000; t += 40) assertFalse(counter.accept(t, 2));
        assertTrue(counter.accept(2600, 2));
        assertFalse(counter.accept(2850, 2));
        assertTrue(counter.delay(3000) > 0);
        assertEquals(0, counter.delay(3200));
    }

    @Test public void initialLayoutAndDisabledScrollDoNotArmAReview() {
        ScrollCounter counter = new ScrollCounter();
        counter.reset(500);
        assertFalse(counter.accept(900, 1));
        assertFalse(counter.accept(1400, 0));
        assertTrue(counter.accept(1500, 1));
        counter.reset(1650);
        assertFalse(counter.accept(1660, 1));
        assertTrue(counter.accept(2600, 1));
    }
}
