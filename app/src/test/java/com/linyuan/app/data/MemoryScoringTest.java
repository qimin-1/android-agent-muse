package com.linyuan.app.data;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class MemoryScoringTest {

    private static final long NOW = 1_700_000_000_000L;
    private static final long DAY = 86_400_000L;

    @Test
    public void displayScoreFavorsFreshAndUsedItems() {
        double fresh = MemoryScoring.displayScore(5, NOW, NOW, 0, 0.9, 0.3, 0.2, NOW);
        double old = MemoryScoring.displayScore(5, NOW - 100 * DAY, NOW - 100 * DAY, 0, 0.9, 0.3, 0.2, NOW);
        assertTrue("新的应当高于旧的", fresh > old);

        double used = MemoryScoring.displayScore(5, NOW, NOW, 99, 0.9, 0.3, 0.2, NOW);
        double unused = MemoryScoring.displayScore(5, NOW, NOW, 0, 0.9, 0.3, 0.2, NOW);
        assertTrue("常用的应当高于不常用的", used > unused);
    }

    @Test
    public void displayScoreUsesDefaultsForBadSettings() {
        double a = MemoryScoring.displayScore(5, NOW, NOW, 0, 0, 0, 0, NOW);
        double b = MemoryScoring.displayScore(5, NOW, NOW, 0, 0.95, 0.3, 0.2, NOW);
        assertEquals(a, b, 1e-12);
    }

    @Test
    public void displayScoreClampsFutureTimestampsToZeroAge() {
        double future = MemoryScoring.displayScore(5, NOW + 5 * DAY, NOW, 0, 0.9, 0.3, 0.2, NOW);
        double today = MemoryScoring.displayScore(5, NOW, NOW, 0, 0.9, 0.3, 0.2, NOW);
        assertEquals(today, future, 1e-12);
    }

    @Test
    public void useBonusIsCapped() {
        double many = MemoryScoring.displayScore(0, NOW, NOW, 1_000_000, 1, 1, 1, NOW);
        double more = MemoryScoring.displayScore(0, NOW, NOW, 100_000_000, 1, 1, 1, NOW);
        assertEquals(many, more, 1e-12);
    }

    @Test
    public void relevanceScoreCombinesWeightsExactly() {
        long lastUsed = NOW - 2 * DAY;
        double decay = 0.9;
        double expected = 3 * 0.3 + 0.5 * 0.5 + Math.pow(decay, 2) * 0.2;
        assertEquals(expected,
                MemoryScoring.relevanceScore(3, 0.5, lastUsed, lastUsed, decay, 0.3, 0.5, 0.2, NOW),
                1e-12);
    }

    @Test
    public void relevanceScoreFallsBackToCreatedAtWhenNeverUsed() {
        long created = NOW - 3 * DAY;
        double decay = 0.5;
        double expected = 1 * 0.4 + 0 + Math.pow(decay, 3) * 0.6;
        assertEquals(expected,
                MemoryScoring.relevanceScore(1, 0, 0, created, decay, 0.4, 0, 0.6, NOW),
                1e-12);
    }
}
