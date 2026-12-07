package com.linyuan.app.core;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

/** 锁住 r431：设置页折叠段标题改走 SettingsSectionText。 */
public class SettingsSectionTextStructureTest {

    private static final Path ACTIVITY = Path.of("src/main/java/com/linyuan/app/MainActivity.java");
    /** V3-030：相关实现已外提。 */
    private static final Path HIDER = Path.of("src/main/java/com/linyuan/app/SettingsSectionHider.java");
    /** L-011：设置页折叠区初始化在 UiChromePanel。 */
    private static final Path CHROME = Path.of("src/main/java/com/linyuan/app/UiChromePanel.java");
    private static final Path HELPER =
            Path.of("src/main/java/com/linyuan/app/core/SettingsSectionText.java");
    private static final Path TABLET =
            Path.of("src/main/java/com/linyuan/app/ui/TabletSettingsLayout.java");

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    public void activityDelegatesSettingsSectionTexts() throws IOException {
        String src = read(ACTIVITY) + read(CHROME) + read(HIDER);
        assertTrue(src.contains("String[][] sections = "
                + "com.linyuan.app.core.SettingsSectionText.sections();"));
        assertTrue(read(TABLET).contains("String[] titles = "
                + "com.linyuan.app.core.SettingsSectionText.titles();"));
        assertTrue(src.contains("com.linyuan.app.core.SettingsSectionText.searchApiTitle(),"));
        assertTrue(src.contains("com.linyuan.app.core.SettingsSectionText.backgroundTitle());"));

        assertFalse(src.contains("{\"开关\", \"switch\"}"));
        assertFalse(src.contains("\"模型与 API\""));
        assertFalse(src.contains("\"自我蒸馏\""));
        assertFalse(src.contains("\"搜索 API 地址（可选）\""));
        assertFalse(src.contains("\"🌀 后台运行\""));
        assertFalse(src.contains("String[] titles = {\"开关\""));
    }

    @Test
    public void helperOwnsSettingsSectionTexts() throws IOException {
        String src = read(HELPER);
        assertTrue(src.contains("public static String switchSection()"));
        assertTrue(src.contains("public static String modelSection()"));
        assertTrue(src.contains("public static String parameterSection()"));
        assertTrue(src.contains("public static String personaSection()"));
        assertTrue(src.contains("public static String voiceprintSection()"));
        assertTrue(src.contains("public static String searchApiTitle()"));
        assertTrue(src.contains("public static String backgroundTitle()"));
        assertTrue(src.contains("public static String[][] sections()"));
        assertTrue(src.contains("public static String[] titles()"));
        assertTrue(src.contains("🌀 后台运行"));
        assertFalse(src.contains("import android."));
    }
}