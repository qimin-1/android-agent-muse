package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

/** 锁住 r406：对话运行状态文案改走 ChatRunText。 */
public class ChatRunTextStructureTest {

    private static final Path ACTIVITY = Path.of("src/main/java/com/linyuan/app/MainActivity.java");
    private static final Path PIPELINE = Path.of("src/main/java/com/linyuan/app/chat/ChatSendPipeline.java");
    private static final Path SPEECH = Path.of("src/main/java/com/linyuan/app/voice/SpeechPlayback.java");
    private static final Path HELPER = Path.of("src/main/java/com/linyuan/app/core/ChatRunText.java");

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    public void activityDelegatesRunStatusTexts() throws IOException {
        String src = read(ACTIVITY);
        assertEquals(3, count(src, "toast(com.linyuan.app.core.ChatRunText.busyGenerating());"));
        assertTrue(src.contains("statusText.setText(com.linyuan.app.core.ChatRunText.thinking());"));
        assertTrue(src.contains("statusText.setText(com.linyuan.app.core.ChatRunText.recognizingImage());"));
        assertTrue(src.contains("toast(com.linyuan.app.core.ChatRunText.auxVisionFallback());"));
        assertTrue(src.contains("statusText.setText(com.linyuan.app.core.ChatRunText.imageFailedStatus());"));
        assertTrue(src.contains("toast(com.linyuan.app.core.ChatRunText.imageFailed(e.getMessage()));"));
        assertTrue(src.contains("statusText.setText(com.linyuan.app.core.ChatRunText.replyDonePlayback());"));
        assertTrue(src.contains("statusText.setText(com.linyuan.app.core.ChatRunText.speaking());"));
        assertTrue(src.contains("statusText.setText(com.linyuan.app.core.ChatRunText.readingReply());"));
        assertTrue(src.contains("setLiveStatus(com.linyuan.app.core.ChatRunText.liveAnalyzingDocument())"));
        assertEquals(3, count(src, "com.linyuan.app.core.ChatRunText.liveGenerating()"));
        assertTrue(src.contains("setLiveStatus(com.linyuan.app.core.ChatRunText.liveRecognizingImage())"));
        assertTrue(src.contains("setLiveStatus(com.linyuan.app.core.ChatRunText.liveOrganizingImage())"));
        assertTrue(src.contains("setLiveStatus(com.linyuan.app.core.ChatRunText.liveViewingImage())"));
        assertTrue(src.contains("setLiveStatus(com.linyuan.app.core.ChatRunText.liveLoadingContext())"));
        assertTrue(src.contains("setLiveStatus(com.linyuan.app.core.ChatRunText.liveStreamFallback())"));
        assertTrue(src.contains("setLiveStatus(com.linyuan.app.core.ChatRunText.liveRateLimitedRetry())"));
        assertTrue(src.contains("setLiveStatus(com.linyuan.app.core.ChatRunText.liveRateLimitedFallback())"));
        assertEquals(2, count(src, "com.linyuan.app.core.ChatRunText.liveRequestFailed(err)"));
        assertEquals(2, count(src, "com.linyuan.app.core.ChatRunText.livePausedNoContent()"));
        assertTrue(src.contains(
                "com.linyuan.app.core.ChatRunText.readImageFailed(String.valueOf(t))"));
        assertTrue(src.contains(
                "com.linyuan.app.core.ChatRunText.imageDirectMode(imageB64 == null "
                        + "? \"null\" : String.valueOf(imageB64.length()))"));
        assertTrue(src.contains(
                "com.linyuan.app.core.ChatRunText.imageAuxVisionMode(imageB64 == null "
                        + "? \"null\" : String.valueOf(imageB64.length()))"));
        assertTrue(src.contains(
                "com.linyuan.app.core.ChatRunText.imageMainFallback(cause.getMessage())"));
        assertTrue(src.contains(
                "com.linyuan.app.core.ChatRunText.imageAuxFailed(e2.getMessage()), e2"));

        assertFalse(src.contains("toast(\"正在生成回复，请稍等\");"));
        assertFalse(src.contains("statusText.setText(\"正在思考…\");"));
        assertFalse(src.contains("statusText.setText(\"正在识别图片…\");"));
        assertFalse(src.contains("\"主模型不接受图片，这次改用辅助视觉模型识别\""));
        assertFalse(src.contains("statusText.setText(\"图片识别失败\");"));
        assertFalse(src.contains("\"图片识别失败：\" + e.getMessage()"));
        assertFalse(src.contains("statusText.setText(\"回复完成，点播放可听语音\");"));
        assertFalse(src.contains("statusText.setText(\"正在播报…\");"));
        assertFalse(src.contains("statusText.setText(\"正在朗读回复…\");"));
        assertFalse(src.contains("\"⏳ 正在分析文档…\""));
        assertFalse(src.contains("\"⏳ 正在生成…\""));
        assertFalse(src.contains("\"⏳ 正在识别图片…\""));
        assertFalse(src.contains("\"⏳ 正在整理…\""));
        assertFalse(src.contains("\"⏳ 正在看图…\""));
        assertFalse(src.contains("\"⏳ 正在加载记忆与上下文…\""));
        assertFalse(src.contains("\"⏳ 流式不可用"));
        assertFalse(src.contains("\"⏳ 接口限流"));
        assertFalse(src.contains("\"⏳ 仍在限流"));
        assertFalse(src.contains("\"⚠️ 请求失败：\" + err"));
        assertFalse(src.contains("\"（已暂停，还没有生成内容）\""));
        assertFalse(src.contains("\"读图失败: \""));
        assertFalse(src.contains("\"模式=主模型直传图片 b64len=\""));
        assertFalse(src.contains("\"模式=辅助视觉模型 describeImage b64len=\""));
        assertFalse(src.contains("\"主模型识图失败，回退辅助视觉模型：\""));
        assertFalse(src.contains("\"回退辅助视觉模型也失败: \""));
    }

