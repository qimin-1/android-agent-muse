package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** 对话运行状态文案的行为测试。 */
public class ChatRunTextTest {

    @Test
    public void busyGeneratingIsExact() {
        assertEquals("正在生成回复，请稍等", ChatRunText.busyGenerating());
    }

    @Test
    public void thinkingIsExact() {
        assertEquals("正在思考…", ChatRunText.thinking());
    }

    @Test
    public void recognizingImageIsExact() {
        assertEquals("正在识别图片…", ChatRunText.recognizingImage());
    }

    @Test
    public void auxVisionFallbackIsExact() {
        assertEquals("主模型不接受图片，这次改用辅助视觉模型识别", ChatRunText.auxVisionFallback());
    }

    @Test
    public void imageFailedStatusIsExact() {
        assertEquals("图片识别失败", ChatRunText.imageFailedStatus());
    }

    @Test
    public void imageFailedKeepsMessage() {
        assertEquals("图片识别失败：boom，可改文字提问", ChatRunText.imageFailed("boom"));
    }

    @Test
    public void imageFailedKeepsNullAsText() {
        assertEquals("图片识别失败：null，可改文字提问", ChatRunText.imageFailed(null));
    }

    @Test
    public void replyDonePlaybackIsExact() {
        assertEquals("回复完成，点播放可听语音", ChatRunText.replyDonePlayback());
    }

    @Test
    public void speakingIsExact() {
        assertEquals("正在播报…", ChatRunText.speaking());
    }

    @Test
    public void readingReplyIsExact() {
        assertEquals("正在朗读回复…", ChatRunText.readingReply());
    }

    @Test
    public void callActiveStatusIsExact() {
        assertEquals("通话中，AI 回复将自动朗读", ChatRunText.callActiveStatus());
    }
}