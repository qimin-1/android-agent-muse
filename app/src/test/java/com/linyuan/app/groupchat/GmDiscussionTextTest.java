package com.linyuan.app.groupchat;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** 讨论生命周期系统文案的行为测试。 */
public class GmDiscussionTextTest {

    @Test
    public void startedBannerIsExact() {
        assertEquals("\ud83e\udd16 讨论开始（自由发言，可沉默；一直讨论到全员确认最终方案为止）",
                GmDiscussionText.startedBanner());
    }

    @Test
    public void resumedFromKeepsRound() {
        assertEquals("从上次中断处继续：第 3 轮（本轮已发言的角色不重复）。",
                GmDiscussionText.resumedFrom(3));
    }

    @Test
    public void resumedFromKeepsZeroRound() {
        assertEquals("从上次中断处继续：第 0 轮（本轮已发言的角色不重复）。",
                GmDiscussionText.resumedFrom(0));
    }

    @Test
    public void messageLimitIsExact() {
        assertEquals("已达全群消息上限，讨论结束。",
                GmDiscussionText.messageLimit());
    }

    @Test
    public void inquiryResumedWhenStarted() {
        assertEquals("已收到你的确认，继续讨论。",
                GmDiscussionText.inquiryResumed(true));
    }

    @Test
    public void inquiryResumedWhenPaused() {
        assertEquals("已保存你的回答。重新打开「▶ 讨论」开关后继续讨论。",
                GmDiscussionText.inquiryResumed(false));
    }

    @Test
    public void inquiryTitleCarriesRound() {
        assertEquals("第 3 轮 · 需要你确认的问题", GmDiscussionText.inquiryTitle(3));
        assertEquals("需要你确认的问题", GmDiscussionText.inquiryFallbackTitle());
    }

    @Test
    public void noActiveRolesIsExact() {
        assertEquals("这个群还没有参战角色",
                GmDiscussionText.noActiveRoles());
    }
}