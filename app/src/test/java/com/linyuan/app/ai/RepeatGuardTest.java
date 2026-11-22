package com.linyuan.app.ai;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class RepeatGuardTest {

    private static String repeat(char ch, int n) {
        StringBuilder sb = new StringBuilder(n);
        for (int i = 0; i < n; ++i) sb.append(ch);
        return sb.toString();
    }

    @Test
    public void doesNotTripBelowMinChars() {
        RepeatGuard guard = new RepeatGuard(new RepeatGuard.Params(100, 50, 200, 3));
        assertFalse(guard.append(repeat('a', 99)));
        assertFalse(guard.isTripped());
        assertEquals(99, guard.length());
    }

    @Test
    public void tripsOnRepeatedFragment() {
        RepeatGuard guard = new RepeatGuard(new RepeatGuard.Params(100, 50, 200, 3));
        assertTrue(guard.append(repeat('a', 200)));
        assertTrue(guard.isTripped());
        assertEquals(4, guard.hitCount());
        assertEquals(50, guard.hitSample().length());
    }

    @Test
    public void ignoresLowInformationFragments() {
        RepeatGuard guard = new RepeatGuard(new RepeatGuard.Params(100, 50, 200, 3));
        assertFalse(guard.append(repeat(' ', 200)));
        assertFalse(guard.isTripped());
    }

    @Test
    public void doesNotTripOnShortInput() {
        RepeatGuard guard = new RepeatGuard(new RepeatGuard.Params(100, 50, 400, 3));
        assertFalse(guard.append(repeat('a', 100)));
        assertFalse(guard.isTripped());
    }

    @Test
    public void resetClearsState() {
        RepeatGuard guard = new RepeatGuard(new RepeatGuard.Params(100, 50, 200, 3));
        assertTrue(guard.append(repeat('a', 200)));
        guard.reset();
        assertFalse(guard.isTripped());
        assertEquals(0, guard.length());
        assertEquals(0, guard.hitCount());
        assertEquals("", guard.hitSample());
        assertEquals(0, guard.hitSample().length());
    }

    @Test
    public void appendAfterTripKeepsBufferButReturnsFalse() {
        RepeatGuard guard = new RepeatGuard(new RepeatGuard.Params(100, 50, 200, 3));
        assertTrue(guard.append(repeat('a', 200)));
        assertFalse(guard.append("tail"));
        assertTrue(guard.isTripped());
        assertEquals(204, guard.length());
    }

    @Test
    public void paramsClampToSafeMinimums() {
        RepeatGuard.Params p = new RepeatGuard.Params(1, 1, 1, 1);
        assertEquals(100, p.minChars);
        assertEquals(50, p.repLen);
        assertEquals(100, p.winChars);
        assertEquals(2, p.maxRep);
    }
}
