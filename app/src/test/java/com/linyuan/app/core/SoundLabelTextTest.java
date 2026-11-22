package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** 提示音选择文案的行为测试。 */
public class SoundLabelTextTest {

    @Test
    public void groupLabelKeepsToneName() {
        assertEquals("群聊提示音：早上好 ▶", SoundLabelText.group("早上好"));
    }

    @Test
    public void chatLabelKeepsToneName() {
        assertEquals("单聊提示音：晚上好 ▶", SoundLabelText.chat("晚上好"));
    }

    @Test
    public void groupLabelKeepsNullAsText() {
        assertEquals("群聊提示音：null ▶", SoundLabelText.group(null));
    }

    @Test
    public void chatLabelKeepsEmptyName() {
        assertEquals("单聊提示音： ▶", SoundLabelText.chat(""));
    }

    @Test
    public void pickedForGroup() {
        assertEquals("已设置群聊提示音：静音", SoundLabelText.picked(true, "静音"));
    }

    @Test
    public void pickedForChat() {
        assertEquals("已设置单聊提示音：静音", SoundLabelText.picked(false, "静音"));
    }

    @Test
    public void pickedKeepsNullName() {
        assertEquals("已设置群聊提示音：null", SoundLabelText.picked(true, null));
    }

    @Test
    public void channelBlockedIsExact() {
        assertEquals("　⚠️ 系统已关闭该通知", SoundLabelText.channelBlocked());
    }

    @Test
    public void blockedSuffixIsWarningWhenBlocked() {
        assertEquals("　⚠️ 系统已关闭该通知", SoundLabelText.blockedSuffix(true));
    }

    @Test
    public void blockedSuffixIsEmptyWhenOpen() {
        assertEquals("", SoundLabelText.blockedSuffix(false));
    }

    @Test
    public void silentIsExact() {
        assertEquals("静音", SoundLabelText.silent());
    }

    @Test
    public void eventRowSkippedFormatsBothNumbers() {
        assertEquals("音效事件 6 没有对应的界面行（rowIds 长度 6），已跳过",
                SoundLabelText.eventRowSkipped(6, 6));
    }
}