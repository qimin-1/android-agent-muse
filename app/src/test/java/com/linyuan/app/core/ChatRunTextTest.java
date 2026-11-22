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
    public void liveAnalyzingDocumentIsExact() {
        assertEquals("⏳ 正在分析文档…", ChatRunText.liveAnalyzingDocument());
    }

    @Test
    public void liveGeneratingIsExact() {
        assertEquals("⏳ 正在生成…", ChatRunText.liveGenerating());
    }

    @Test
    public void liveRecognizingImageIsExact() {
        assertEquals("⏳ 正在识别图片…", ChatRunText.liveRecognizingImage());
    }

    @Test
    public void liveOrganizingImageIsExact() {
        assertEquals("⏳ 正在整理…", ChatRunText.liveOrganizingImage());
    }

    @Test
    public void liveViewingImageIsExact() {
        assertEquals("⏳ 正在看图…", ChatRunText.liveViewingImage());
    }

    @Test
    public void liveLoadingContextIsExact() {
        assertEquals("⏳ 正在加载记忆与上下文…", ChatRunText.liveLoadingContext());
    }

    @Test
    public void liveStreamFallbackIsExact() {
        assertEquals("⏳ 流式不可用，改用完整回复模式（要等生成完才显示）…",
                ChatRunText.liveStreamFallback());
    }

    @Test
    public void liveRateLimitedRetryIsExact() {
        assertEquals("⏳ 接口限流，重试中（若仍不行会自动改用完整回复模式）…",
                ChatRunText.liveRateLimitedRetry());
    }

    @Test
    public void liveRateLimitedFallbackIsExact() {
        assertEquals("⏳ 仍在限流，改用完整回复模式（要等生成完才显示）…",
                ChatRunText.liveRateLimitedFallback());
    }

    @Test
    public void liveRequestFailedKeepsError() {
        assertEquals("⚠️ 请求失败：boom", ChatRunText.liveRequestFailed("boom"));
    }

    @Test
    public void liveRequestFailedKeepsNullAsText() {
        assertEquals("⚠️ 请求失败：null", ChatRunText.liveRequestFailed(null));
    }

    @Test
    public void livePausedNoContentIsExact() {
        assertEquals("（已暂停，还没有生成内容）", ChatRunText.livePausedNoContent());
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