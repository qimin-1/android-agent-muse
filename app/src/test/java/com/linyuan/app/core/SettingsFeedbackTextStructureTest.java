package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

/** 锁住 r413：设置反馈文案改走 SettingsFeedbackText。 */
public class SettingsFeedbackTextStructureTest {

    private static final Path ACTIVITY = Path.of("src/main/java/com/linyuan/app/MainActivity.java");
    /** L-011：设置页表单外提到 SettingsFormPanel。 */
    private static final Path PANEL = Path.of("src/main/java/com/linyuan/app/SettingsFormPanel.java");
    /** L-011：提示词预览/全屏入口在 UiChromePanel。 */
    private static final Path CHROME = Path.of("src/main/java/com/linyuan/app/UiChromePanel.java");
    private static final Path HELPER = Path.of("src/main/java/com/linyuan/app/core/SettingsFeedbackText.java");

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    public void activityDelegatesSettingsFeedbackTexts() throws IOException {
        String src = read(ACTIVITY) + read(PANEL).replace("a.settings.", "settings.") + read(CHROME);
        assertTrue(src.contains("toast(com.linyuan.app.core.SettingsFeedbackText.saved());"));
        assertTrue(src.contains("toast(com.linyuan.app.core.SettingsFeedbackText.needSearchKey());"));
        assertTrue(src.contains("toast(com.linyuan.app.core.SettingsFeedbackText.testingSearch());"));
        assertTrue(src.contains("msg = com.linyuan.app.core.SettingsFeedbackText.searchOk(results.length());"));
        assertTrue(src.contains("msg = com.linyuan.app.core.SettingsFeedbackText.searchFailed(e.getMessage());"));
        assertTrue(src.contains("toast(com.linyuan.app.core.SettingsFeedbackText.promptUpdated());"));
        assertTrue(src.contains("toast(com.linyuan.app.core.SettingsFeedbackText.memoryRepaired(n));"));

        assertFalse(src.contains("toast(\"设置已保存\");"));
        assertFalse(src.contains("\"请先填写搜索服务密钥\""));
        assertFalse(src.contains("\"正在测试搜索服务…\""));
        assertFalse(src.contains("\"✅ 搜索服务可用（返回 \" + results.length()"));
        assertFalse(src.contains("\"❌ 搜索服务不可用：\" + e.getMessage()"));
        assertFalse(src.contains("\"已更新系统提示词，点「保存设置」生效\""));
        assertFalse(src.contains("\"已恢复 \" + n + \" 条被误归档的记忆\""));
    }

    @Test
    public void helperOwnsSettingsFeedbackTexts() throws IOException {
        String src = read(HELPER);
        assertTrue(src.contains("public static String saved()"));
        assertTrue(src.contains("public static String needSearchKey()"));
        assertTrue(src.contains("public static String testingSearch()"));
        assertTrue(src.contains("public static String searchOk(int count)"));
        assertTrue(src.contains("public static String searchFailed(String message)"));
        assertTrue(src.contains("public static String promptUpdated()"));
        assertTrue(src.contains("public static String memoryRepaired(int count)"));
        assertTrue(src.contains("搜索服务可用"));
        assertTrue(src.contains("被误归档"));
        assertFalse(src.contains("import android."));
    }
}