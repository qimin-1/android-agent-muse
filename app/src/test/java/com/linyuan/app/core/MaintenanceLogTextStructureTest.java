package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

/** 锁住 r441：维护与睡眠整理文案改走 MaintenanceLogText。 */
public class MaintenanceLogTextStructureTest {

    private static final Path ACTIVITY = Path.of("src/main/java/com/linyuan/app/MainActivity.java");
    /** L-011：设置页表单外提到 SettingsFormPanel。 */
    private static final Path PANEL = Path.of("src/main/java/com/linyuan/app/SettingsFormPanel.java");
    private static final Path HELPER =
            Path.of("src/main/java/com/linyuan/app/core/MaintenanceLogText.java");

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    public void activityDelegatesMaintenanceLogTexts() throws IOException {
        String src = read(ACTIVITY) + read(PANEL).replace("a.settings.", "settings.");
        assertEquals(1, count(src,
                "android.util.Log.i(\"VC_MEM\", "
                        + "com.linyuan.app.core.MaintenanceLogText.memoryRestored(n));"));
        assertEquals(1, count(src,
                "android.util.Log.w(\"VC_MEM\", "
                        + "com.linyuan.app.core.MaintenanceLogText.memoryRestoreFailed(e.getMessage()));"));
        assertEquals(1, count(src,
                "android.util.Log.i(\"VC_SEARCH\", "
                        + "com.linyuan.app.core.MaintenanceLogText.searchLimitRaised());"));
        assertEquals(1, count(src,
                "android.util.Log.w(\"VC_SEARCH\", "
                        + "com.linyuan.app.core.MaintenanceLogText.searchLimitRaiseFailed(e.getMessage()));"));
        assertEquals(1, count(src,
                "android.util.Log.i(\"VC_GM\", "
                        + "com.linyuan.app.core.MaintenanceLogText.groupWebEnabled(n));"));
        assertEquals(1, count(src,
                "android.util.Log.w(\"VC_GM\", "
                        + "com.linyuan.app.core.MaintenanceLogText.groupWebEnableFailed(e.getMessage()));"));
        assertEquals(1, count(src,
                "android.util.Log.i(\"VC_DB\", "
                        + "com.linyuan.app.core.MaintenanceLogText.orphanRowsCleaned(n));"));
        assertEquals(1, count(src,
                "android.util.Log.w(\"VC_DB\", "
                        + "com.linyuan.app.core.MaintenanceLogText.orphanCleanFailed(e.getMessage()));"));
        assertEquals(1, count(src,
                "android.util.Log.i(\"VC_MEM\", "
                        + "com.linyuan.app.core.MaintenanceLogText.sleepArchiveDone(cands.size()));"));
        assertEquals(1, count(src,
                "android.util.Log.w(\"VC_MEM\", "
                        + "com.linyuan.app.core.MaintenanceLogText.sleepArchiveFailed(e.getMessage()));"));

        assertFalse(src.contains("\"已恢复被误归档的记忆 \""));
        assertFalse(src.contains("\"修复误归档失败: \""));
        assertFalse(src.contains("\"搜索每分钟上限由旧默认 6 抬到 30\""));
        assertFalse(src.contains("\"抬升搜索每分钟上限失败: \""));
        assertFalse(src.contains("\"已为 \" + n + \" 个群聊角色打开联网\""));
        assertFalse(src.contains("\"打开群聊联网失败: \""));
        assertFalse(src.contains("\"清理已删群聊的孤儿数据：\""));
        assertFalse(src.contains("\"清理孤儿数据失败: \""));
        assertFalse(src.contains("\"睡眠整理：归档 \""));
        assertFalse(src.contains("\"睡眠整理失败: \""));
    }

    @Test
    public void helperStaysPureJvm() throws IOException {
        String src = read(HELPER);
        assertTrue(src.contains("public static String memoryRestored(int count)"));
        assertTrue(src.contains("public static String memoryRestoreFailed(String message)"));
        assertTrue(src.contains("public static String searchLimitRaised()"));
        assertTrue(src.contains("public static String searchLimitRaiseFailed(String message)"));
        assertTrue(src.contains("public static String groupWebEnabled(int count)"));
        assertTrue(src.contains("public static String groupWebEnableFailed(String message)"));
        assertTrue(src.contains("public static String orphanRowsCleaned(int count)"));
        assertTrue(src.contains("public static String orphanCleanFailed(String message)"));
        assertTrue(src.contains("public static String sleepArchiveDone(int count)"));
        assertTrue(src.contains("public static String sleepArchiveFailed(String message)"));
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