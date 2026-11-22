package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

/** 锁住 r443：外部能力诊断文案改走 FeatureLogText。 */
public class FeatureLogTextStructureTest {

    private static final Path ACTIVITY = Path.of("src/main/java/com/linyuan/app/MainActivity.java");
    private static final Path HELPER =
            Path.of("src/main/java/com/linyuan/app/core/FeatureLogText.java");

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    public void activityDelegatesFeatureLogTexts() throws IOException {
        String src = read(ACTIVITY);
        assertEquals(1, count(src,
                "android.util.Log.w(\"VC_TASK\", "
                        + "com.linyuan.app.core.FeatureLogText.taskStartFailed(t.getMessage()));"));
        assertEquals(1, count(src,
                "android.util.Log.i(\"VC_TASK\", "
                        + "com.linyuan.app.core.FeatureLogText.taskStartedAfter((i + 1) * 500));"));
        assertEquals(1, count(src,
                "android.util.Log.w(\"VC_TIMEOUT\", "
                        + "com.linyuan.app.core.FeatureLogText.operationTimeout(what, timeoutMs));"));
        assertEquals(1, count(src,
                "android.util.Log.w(\"VC_WEBLINK\", "
                        + "com.linyuan.app.core.FeatureLogText.webOpenFailed(t));"));
        assertEquals(1, count(src,
                "android.util.Log.w(\"VC_AMAP\", com.linyuan.app.core.FeatureLogText.amapInitFailed(t));"));

        assertFalse(src.contains("\"拉起主助手失败: \""));
        assertFalse(src.contains("\"主助手已拉起（等了 \""));
        assertFalse(src.contains("what + \" 超时 \" + timeoutMs + \"ms\""));
        assertFalse(src.contains("\"打开网页失败: \""));
        assertFalse(src.contains("\"高德初始化失败: \""));
    }

    @Test
    public void helperStaysPureJvm() throws IOException {
        String src = read(HELPER);
        assertTrue(src.contains("public static String taskStartFailed(String message)"));
        assertTrue(src.contains("public static String taskStartedAfter(int waitedMs)"));
        assertTrue(src.contains("public static String operationTimeout(String what, long timeoutMs)"));
        assertTrue(src.contains("public static String webOpenFailed(Throwable error)"));
        assertTrue(src.contains("public static String amapInitFailed(Throwable error)"));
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