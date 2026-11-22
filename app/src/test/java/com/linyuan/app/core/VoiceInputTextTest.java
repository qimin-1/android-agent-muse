package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** 语音输入状态文案的行为测试。 */
public class VoiceInputTextTest {

    @Test
    public void listeningIsExact() {
        assertEquals("正在听…", VoiceInputText.listening());
    }

    @Test
    public void stoppedIsExact() {
        assertEquals("语音已停止", VoiceInputText.stopped());
    }

    @Test
    public void noMatchRetryIsExact() {
        assertEquals("没有听清，请再试一次", VoiceInputText.noMatchRetry());
    }

    @Test
    public void transcribingIsExact() {
        assertEquals("正在转写…", VoiceInputText.transcribing());
    }

    @Test
    public void noTextIsExact() {
        assertEquals("没有识别到文字", VoiceInputText.noText());
    }

    @Test
    public void transcribeFailedKeepsMessage() {
        assertEquals("云端转写失败：boom，可改用文字输入",
                VoiceInputText.transcribeFailed("boom"));
    }

    @Test
    public void transcribeFailedKeepsNullAsText() {
        assertEquals("云端转写失败：null，可改用文字输入",
                VoiceInputText.transcribeFailed(null));
    }

    @Test
    public void transcribeFailedStatusIsExact() {
        assertEquals("转写失败", VoiceInputText.transcribeFailedStatus());
    }

    @Test
    public void startFailedKeepsMessage() {
        assertEquals("无法启动语音识别：bad", VoiceInputText.startFailed("bad"));
    }

    @Test
    public void imeOnlyIsExact() {
        assertEquals("语音转文字由输入法支持，无需 App 内录音", VoiceInputText.imeOnly());
    }
}