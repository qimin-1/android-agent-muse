package com.linyuan.app.core;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

/** 锁住 r382：设置页说明改走 SettingsHintText。 */
public class SettingsHintTextStructureTest {

    private static final Path ACTIVITY =
            Path.of("src/main/java/com/linyuan/app/MainActivity.java");
    /** L-011：设置页表单外提到 SettingsFormPanel。 */
    private static final Path PANEL = Path.of("src/main/java/com/linyuan/app/SettingsFormPanel.java");
    private static final Path HELPER =
            Path.of("src/main/java/com/linyuan/app/core/SettingsHintText.java");

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    public void activityDelegatesAndKeepsNoInlineCopy() throws IOException {
        String src = read(ACTIVITY) + read(PANEL).replace("a.settings.", "settings.");
        assertTrue(src.contains("SettingsHintText.build("));
        assertTrue(src.contains("settings.visionUseMainModel, settings.chatModel, settings.model, settings.visionModel"));
        assertFalse(src.contains("OpenAI 兼容服务：填写"));
        assertFalse(src.contains("端上离线 SenseVoice"));
        assertFalse(src.contains("内置 Bing 搜索"));
    }

    @Test
    public void helperOwnsAllParagraphs() throws IOException {
        String src = read(HELPER);
        assertTrue(src.contains("public static String build(boolean visionUseMainModel, String chatModel,"));
        assertTrue(src.contains("OpenAI 兼容服务：填写"));
        assertTrue(src.contains("端上离线 SenseVoice"));
        assertTrue(src.contains("用主模型识图（图片直接发给 "));
        assertTrue(src.contains("上传图片时先用独立视觉模型（默认 "));
        assertTrue(src.contains("内置 Bing 搜索"));
        assertFalse(src.contains("import android."));
    }
}