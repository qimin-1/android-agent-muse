package com.linyuan.app.groupchat;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** 定稿按钮与确认清单文案的行为测试。 */
public class GmConfirmTextTest {

    @Test
    public void buttonShowsConfirmedOverActive() {
        assertEquals("定稿 2/5", GmConfirmText.button(2, 5));
        assertEquals("定稿 5/5", GmConfirmText.button(5, 5));
    }

    @Test
    public void pendingLabelUsesHourglass() {
        assertEquals("⏳ 小明（还没确认）", GmConfirmText.pending("小明"));
    }

    @Test
    public void confirmedLabelUsesCheckMark() {
        assertEquals("✅ 小明（已确认）", GmConfirmText.confirmed("小明"));
    }

    @Test
    public void titleSaysEveryoneConfirmed() {
        assertEquals("定稿 3/3（全员已确认，讨论可以结束）",
                GmConfirmText.title(3, 3, 0));
    }

    @Test
    public void titleCountsTheWaitingMembers() {
        assertEquals("定稿 1/3（还差 2 人）", GmConfirmText.title(1, 3, 2));
        assertEquals("定稿 1/3（还差 1 人）", GmConfirmText.title(1, 3, 1));
    }

    @Test
    public void titleHandlesNobodyActive() {
        assertEquals("定稿 0/0（全员已确认，讨论可以结束）",
                GmConfirmText.title(0, 0, 0));
    }

    @Test
    public void labelsKeepNamesVerbatim() {
        assertEquals("⏳ a / b（还没确认）", GmConfirmText.pending("a / b"));
        assertEquals("✅ a / b（已确认）", GmConfirmText.confirmed("a / b"));
    }
}