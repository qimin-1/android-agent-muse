package com.linyuan.app.core;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

/**
 * Locks the r354 responsibility extraction: MainActivity must delegate the
 * call-mode prompt to the pure CallModePrompt helper and keep no inline copy.
 */
public class CallModePromptStructureTest {

    private static final Path ACTIVITY =
            Path.of("src/main/java/com/linyuan/app/MainActivity.java");
    private static final Path PROMPT =
            Path.of("src/main/java/com/linyuan/app/core/CallModePrompt.java");

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    public void activityDelegatesToTheHelper() throws IOException {
        String src = read(ACTIVITY);
        assertTrue(src.contains("CallModePrompt.hint(callSession().isActive())"));
        assertTrue(src.contains("private String inputModeHint() {"));
        assertFalse("old helper method must be gone", src.contains("shopMethodBlock("));
        assertFalse(src.contains("【Voice call in progress"));
        assertFalse(src.contains("Follow this method whenever"));
        assertFalse(src.contains("· Answer in plain, colloquial language"));
    }

    @Test
    public void helperOwnsBothPromptBlocksInOrder() throws IOException {
        String src = read(PROMPT);
        assertTrue(src.contains("public static String hint(boolean callActive)"));
        assertTrue(src.contains("return CALL_HINT + SHOP_METHOD;"));
        assertTrue(src.contains("【Voice call in progress"));
        assertTrue(src.contains("【Follow this method whenever"));
        assertTrue(src.indexOf("【Voice call in progress")
                < src.indexOf("【Follow this method whenever"));
        assertFalse("helper must stay Android-free", src.contains("import android."));
    }
}