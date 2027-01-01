package io.github.joshjm.recalldrop;

import org.junit.Test;

import static org.junit.Assert.*;

public class ReviewTest {
    @Test public void outsideGestureMustBeginAFullSecondAfterTheCurrentQuestionAppears() {
        assertTrue(Review.blockOutsideTap(-1, 20_000));
        assertTrue(Review.blockOutsideTap(20_000, 19_900));
        assertTrue(Review.blockOutsideTap(20_000, 20_999));
        assertFalse(Review.blockOutsideTap(20_000, 21_000));
        assertTrue(Review.blockOutsideTap(20_800, 21_000));
    }
}
