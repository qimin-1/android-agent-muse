package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

/** 锁住 r440：通知与系统岛诊断文案改走 IslandLogText。 */
public class IslandLogTextStructureTest {

    private static final Path ACTIVITY = Path.of("src/main/java/com/linyuan/app/MainActivity.java");
    /** V3-030：单聊回合外提到 MainChatRunner。 */
    private static final Path RUNNER = Path.of("src/main/java/com/linyuan/app/MainChatRunner.java");
    private static final Path HELPER =
            Path.of("src/main/java/com/linyuan/app/core/IslandLogText.java");

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    public void activityDelegatesIslandLogTexts() throws IOException {
        String src = read(ACTIVITY) + read(RUNNER)
                + read(Path.of("src/main/java/com/linyuan/app/MainLifecycle.java"));
        assertEquals(1, count(src,
                "android.util.Log.w(\"VC_NOTIFY\",\n"
                        + "                        com.linyuan.app.core.IslandLogText.notifyFailed(e.getMessage()));"));
        assertEquals(1, count(src,
                "android.util.Log.w(\"VC_ISLAND\", "
                        + "com.linyuan.app.core.IslandLogText.islandUnavailableFallback(t));"));
        assertEquals(1, count(src,
                "android.util.Log.w(\"VC_ISLAND\", "
                        + "com.linyuan.app.core.IslandLogText.backgroundPinFailed(t));"));
        assertEquals(1, count(src,
                "android.util.Log.w(\"VC_ISLAND\", "
                        + "com.linyuan.app.core.IslandLogText.callToggleFailed(t));"));
        assertEquals(1, count(src,
                "android.util.Log.w(\"VC_ISLAND\", "
                        + "com.linyuan.app.core.IslandLogText.foregroundUnpinFailed(t));"));

        assertFalse(src.contains("\"单聊提醒失败: \""));
        assertFalse(src.contains("\"系统岛不可用，回退应用内岛: \""));
        assertFalse(src.contains("\"退后台开桌面常驻失败: \""));
        assertFalse(src.contains("\"通话岛开关失败: \""));
        assertFalse(src.contains("\"回前台关桌面常驻失败: \""));
    }

    @Test
    public void helperStaysPureJvm() throws IOException {
        String src = read(HELPER);
        assertTrue(src.contains("public static String notifyFailed(String message)"));
        assertTrue(src.contains("public static String islandUnavailableFallback(Throwable error)"));
        assertTrue(src.contains("public static String backgroundPinFailed(Throwable error)"));
        assertTrue(src.contains("public static String callToggleFailed(Throwable error)"));
        assertTrue(src.contains("public static String foregroundUnpinFailed(Throwable error)"));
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