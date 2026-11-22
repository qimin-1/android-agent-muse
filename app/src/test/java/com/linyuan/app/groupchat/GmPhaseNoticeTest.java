package com.linyuan.app.groupchat;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.linyuan.app.data.AppDatabase;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** 阶段切换提示：待命角色筛选与文案。 */
public class GmPhaseNoticeTest {

    @Test
    public void memberPhaseMapsExploreDeepenToFirstAndRestToSecond() {
        assertEquals(1, GmPhaseNotice.memberPhaseFor(1));
        assertEquals(2, GmPhaseNotice.memberPhaseFor(2));
        assertEquals(2, GmPhaseNotice.memberPhaseFor(3));
    }

    @Test
    public void pendingNeedsPhaseSetWithinRangeAndInactive() {
        AppDatabase.GmMember ok = member("甲", 1, true, false);
        AppDatabase.GmMember noPhase = member("乙", 0, true, false);
        AppDatabase.GmMember activeAlready = member("丙", 1, false, false);
        AppDatabase.GmMember manual = member("丁", 1, true, true);
        AppDatabase.GmMember laterPhase = member("戊", 2, true, false);

        List<String> pending = GmPhaseNotice.pendingNames(
                Arrays.asList(ok, noPhase, activeAlready, manual, laterPhase), 1);
        assertEquals(Collections.singletonList("甲"), pending);
    }

    @Test
    public void earlierPhaseStillCountsAtLaterStage() {
        AppDatabase.GmMember phase1 = member("甲", 1, true, false);
        AppDatabase.GmMember phase2 = member("乙", 2, true, false);
        List<String> pending = GmPhaseNotice.pendingNames(Arrays.asList(phase1, phase2), 2);
        assertEquals(Arrays.asList("甲", "乙"), pending);
    }

    @Test
    public void textWithoutPendingOmitsTheExplanation() {
        String t = GmPhaseNotice.text("深化", 3, 5, Collections.emptyList());
        assertEquals("⏸ 已进入「深化」阶段（已确认 3/5）。", t);
        assertFalse(t.contains("待命"));
    }

    @Test
    public void textWithPendingListsNamesAndHint() {
        List<String> pending = new ArrayList<>(Arrays.asList("甲", "乙"));
        String t = GmPhaseNotice.text("收敛", 4, 6, pending);
        assertTrue(t.contains("已确认 4/6"));
        assertTrue(t.contains("甲、乙"));
        assertTrue(t.contains("待命"));
        assertTrue(t.contains("「成员」"));
    }

    @Test
    public void textTruncatesLongPendingLists() {
        List<String> many = new ArrayList<>();
        for (int i = 0; i < 14; i++) many.add("角色" + i);
        String t = GmPhaseNotice.text("定稿", 9, 14, many);
        assertTrue(t.contains("…等 14 人"));
    }

    @Test
    public void markerIsStable() {
        assertEquals("进入「深化」阶段", GmPhaseNotice.marker("深化"));
        assertTrue(GmPhaseNotice.text("深化", 1, 2, Collections.emptyList())
                .contains(GmPhaseNotice.marker("深化")));
    }

    private static AppDatabase.GmMember member(String name, int phase, boolean inactive, boolean standby) {
        AppDatabase.GmMember m = new AppDatabase.GmMember();
        m.name = name;
        m.phase = phase;
        m.active = !inactive;
        m.manualStandby = standby;
        return m;
    }
}