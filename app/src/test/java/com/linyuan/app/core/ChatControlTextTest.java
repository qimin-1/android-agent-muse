package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** 对话控制提示文案的行为测试。 */
public class ChatControlTextTest {

    @Test
    public void stoppedGeneratingIsExact() {
        assertEquals("已暂停生成", ChatControlText.stoppedGenerating());
    }

    @Test
    public void busyNewChatIsExact() {
        assertEquals("正在生成回复，请稍后再开新对话", ChatControlText.busyNewChat());
    }

    @Test
    public void newChatStatusIsExact() {
        assertEquals("新对话", ChatControlText.newChatStatus());
    }

    @Test
    public void newChatStartedIsExact() {
        assertEquals("已开启新对话", ChatControlText.newChatStarted());
    }

    @Test
    public void busyEditIsExact() {
        assertEquals("正在生成回复，请先停止再编辑", ChatControlText.busyEdit());
    }

    @Test
    public void deleteOldFailedKeepsMessage() {
        assertEquals("删除旧消息失败：boom", ChatControlText.deleteOldFailed("boom"));
    }

    @Test
    public void deleteOldFailedKeepsNullAsText() {
        assertEquals("删除旧消息失败：null", ChatControlText.deleteOldFailed(null));
    }
}