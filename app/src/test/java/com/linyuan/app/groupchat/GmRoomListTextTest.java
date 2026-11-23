package com.linyuan.app.groupchat;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** r558：锁定群聊列表页的顶栏、入口、副标题、状态与操作按钮文案。 */
public class GmRoomListTextTest {

    @Test
    public void pageChromeAndEntries() {
        assertEquals("群聊列表", GmRoomListText.pageStep());
        assertEquals("群聊", GmRoomListText.pageTitle());
        assertEquals("＋ 空白群聊", GmRoomListText.newRoomButton());
        assertEquals("📋 模板", GmRoomListText.templateButton());
        assertEquals("📌 基础信息", GmRoomListText.basicInfoButton());
        assertEquals("还没有群聊。", GmRoomListText.emptyList());
        assertEquals("群聊", GmRoomListText.roomFallback());
    }

    @Test
    public void subtitleParts() {
        assertEquals("👥 4 位成员", GmRoomListText.subMembers(4));
        assertEquals("💬 12 条消息", GmRoomListText.subMessages(12));
        assertEquals(" · ", GmRoomListText.subSeparator());
        assertEquals("❓ 提问 2", GmRoomListText.subQuestions(2));
        assertEquals("🔥 消耗 1.2k", GmRoomListText.subTokens("1.2k"));
        String sub = GmRoomListText.subMembers(4) + GmRoomListText.subSeparator()
                + GmRoomListText.subMessages(12) + GmRoomListText.subSeparator()
                + GmRoomListText.subQuestions(2) + GmRoomListText.subSeparator()
                + GmRoomListText.subTokens("1.2k");
        assertEquals("👥 4 位成员 · 💬 12 条消息 · ❓ 提问 2 · 🔥 消耗 1.2k", sub);
    }

    @Test
    public void statusLabels() {
        assertEquals("已交付", GmRoomListText.statusDelivered());
        assertEquals("需提问...", GmRoomListText.statusNeedAnswer());
        assertEquals("已确认...", GmRoomListText.statusAllSubmitted());
        assertEquals("讨论中...", GmRoomListText.statusDiscussing());
    }

    @Test
    public void unreadBadges() {
        assertEquals("📎 引用", GmRoomListText.citeButton(0));
        assertEquals("📎 引用 3", GmRoomListText.citeButton(3));
        assertEquals("💬 反馈", GmRoomListText.feedbackButton(0));
        assertEquals("💬 反馈 2", GmRoomListText.feedbackButton(2));
    }

    @Test
    public void actionButtons() {
        assertEquals("复制", GmRoomListText.duplicateButton());
        assertEquals("进入", GmRoomListText.enterButton());
    }
}