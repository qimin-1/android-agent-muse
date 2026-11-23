package com.linyuan.app.groupchat;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** r606：锁定群聊四个阶段的名字。 */
public class GmPhaseTextTest {

    @Test
    public void phaseNamesAreExact() {
        assertEquals("探索", GmPhaseText.phaseName(0));
        assertEquals("深化", GmPhaseText.phaseName(1));
        assertEquals("收敛", GmPhaseText.phaseName(2));
        assertEquals("定稿", GmPhaseText.phaseName(3));
    }

    @Test
    public void unknownPhaseFallsBackToExplore() {
        assertEquals("探索", GmPhaseText.phaseName(9));
    }
}