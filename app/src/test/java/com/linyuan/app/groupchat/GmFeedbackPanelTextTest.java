package com.linyuan.app.groupchat;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** r596：锁定角色反馈面板的标题、空态、成员兜底与复制回执。 */
public class GmFeedbackPanelTextTest {

    @Test
    public void titleCarriesRoomAndUnreadCount() {
        assertEquals("💬 角色反馈 · 周会（3 条未读）", GmFeedbackPanelText.title("周会", 3));
        assertEquals("💬 角色反馈 · 周会", GmFeedbackPanelText.title("周会", 0));
        assertEquals("💬 角色反馈 · 群聊", GmFeedbackPanelText.title(null, 0));
    }

    @Test
    public void emptyState() {
        assertEquals("还没有反馈。", GmFeedbackPanelText.empty());
    }

    @Test
    public void memberFallbackAndCopyButton() {
        assertEquals("成员", GmFeedbackPanelText.memberFallback());
        assertEquals("复制", GmFeedbackPanelText.copyButton());
        assertTrue(GmFeedbackPanelText.title(null, 9).contains("9 条未读"));
    }

    @Test
    public void copiedToast() {
        assertEquals("已复制", GmFeedbackPanelText.copied());
    }
}