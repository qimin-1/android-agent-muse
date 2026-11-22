package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** 人格档案展示/清除文案的行为测试。 */
public class PersonaProfileTextTest {

    @Test
    public void profileTitleIsExact() {
        assertEquals("我的人格档案（四层结构）", PersonaActionText.profileTitle());
    }

    @Test
    public void copyAllButtonIsExact() {
        assertEquals("复制全文", PersonaActionText.copyAllButton());
    }

    @Test
    public void copiedToClipboardIsExact() {
        assertEquals("已复制到剪贴板", PersonaActionText.copiedToClipboard());
    }

    @Test
    public void noProfileIsExact() {
        assertEquals("还没有档案", PersonaActionText.noProfile());
    }

    @Test
    public void profileClearedIsExact() {
        assertEquals("档案已清除", PersonaActionText.profileCleared());
    }
}