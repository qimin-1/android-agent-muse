package com.linyuan.app.groupchat;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** 群聊收敛/定稿判断的边界：改这里会直接改群聊什么时候收口。 */
public class ConvergenceTest {

    @Test
    public void doneOnlyWhenEveryoneConfirmed() {
        Convergence c = new Convergence();
        assertFalse(c.done());

        c.active = 3;
        c.confirmed = 2;
        assertFalse(c.done());

        c.confirmed = 3;
        assertTrue(c.done());
    }

    @Test
    public void doneByDefaultNeedsNinetyPercentAndSilence() {
        Convergence c = new Convergence();
        c.active = 10;
        c.confirmed = 9;
        c.notConfirmed.add("A");
        c.notConfirmedButSilent2 = 1;
        assertTrue(c.doneByDefault());

        c.notConfirmedButSilent2 = 0;
        assertFalse(c.doneByDefault());

        c.notConfirmedButSilent2 = 1;
        c.confirmed = 8;
        assertFalse(c.doneByDefault());

        c.confirmed = 10;
        assertFalse(c.doneByDefault());
    }

    @Test
    public void phaseFollowsConfirmedRatio() {
        Convergence c = new Convergence();
        c.active = 10;

        c.confirmed = 0;
        assertEquals(0, c.phase(0));

        c.confirmed = 4;
        assertEquals(1, c.phase(0));

        c.confirmed = 5;
        assertEquals(2, c.phase(0));

        c.confirmed = 7;
        assertEquals(2, c.phase(0));

        c.confirmed = 8;
        assertEquals(3, c.phase(0));

        c.confirmed = 10;
        assertEquals(3, c.phase(0));
    }

    @Test
    public void budgetPressureForcesFinalPhase() {
        Convergence c = new Convergence();
        c.active = 10;
        c.confirmed = 1;
        assertEquals(3, c.phase(95));
        assertEquals(1, c.phase(94));
    }

    @Test
    public void phaseNamesAndHintsAreStable() {
        assertEquals("探索", Convergence.phaseName(0));
        assertEquals("深化", Convergence.phaseName(1));
        assertEquals("收敛", Convergence.phaseName(2));
        assertEquals("定稿", Convergence.phaseName(3));
        assertEquals("探索", Convergence.phaseName(99));

        for (int p = 0; p <= 3; p++) {
            assertFalse(Convergence.phaseHint(p).trim().isEmpty());
        }
        assertTrue(Convergence.phaseHint(3).contains("confirm_convergence"));
    }
}
