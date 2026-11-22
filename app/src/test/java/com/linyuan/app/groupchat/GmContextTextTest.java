package com.linyuan.app.groupchat;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.linyuan.app.data.AppDatabase;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;

/** 角色上下文文本：发言顺序板、当前进度、历史窗口。 */
public class GmContextTextTest {

    @org.junit.Test
    public void capNoteCarriesTokenBudget() {
        org.junit.Assert.assertEquals(
                "\n\n【你能装载的上下文上限】约 32000 token。超出时更早的内容会被裁掉。",
                GmContextText.capNote(32000));
    }


    @Test
    public void boardMarksSelfAndStates() {
        List<AppDatabase.GmMember> ordered = Arrays.asList(
                member(1, "甲", true), member(2, "乙", true), member(3, "丙", false));
        GmContextText.Board b = GmContextText.board(ordered,
                Collections.emptySet(), Collections.singleton(1L), Collections.emptySet(), 2L, false);

        assertTrue(b.text.startsWith("【在场角色 · 本轮发言顺序】"));
        assertTrue(b.text.contains("1. 甲 —— 已发言"));
        assertTrue(b.text.contains("2. 乙 ←就是你 —— 现在轮到你"));
        assertFalse(b.text.contains("丙"));
        assertEquals(2, b.selfPos);
        assertEquals(2, b.totalPos);
        assertTrue(b.silent.isEmpty());
    }

    @Test
    public void boardReportsHowManyAreAfterSelf() {
        List<AppDatabase.GmMember> ordered = Arrays.asList(
                member(1, "甲", true), member(2, "乙", true), member(3, "丙", true));
        GmContextText.Board b = GmContextText.board(ordered,
                Collections.emptySet(), Collections.emptySet(), Collections.emptySet(), 1L, false);
        assertTrue(b.text.contains("你排第 1 位；你后面还有 2 位"));
        assertTrue(b.text.contains("3. 丙 —— 还没轮到"));
    }

    @Test
    public void boardListsSilentAndMinorityExclusions() {
        List<AppDatabase.GmMember> ordered = Arrays.asList(
                member(1, "甲", true), member(2, "乙", true), member(3, "丙", true));
        GmContextText.Board b = GmContextText.board(ordered,
                Collections.singleton(3L), Collections.emptySet(), Collections.singleton(2L), 1L, true);
        assertTrue(b.text.contains("本轮已选择不发言：乙"));
        assertTrue(b.text.contains("另有 1 位已确认的角色本轮不参与"));
        assertTrue(b.text.contains("pull_expert"));
    }

    @Test
    public void emptyBoardProducesEmptyText() {
        GmContextText.Board b = GmContextText.board(
                new ArrayList<>(), Collections.emptySet(), Collections.emptySet(),
                Collections.emptySet(), 1L, false);
        assertEquals("", b.text);
        assertEquals(0, b.selfPos);
    }

    @Test
    public void progressShowsUnconfirmedSelf() {
        Convergence c = new Convergence();
        c.active = 2;
        c.confirmed = 1;
        c.notConfirmed.add("乙");
        String t = GmContextText.progress(3, 1, c, "乙", 0, false);
        assertTrue(t.contains("第 3 轮 · 阶段：深化 · 已确认 1 人"));
        assertTrue(t.contains("还没确认：乙"));
        assertTrue(t.contains("你自己：还没确认"));
        assertFalse(t.contains("不是封稿"));
    }

    @Test
    public void progressShowsConfirmedSelfAndPulledBackNote() {
        Convergence c = new Convergence();
        c.active = 3;
        c.confirmed = 3;
        String t = GmContextText.progress(5, 3, c, "甲", 2, true);
        assertTrue(t.contains("阶段：定稿"));
        assertTrue(t.contains("你自己：已确认（第 2 轮确认的）"));
        assertTrue(t.contains("不是封稿"));
        assertTrue(t.contains("拉回讨论"));
        assertFalse(t.contains("还没确认："));
    }

    @Test
    public void historyKeepsNewestFirstAndSkipsSystemAndSilent() {
        List<AppDatabase.GmMessage> msgs = new ArrayList<>(Arrays.asList(
                msg(1, 7, "甲", "chat", "第一条"),
                msg(2, 0, "系统", "system", "系统消息"),
                msg(3, 8, "乙", "chat", "（本轮不发言）"),
                msg(4, 8, "乙", "chat", "第二条")));
        GmContextText.History h = GmContextText.history(msgs, 100000);
        assertEquals(2, h.lines.size());
        assertTrue(h.lines.get(0).startsWith("#1 [甲] 第一条"));
        assertTrue(h.lines.get(1).startsWith("#4 [乙] 第二条"));
        assertTrue(h.anySpeech);
    }

    @Test
    public void historyStopsAtBudgetAndSkipsOversizedLines() {
        StringBuilder longText = new StringBuilder();
        for (int i = 0; i < 400; i++) longText.append("很长的内容");
        List<AppDatabase.GmMessage> msgs = new ArrayList<>(Arrays.asList(
                msg(1, 7, "甲", "chat", "短句"),
                msg(2, 7, "甲", "chat", longText.toString())));
        GmContextText.History h = GmContextText.history(msgs, 60);
        assertTrue(h.anySpeech);
        for (String line : h.lines) {
            assertFalse(line.contains("很长的内容"));
        }
    }

    @Test
    public void emptyHistoryNotesDiffer() {
        assertTrue(GmContextText.emptyHistoryNote(true).contains("预算已被占满"));
        assertTrue(GmContextText.emptyHistoryNote(false).contains("你是第一个"));
    }

    private static AppDatabase.GmMember member(long id, String name, boolean active) {
        AppDatabase.GmMember m = new AppDatabase.GmMember();
        m.id = id;
        m.name = name;
        m.active = active;
        return m;
    }

    private static AppDatabase.GmMessage msg(long id, long memberId, String speaker, String kind, String content) {
        AppDatabase.GmMessage m = new AppDatabase.GmMessage();
        m.id = id;
        m.seq = (int) id;
        m.memberId = memberId;
        m.speaker = speaker;
        m.kind = kind;
        m.content = content;
        return m;
    }
}