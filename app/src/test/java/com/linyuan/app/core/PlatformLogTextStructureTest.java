package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

/** 锁住 r444：平台辅助功能诊断文案改走 PlatformLogText。 */
public class PlatformLogTextStructureTest {

    private static final Path ACTIVITY = Path.of("src/main/java/com/linyuan/app/MainActivity.java");
    /** V3-030：相关实现已外提。 */
    private static final Path DOWNLOADS = Path.of("src/main/java/com/linyuan/app/DownloadsSaver.java");
    /** L-011：窗口层（大屏适配/顶部横幅）外提到 UiChromePanel。 */
    private static final Path CHROME = Path.of("src/main/java/com/linyuan/app/UiChromePanel.java");
    /** r636 起点位录制的三条诊断日志在 TapRecordingSession。 */
    private static final Path SESSION =
            Path.of("src/main/java/com/linyuan/app/tools/TapRecordingSession.java");
    private static final Path HELPER =
            Path.of("src/main/java/com/linyuan/app/core/PlatformLogText.java");
    private static final Path GM_FILES =
            Path.of("src/main/java/com/linyuan/app/groupchat/GmLocalFiles.java");
    private static final Path TABLET =
            Path.of("src/main/java/com/linyuan/app/ui/TabletSettingsLayout.java");

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    public void activityDelegatesPlatformLogTexts() throws IOException {
        String src = read(ACTIVITY) + read(CHROME) + read(DOWNLOADS);
        String session = read(SESSION);
        assertEquals(1, count(session,
                "android.util.Log.w(\"VC_TAPSCRIPT\", "
                        + "PlatformLogText.tapScriptMainThreadSkipped());"));
        assertEquals(1, count(session,
                "android.util.Log.w(\"VC_TAPSCRIPT\", "
                        + "PlatformLogText.confirmDialogFailed(t));"));
        assertEquals(1, count(session,
                "android.util.Log.i(\"VC_TAPSCRIPT\", "
                        + "PlatformLogText.tapPointsCleared(flow, n, reason));"));
        assertEquals(1, count(src,
                "android.util.Log.w(\"VC_PERCEPTION\", "
                        + "com.linyuan.app.core.PlatformLogText.perceptionTreeOpenFailed(t));"));
        assertEquals(1, count(src,
                "android.util.Log.w(\"VC_EXPORT\", "
                        + "com.linyuan.app.core.PlatformLogText.mediaStoreWriteFailed(e.getMessage()));"));
        assertEquals(1, count(src,
                "android.util.Log.w(\"VC_EXPORT\", "
                        + "com.linyuan.app.core.PlatformLogText.directWriteFailed(e.getMessage()));"));
        String tablet = read(TABLET);
        assertEquals(1, count(tablet,
                "android.util.Log.w(\"VC_TABLET\", "
                        + "com.linyuan.app.core.PlatformLogText.settingsRestoreFailed(t));"));
        assertEquals(1, count(tablet,
                "android.util.Log.w(\"VC_TABLET\", "
                        + "com.linyuan.app.core.PlatformLogText.settingsTwoColumnFailed(t));"));
        assertEquals(1, count(src,
                "android.util.Log.w(\"VC_MEMCONS\", "
                        + "com.linyuan.app.core.PlatformLogText.topNoticeFailed(t.getMessage()));"));

        assertFalse(src.contains("\"awaitTapDeleteConfirm 在主线程上被调用，跳过\""));
        assertFalse(src.contains("\"确认框弹不出来: \""));
        assertFalse(src.contains("\"clear flow=\""));
        assertFalse(src.contains("\"打开感知树失败: \""));
        assertFalse(src.contains("\"MediaStore 写入失败，试直接写: \""));
        assertFalse(src.contains("\"直接写入也失败: \""));
        assertFalse(src.contains("\"设置页还原失败: \""));
        assertFalse(src.contains("\"设置页两列布局失败（保持原样）: \""));
        assertFalse(src.contains("\"顶部公告失败: \""));
    }

    @Test
    public void groupChatFilesKeepOwnCopies() throws IOException {
        String gm = read(GM_FILES);
        assertTrue(gm.contains("MediaStore 写入失败，试直接写: "));
        assertTrue(gm.contains("直接写入也失败: "));

        String src = read(HELPER);
        assertTrue(src.contains("public static String tapScriptMainThreadSkipped()"));
        assertTrue(src.contains("public static String confirmDialogFailed(Throwable error)"));
        assertTrue(src.contains("public static String tapPointsCleared(String flow, int count, "
                + "String reason)"));
        assertTrue(src.contains("public static String perceptionTreeOpenFailed(Throwable error)"));
        assertTrue(src.contains("public static String mediaStoreWriteFailed(String message)"));
        assertTrue(src.contains("public static String directWriteFailed(String message)"));
        assertTrue(src.contains("public static String settingsRestoreFailed(Throwable error)"));
        assertTrue(src.contains("public static String settingsTwoColumnFailed(Throwable error)"));
        assertTrue(src.contains("public static String topNoticeFailed(String message)"));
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