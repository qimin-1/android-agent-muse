package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

/** 锁住 r438：流式失败/限流文案改走 StreamRunText。 */
public class StreamRunTextStructureTest {

    private static final Path ACTIVITY = Path.of("src/main/java/com/linyuan/app/MainActivity.java");
    /** V3-030：文档/图片回合外提到 MainChatMedia。 */
    private static final Path CHAT_MEDIA = Path.of("src/main/java/com/linyuan/app/MainChatMedia.java");
    /** V3-030：单聊回合外提到 MainChatRunner。 */
    private static final Path RUNNER = Path.of("src/main/java/com/linyuan/app/MainChatRunner.java");
    private static final Path CLIENT = Path.of("src/main/java/com/linyuan/app/ai/AiClient.java");
    private static final Path HELPER =
            Path.of("src/main/java/com/linyuan/app/core/StreamRunText.java");

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    public void activityDelegatesStreamRunTexts() throws IOException {
        String src = read(ACTIVITY) + "\n" + read(CHAT_MEDIA) + "\n" + read(RUNNER);
        assertEquals(2, count(src,
                "StreamRunText.requestFailed(err), e);"));
        assertTrue(src.contains(
                "android.util.Log.i(\"VC_STREAM\", StreamRunText.pausedDiscard());"));
        assertTrue(src.contains(
                "android.util.Log.w(\"VC_STREAM\", StreamRunText.rateLimitedRetry(em));"));
        assertTrue(src.contains(
                "android.util.Log.i(\"VC_STREAM\", "
                        + "StreamRunText.pausedDuringRateLimit());"));
        assertTrue(src.contains(
                "android.util.Log.w(\"VC_STREAM\", StreamRunText.retryDowngraded("
                        + "se2.getMessage()));"));

        assertFalse(src.contains("\"对话请求失败: \" + err"));
        assertFalse(src.contains("\"用户暂停 → 丢弃这次请求，按暂停处理\""));
        assertFalse(src.contains("\"流式被限流，3 秒后重试一次: \""));
        assertFalse(src.contains("\"限流等待期间用户已暂停，不再重试\""));
        assertFalse(src.contains("\"重试仍失败，降级非流式: \""));
    }

    @Test
    public void clientDelegatesContinueNotice() throws IOException {
        String src = read(CLIENT) + "\n"
                + read(Path.of("src/main/java/com/linyuan/app/ai/AiStreamIo.java"));
        assertTrue(src.contains(
                "listener.onContinue(com.linyuan.app.core.StreamRunText.continueNotice(continueRounds[0]));"));
        assertFalse(src.contains("上一段被上游掐断了"));
    }

    @Test
    public void helperStaysPureJvm() throws IOException {
        String src = read(HELPER);
        assertTrue(src.contains("public static String requestFailed(String error)"));
        assertTrue(src.contains("public static String pausedDiscard()"));
        assertTrue(src.contains("public static String rateLimitedRetry(String message)"));
        assertTrue(src.contains("public static String pausedDuringRateLimit()"));
        assertTrue(src.contains("public static String retryDowngraded(String message)"));
        assertTrue(src.contains("public static String continueNotice(int round)"));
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