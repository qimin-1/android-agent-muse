package com.linyuan.app.groupchat;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** Behavior tests for the group-discussion start gates. */
public class GmStartGateTest {

    @Test
    public void busyTextIsStable() {
        assertEquals("这个群正在讨论中", GmStartGate.busy());
    }

    @Test
    public void waitsUpToTwentyTries() {
        assertTrue(GmStartGate.shouldWait(1));
        assertTrue(GmStartGate.shouldWait(0));
        assertTrue(GmStartGate.shouldWait(20));
        assertFalse(GmStartGate.shouldWait(21));
    }

    @Test
    public void parallelLimitIsInclusive() {
        assertFalse(GmStartGate.atLimit(19, 20));
        assertTrue(GmStartGate.atLimit(20, 20));
        assertTrue(GmStartGate.atLimit(21, 20));
    }

    @Test
    public void limitMessageCarriesCountsAndAdvice() {
        assertEquals("已有 20 个群在同时讨论（上限 20），请先停一个再开",
                GmStartGate.limitMessage(20, 20));
        assertEquals("已有 3 个群在同时讨论（上限 20），请先停一个再开",
                GmStartGate.limitMessage(3, 20));
    }
}