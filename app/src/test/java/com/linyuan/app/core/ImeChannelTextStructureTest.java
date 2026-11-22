package com.linyuan.app.core;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

/**
 * Locks the r358 responsibility extraction: MainActivity must delegate the
 * keyboard-channel status text to ImeChannelText and keep no inline copy.
 */
public class ImeChannelTextStructureTest {

    private static final Path ACTIVITY =
            Path.of("src/main/java/com/linyuan/app/MainActivity.java");
    private static final Path TEXT =
            Path.of("src/main/java/com/linyuan/app/core/ImeChannelText.java");

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    public void activityDelegatesWithTheSettingsFlag() throws IOException {
        String src = read(ACTIVITY);
        assertTrue(src.contains("private String buildImeChannelSummary(boolean enabled, boolean canSilent, boolean isCurrent) {"));
        assertTrue(src.contains("ImeChannelText.summary("));
        assertTrue(src.contains("settings.imeRestoreAfterTyping"));
        assertFalse(src.contains("系统里已启用："));
        assertFalse(src.contains("能全自动切换输入法："));
        assertFalse(src.contains("一切就绪"));
    }

    @Test
    public void helperOwnsAllFourLinesAndTheFooterCondition() throws IOException {
        String src = read(TEXT);
        assertTrue(src.contains("public static String summary(boolean enabled, boolean canSilent,"));
        assertTrue(src.contains("系统里已启用："));
        assertTrue(src.contains("能全自动切换输入法："));
        assertTrue(src.contains("现在是当前输入法："));
        assertTrue(src.contains("打完自动切回："));
        assertTrue(src.contains("if (enabled && canSilent) {"));
        assertTrue(src.contains("一切就绪 ✅"));
    }
}