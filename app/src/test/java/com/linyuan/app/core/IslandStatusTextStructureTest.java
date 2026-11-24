package com.linyuan.app.core;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

/**
 * Locks the r372 extraction: MainActivity must delegate island status text
 * and IslandStatusText must own the leading-emoji set.
 */
public class IslandStatusTextStructureTest {

    private static final Path ACTIVITY =
            Path.of("src/main/java/com/linyuan/app/MainActivity.java");
    /** r637 起岛状态归一化在 IslandBridge。 */
    private static final Path BRIDGE =
            Path.of("src/main/java/com/linyuan/app/ui/IslandBridge.java");
    private static final Path HELPER =
            Path.of("src/main/java/com/linyuan/app/core/IslandStatusText.java");

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    public void activityDelegatesAndDropsInlineScanner() throws IOException {
        String bridge = read(BRIDGE);
        assertTrue(bridge.contains("IslandStatusText.normalize(status)"));
        assertFalse(bridge.contains("isIslandStatusEmoji"));
        assertFalse(bridge.contains("0x23F3"));
        assertFalse(bridge.contains("cp = s.codePointAt(0)"));
    }

    @Test
    public void helperOwnsTheEmojiSet() throws IOException {
        String src = read(HELPER);
        assertTrue(src.contains("public static String normalize(String status)"));
        assertTrue(src.contains("static boolean isStatusEmoji(int cp)"));
        assertTrue(src.contains("0x23F3"));
        assertTrue(src.contains("0xFE0F"));
        assertTrue(src.contains("\"正在处理…\""));
        assertFalse(src.contains("import android."));
    }
}