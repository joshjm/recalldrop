package io.github.joshjm.recalldrop;

import org.junit.Test;

import static io.github.joshjm.recalldrop.ScrollRamp.Mode.*;
import static org.junit.Assert.*;

public class ScrollRampTest {
    private final ScrollRamp ramp = new ScrollRamp();

    private void scroll(long start, long end) {
        for (long t = start; t <= end; t += 1000) ramp.swipe(t);
    }

    @Test public void fiveSwipeBaseReachesOneBeforeStackingAndStopsAtThree() {
        scroll(0, 299_000);
        assertEquals(5, ramp.threshold(STANDARD, 5));
        int[] expected = {1, 1, 1, 1, 2, 3, 3};
        for (int step = 1; step <= expected.length; step++) {
            long end = step * 300_000L;
            if (step == 1) ramp.swipe(end);
            else scroll(end - 299_000, end);
            assertEquals(Math.max(1, 5 - step), ramp.threshold(STANDARD, 5));
            assertEquals(expected[step - 1], ramp.cards(STANDARD, 5));
        }
    }

    @Test public void tenSecondsPerReelAdvancesAfterFiveActiveMinutes() {
        for (int t = 0; t < 300_000; t += 10_000) ramp.swipe(t);
        assertEquals(5, ramp.threshold(STANDARD, 5));
        ramp.swipe(300_000);
        assertEquals(4, ramp.threshold(STANDARD, 5));
    }

    @Test public void thirtySecondGapsCountButLongerGapsDoNot() {
        for (int t = 0; t <= 90_000; t += 30_000) ramp.swipe(t);
        ramp.swipe(120_001);
        assertEquals(1, ramp.cards(INTENSE, 1));
        ramp.swipe(150_001);
        assertEquals(2, ramp.cards(INTENSE, 1));
    }

    @Test public void gentleNeverStacksAndIntenseCapsAtFive() {
        scroll(0, 120_000);
        assertEquals(2, ramp.cards(INTENSE, 1));
        assertEquals(1, ramp.cards(STANDARD, 1));
        scroll(121_000, 600_000);
        assertEquals(5, ramp.cards(INTENSE, 1));
        assertEquals(2, ramp.threshold(GENTLE, 3));
        assertEquals(1, ramp.cards(GENTLE, 1));
        assertEquals(3, ramp.threshold(OFF, 3));
        assertEquals(1, ramp.cards(OFF, 1));
        assertEquals(0, ramp.threshold(INTENSE, 0));
        assertEquals(0, ramp.cards(INTENSE, 0));
    }

    @Test public void idleExcludedAndReviewTimeCannotAdvanceTheRamp() {
        scroll(0, 118_000);
        ramp.swipe(150_000);
        ramp.suspend();
        ramp.swipe(154_000);
        ramp.suspend();
        ramp.resume(190_000);
        ramp.swipe(191_000);
        assertEquals(1, ramp.cards(INTENSE, 1));
        ramp.swipe(192_000);
        assertEquals(2, ramp.cards(INTENSE, 1));
        ramp.swipe(491_999);
        assertEquals(2, ramp.cards(INTENSE, 1));
        ramp.swipe(791_999);
        assertEquals(1, ramp.cards(INTENSE, 1));
    }

    @Test public void progressSurvivesAppChangesButNotANewSession() {
        ScrollCounter counter = new ScrollCounter();
        counter.startSession(INTENSE);
        for (int t = 1000; t <= 120_000; t += 1000) {
            assertTrue(counter.accept(t, 1, -1));
            assertEquals(1, counter.cards());
            counter.reset(t);
        }
        assertTrue(counter.accept(121_000, 1, -1));
        assertEquals(2, counter.cards());
        counter.startSession(INTENSE);
        counter.reset(121_000);
        assertTrue(counter.accept(122_000, 1, -1));
        assertEquals(1, counter.cards());
    }

    @Test public void duplicateFramesDoNotBuildActiveTime() {
        ScrollCounter counter = new ScrollCounter();
        counter.startSession(INTENSE);
        counter.reset(0);
        for (int t = 1000; t < 180_000; t += 100) assertFalse(counter.accept(t, 3, 2));
        assertFalse(counter.accept(180_000, 3, 3));
        assertTrue(counter.accept(181_000, 3, 4));
        assertEquals(1, counter.cards());
    }

    @Test public void emptyLookupsAndRepeatedHostAnnouncementsDoNotFreezeActiveProgress() {
        ScrollCounter counter = new ScrollCounter();
        counter.startSession(INTENSE);
        counter.reset(0);
        for (int i = 0; i <= 12; i++) {
            long time = 1000 + i * 11_000L;
            assertTrue(counter.accept(time, 1, -1));
            assertEquals(i == 12 ? 2 : 1, counter.cards());
            counter.resetCount(time);
            counter.suspend();
            counter.resumeSession(time + 1000);
            counter.resumeSession(time + 5500);
        }
    }

    @Test public void burstEndsWhenEmptyOrAtLimitAndNeverRepeatsTheSameCard() {
        Card first = new Card(1, 0, "front", "back", 0);
        ReviewBurst burst = new ReviewBurst(3, first);
        assertEquals("1 of 3", burst.label("AnkiDroid"));
        assertFalse(burst.advance(null));
        assertTrue(burst.advance(new Card(1, 1, "another template", "back", 0)));
        assertFalse(burst.advance(new Card(1, 0, "reloaded", "back", 0)));
        assertTrue(burst.advance(new Card(2, 0, "last", "back", 0)));
        assertFalse(burst.hasRoom());
        assertFalse(burst.advance(new Card(3, 0, "extra", "back", 0)));
    }
}