    @Test
    public void pipelineAndHelperUseRunStatusTexts() throws IOException {
        String pipe = read(PIPELINE);
        assertEquals(2, count(pipe, "host.toast(com.linyuan.app.core.ChatRunText.busyGenerating());"));
        assertTrue(pipe.contains("host.setStatus(com.linyuan.app.core.ChatRunText.recognizingImage());"));
        assertTrue(pipe.contains("host.setStatus(com.linyuan.app.core.ChatRunText.thinking());"));
        assertEquals(2, count(pipe, "host.setStatus(com.linyuan.app.core.ChatRunText.callActiveStatus());"));
        assertFalse(pipe.contains("\"正在生成回复，请稍等\""));
        assertFalse(pipe.contains("\"正在识别图片…\""));
        assertFalse(pipe.contains("\"通话中，AI 回复将自动朗读\""));

        String speech = read(SPEECH);
        assertTrue(speech.contains("host.setStatus(com.linyuan.app.core.ChatRunText.speaking());"));
        assertFalse(speech.contains("\"正在播报…\""));

        String src = read(HELPER);
        assertTrue(src.contains("public static String busyGenerating()"));
        assertTrue(src.contains("public static String thinking()"));
        assertTrue(src.contains("public static String recognizingImage()"));
        assertTrue(src.contains("public static String auxVisionFallback()"));
        assertTrue(src.contains("public static String imageFailedStatus()"));
        assertTrue(src.contains("public static String imageFailed(String message)"));
        assertTrue(src.contains("public static String replyDonePlayback()"));
        assertTrue(src.contains("public static String speaking()"));
        assertTrue(src.contains("public static String readingReply()"));
        assertTrue(src.contains("public static String callActiveStatus()"));
        assertTrue(src.contains("public static String liveAnalyzingDocument()"));
        assertTrue(src.contains("public static String liveGenerating()"));
        assertTrue(src.contains("public static String liveRecognizingImage()"));
        assertTrue(src.contains("public static String liveOrganizingImage()"));
        assertTrue(src.contains("public static String liveViewingImage()"));
        assertTrue(src.contains("public static String liveLoadingContext()"));
        assertTrue(src.contains("public static String liveStreamFallback()"));
        assertTrue(src.contains("public static String liveRateLimitedRetry()"));
        assertTrue(src.contains("public static String liveRateLimitedFallback()"));
        assertTrue(src.contains("public static String liveRequestFailed(String error)"));
        assertTrue(src.contains("public static String livePausedNoContent()"));
        assertTrue(src.contains("public static String readImageFailed(String message)"));
        assertTrue(src.contains("public static String imageDirectMode(String b64len)"));
        assertTrue(src.contains("public static String imageAuxVisionMode(String b64len)"));
        assertTrue(src.contains("public static String imageMainFallback(String message)"));
        assertTrue(src.contains("public static String imageAuxFailed(String message)"));
        assertTrue(src.contains("正在朗读回复…"));
        assertFalse(src.contains("import android."));
    }

    private static int count(String text, String needle) {
        int n = 0;
        int at = 0;
        while ((at = text.indexOf(needle, at)) >= 0) {
            n++;
            at += needle.length();
        }
        return n;
    }
}