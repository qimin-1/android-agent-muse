package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** 导航与对话切换提示的行为测试。 */
public class NavigationTextTest {

    @Test
    public void conversationStatusAppendsNumber() {
        assertEquals("对话12", NavigationText.conversationStatus(12));
    }

    @Test
    public void switchedConversationAppendsNumber() {
        assertEquals("已切换到对话12", NavigationText.switchedConversation(12));
    }

    @Test
    public void docsOpenFailedIsExact() {
        assertEquals("文档库界面打开失败", NavigationText.docsOpenFailed());
    }

    @Test
    public void galleryOpenFailedIsExact() {
        assertEquals("画廊界面打开失败", NavigationText.galleryOpenFailed());
    }

    @Test
    public void perceptionOpenFailedKeepsMessage() {
        assertEquals("感知树打开失败：boom", NavigationText.perceptionOpenFailed("boom"));
    }

    @Test
    public void perceptionOpenFailedKeepsNullAsText() {
        assertEquals("感知树打开失败：null", NavigationText.perceptionOpenFailed(null));
    }
}