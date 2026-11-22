package com.linyuan.app.core;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

/**
 * Locks the r362 extraction: MainActivity must delegate secret masking to the
 * pure helper, and the helper must own the length rule.
 */
public class SecretMaskTextStructureTest {

    private static final Path ACTIVITY =
            Path.of("src/main/java/com/linyuan/app/MainActivity.java");
    private static final Path HELPER =
            Path.of("src/main/java/com/linyuan/app/core/SecretMaskText.java");

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    public void activityDelegatesAndKeepsNoInlineRule() throws IOException {
        String src = read(ACTIVITY);
        assertTrue(src.contains("SecretMaskText.mask(key)"));
        assertFalse(src.contains("key.substring(0, 6) + \"****\""));
        assertFalse(src.contains("key.length() <= 10"));
    }

    @Test
    public void helperOwnsTheMaskingRule() throws IOException {
        String src = read(HELPER);
        assertTrue(src.contains("public static String mask(String key)"));
        assertTrue(src.contains("key.length() <= 10"));
        assertTrue(src.contains("\"****\""));
        assertTrue(src.contains("key.substring(key.length() - 4)"));
        assertFalse(src.contains("import android."));
    }
}