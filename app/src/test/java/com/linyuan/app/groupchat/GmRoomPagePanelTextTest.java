package com.linyuan.app.groupchat;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** r591：锁定群聊房间页的控件文案与「加载更早」计数行。 */
public class GmRoomPagePanelTextTest {

    @Test
    public void toolButtonsKeepTheirIconsAndLabels() {
        assertEquals("📄 导出", GmRoomPagePanelText.exportButton());
        assertEquals("上传文件", GmRoomPagePanelText.attachDoc());
        assertEquals("拍照/图片", GmRoomPagePanelText.attachImage());
        assertEquals("全屏编辑", GmRoomPagePanelText.expand());
    }

    @Test
    public void inputHintAsksForDiscussion() {
        assertEquals("说点什么，让群里的 AI 讨论…", GmRoomPagePanelText.inputHint());
    }

    @Test
    public void loadEarlierCarriesRemainingCount() {
        assertEquals("⬆ 加载更早的消息（还有 1 条）", GmRoomPagePanelText.loadEarlier(1));
        assertEquals("⬆ 加载更早的消息（还有 120 条）", GmRoomPagePanelText.loadEarlier(120));
        assertTrue(GmRoomPagePanelText.loadEarlier(7).contains("7"));
    }

    @Test
    public void fallbackTitles() {
        assertEquals("群聊", GmRoomPagePanelText.fallbackTitle());
        assertEquals("实施方案", GmRoomPagePanelText.planFallbackTitle());
    }
}