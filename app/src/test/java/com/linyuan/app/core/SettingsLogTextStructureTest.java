package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

/** 锁住 r439：设置页诊断文案改走 SettingsLogText。 */
public class SettingsLogTextStructureTest {

    private static final Path ACTIVITY = Path.of("src/main/java/com/linyuan/app/MainActivity.java");
    /** V3-030：相关实现已外提。 */
    private static final Path HIDER = Path.of("src/main/java/com/linyuan/app/SettingsSectionHider.java");
    /** V3-082：密钥打码/SHA1 日志外提到 AuxSettingsBinder。 */
    private static final Path BINDER = Path.of("src/main/java/com/linyuan/app/ui/AuxSettingsBinder.java");
    private static final Path HELPER =
            Path.of("src/main/java/com/linyuan/app/core/SettingsLogText.java");

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    /** r640 起设置页「粘贴」菜单的初始化日志在 WindowChrome。 */
    private static final Path CHROME = Path.of("src/main/java/com/linyuan/app/ui/WindowChrome.java");

    @Test
    public void activityDelegatesSettingsLogTexts() throws IOException {
        String src = read(ACTIVITY) + read(HIDER) + read(BINDER);
        assertEquals(1, count(read(CHROME),
                "android.util.Log.w(\"VC_SETTINGS\", SettingsLogText.pasteButtonInitFailed(t));"));
        assertEquals(1, count(src,
                "android.util.Log.w(\"VC_SETTINGS\", "
                        + "SettingsLogText.secretMaskInitFailed(e.getMessage()));"));
        assertEquals(1, count(src,
                "android.util.Log.w(\"VC_SETTINGS\", "
                        + "SettingsLogText.amapSha1Failed(e.getMessage()));"));
        assertEquals(1, count(src,
                "android.util.Log.i(\"VC_SETTINGS\", "
                        + "com.linyuan.app.core.SettingsLogText.basicSettingsHidden());"));
        assertEquals(1, count(src,
                "android.util.Log.w(\"VC_SETTINGS\", "
                        + "com.linyuan.app.core.SettingsLogText.basicSettingsHideFailed(t.getMessage()));"));
        assertEquals(1, count(src,
                "android.util.Log.w(\"VC_SETTINGS\", "
                        + "com.linyuan.app.core.SettingsLogText.sectionTitleMissing(startTitle));"));
        assertEquals(1, count(src,
                "android.util.Log.i(\"VC_SETTINGS\", "
                        + "com.linyuan.app.core.SettingsLogText.sectionHidden(startTitle, start, end - 1));"));

        assertFalse(src.contains("\"设置页输入框粘贴按钮初始化失败: \""));
        assertFalse(src.contains("\"密钥打码初始化失败: \""));
        assertFalse(src.contains("\"高德 SHA1 显示失败: \""));
        assertFalse(src.contains("\"基础功能设置已整段隐藏\""));
        assertFalse(src.contains("\"隐藏基础功能设置失败: \""));
        assertFalse(src.contains("\"找不到段标题：\""));
        assertFalse(src.contains("\"隐藏段 [\""));
    }

    @Test
    public void helperStaysPureJvm() throws IOException {
        String src = read(HELPER);
        assertTrue(src.contains("public static String pasteButtonInitFailed(Throwable error)"));
        assertTrue(src.contains("public static String secretMaskInitFailed(String message)"));
        assertTrue(src.contains("public static String amapSha1Failed(String message)"));
        assertTrue(src.contains("public static String basicSettingsHidden()"));
        assertTrue(src.contains("public static String basicSettingsHideFailed(String message)"));
        assertTrue(src.contains("public static String sectionTitleMissing(String title)"));
        assertTrue(src.contains("public static String sectionHidden(String title, int start, int endInclusive)"));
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