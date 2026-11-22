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

    @Test
    public void homeTitleIsExact() {
        assertEquals("lin渊", NavigationText.homeTitle());
    }

    @Test
    public void settingsTitleIsExact() {
        assertEquals("设置", NavigationText.settingsTitle());
    }

    @Test
    public void tabTitleUsesHomeForZero() {
        assertEquals("lin渊", NavigationText.tabTitle(0));
    }

    @Test
    public void tabTitleUsesSettingsForOne() {
        assertEquals("设置", NavigationText.tabTitle(1));
    }

    @Test
    public void tabTitleUsesSettingsForAnyNonZero() {
        assertEquals("设置", NavigationText.tabTitle(-3));
    }

    @Test
    public void docsLibraryTitleIsExact() {
        assertEquals("文档库", NavigationText.docsLibraryTitle());
    }

    @Test
    public void memoryLibraryTitleIsExact() {
        assertEquals("记忆库", NavigationText.memoryLibraryTitle());
    }

    @Test
    public void galleryTitleIsExact() {
        assertEquals("画廊", NavigationText.galleryTitle());
    }

    @Test
    public void perceptionTitleIsExact() {
        assertEquals("感知树", NavigationText.perceptionTitle());
    }

    @Test
    public void settingsPageLabelIsExact() {
        assertEquals("设置页", NavigationText.settingsPageLabel());
    }

    @Test
    public void chatPageLabelIsExact() {
        assertEquals("对话页", NavigationText.chatPageLabel());
    }

    @Test
    public void webOpenStepIsExact() {
        assertEquals("打开网页", NavigationText.webOpenStep());
    }

    @Test
    public void assistantStepIsExact() {
        assertEquals("主动式助手", NavigationText.assistantStep());
    }
}