package com.linyuan.app.core;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

/**
 * Locks the r373 extraction: MainActivity must delegate persona sample text
 * and PersonaDialogueText must own marker cutting, threshold and tail cap.
 */
public class PersonaDialogueTextStructureTest {

    private static final Path ACTIVITY =
            Path.of("src/main/java/com/linyuan/app/MainActivity.java");
    /** L-011：人格蒸馏区外提到 PersonaPanel。 */
    private static final Path PANEL = Path.of("src/main/java/com/linyuan/app/PersonaPanel.java");
    private static final Path HELPER =
            Path.of("src/main/java/com/linyuan/app/core/PersonaDialogueText.java");

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    public void activityDelegatesAndKeepsNoInlineRule() throws IOException {
        String src = read(ACTIVITY) + read(PANEL);
        assertTrue(src.contains("PersonaDialogueText.stripInternalMarkers("));
        assertTrue(src.contains("PersonaDialogueText.hasEnough("));
        assertTrue(src.contains("PersonaDialogueText.cap("));
        assertFalse(src.contains("private String stripInternalMarkers"));
        assertFalse(src.contains("indexOf(\"@@\")"));
        assertFalse(src.contains("MAX_CHARS = 120000"));
        assertFalse(src.contains("（较早的对话已省略）"));
    }

    @Test
    public void helperOwnsTheSampleRules() throws IOException {
        String src = read(HELPER);
        assertTrue(src.contains("public static String stripInternalMarkers(String content)"));
        assertTrue(src.contains("public static boolean hasEnough(int privateCount, int groupCount)"));
        assertTrue(src.contains("public static String cap(String dialogue)"));
        assertTrue(src.contains("MAX_CHARS = 120000"));
        assertTrue(src.contains("MIN_MESSAGES = 5"));
        assertTrue(src.contains("（较早的对话已省略）"));
        assertFalse(src.contains("import android."));
    }
}