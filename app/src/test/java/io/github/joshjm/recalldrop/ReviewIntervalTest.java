package io.github.joshjm.recalldrop;

import org.junit.Test;

import java.util.List;

import static org.junit.Assert.*;

public class ReviewIntervalTest {
    @Test public void customDurationsRoundTripWithoutLosingSeconds() {
        assertEquals("43 seconds", ReviewInterval.label(true, ReviewInterval.SECONDS.parse("43")));
        assertEquals("7 minutes", ReviewInterval.label(true, ReviewInterval.MINUTES.parse("7")));
        assertEquals("24 hours", ReviewInterval.label(true, ReviewInterval.HOURS.parse("24")));
        assertEquals("After 3 scrolls", ReviewInterval.label(false, ReviewInterval.SCROLLS.parse("3")));
        assertEquals("After 1 scroll", ReviewInterval.label(false, 1));
        assertEquals("Off", ReviewInterval.label(true, 0));
    }

    @Test public void invalidInputAndOverflowCannotBecomeAValidIntervalOrTurnItOff() {
        for (ReviewInterval unit : ReviewInterval.values()) {
            for (String invalid : List.of("", " ", "0", "-3", "1.5", "99999999999999", "" + (unit.max + 1))) {
                assertThrows(IllegalArgumentException.class, () -> unit.parse(invalid));
            }
        }
    }
}
