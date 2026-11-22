package com.linyuan.app.core;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class InterruptionPlanTest {

    @Test public void noTextKeepsPendingUntouched() {
        InterruptionPlan p = InterruptionPlan.of(null, 10000, 5000);
        assertFalse(p.hasText);
        assertNull(p.text);
        assertNull(p.rest);
        assertEquals(0.5f, p.playedRatio, 0.0001f);
    }

    @Test public void unknownDurationStartsFromZero() {
        InterruptionPlan p = InterruptionPlan.of("abcdef", 0, 700);
        assertEquals(0f, p.playedRatio, 0.0001f);
        assertEquals("abcdef", p.rest);
    }

    @Test public void halfPlayedKeepsSecondHalf() {
        InterruptionPlan p = InterruptionPlan.of("abcdef", 1000, 500);
        assertEquals(0.5f, p.playedRatio, 0.0001f);
        assertEquals("def", p.rest);
        assertEquals("abcdef", p.text);
    }

    @Test public void positionBeyondDurationClampsToOne() {
        InterruptionPlan p = InterruptionPlan.of("abcdef", 1000, 5000);
        assertEquals(1f, p.playedRatio, 0.0001f);
        assertNull(p.rest);
    }

    @Test public void negativePositionClampsToZero() {
        InterruptionPlan p = InterruptionPlan.of("abcdef", 1000, -20);
        assertEquals(0f, p.playedRatio, 0.0001f);
        assertEquals("abcdef", p.rest);
    }

    @Test public void blankRemainderBecomesNull() {
        InterruptionPlan p = InterruptionPlan.of("    ", 1000, 0);
        assertTrue(p.hasText);
        assertNull(p.rest);
    }
}
