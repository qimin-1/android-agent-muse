package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** 提示音选择与试听文案的行为测试。 */
public class SoundPickerTextTest {

    @Test
    public void groupPickerTitleIsExact() {
        assertEquals("选择群聊结束提示音", SoundLabelText.pickerTitle(true));
    }

    @Test
    public void chatPickerTitleIsExact() {
        assertEquals("选择单聊回复提示音", SoundLabelText.pickerTitle(false));
    }

    @Test
    public void ringtoneSetWrapsName() {
        assertEquals("已设为「叮咚」", SoundLabelText.ringtoneSet("叮咚"));
    }

    @Test
    public void ringtoneSetKeepsNullAsText() {
        assertEquals("已设为「null」", SoundLabelText.ringtoneSet(null));
    }

    @Test
    public void workToneTitleKeepsEventName() {
        assertEquals("给「消息」选音效（点一下试听）", SoundLabelText.workToneTitle("消息"));
    }

    @Test
    public void workToneSetKeepsEventAndTone() {
        assertEquals("「消息」音效已设为：叮咚", SoundLabelText.workToneSet("消息", "叮咚"));
    }

    @Test
    public void previewKeepsToneName() {
        assertEquals("试听：叮咚", SoundLabelText.preview("叮咚"));
    }
}