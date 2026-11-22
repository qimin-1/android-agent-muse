package com.linyuan.app.core;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

/**
 * Locks the r370 extraction: MainActivity must delegate boolean/long parsing
 * and SettingsValues must own the accepted tokens and fallback rule.
 */
public class SettingsValuesParsingStructureTest {

    private static final Path ACTIVITY =
            Path.of("src/main/java/com/linyuan/app/MainActivity.java");
    private static final Path HELPER =
            Path.of("src/main/java/com/linyuan/app/core/SettingsValues.java");

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    public void activityDelegatesAndKeepsNoInlineParsing() throws IOException {
        String src = read(ACTIVITY);
        assertTrue(src.contains("SettingsValues.parseBool(v)"));
        assertTrue(src.contains("SettingsValues.parseLongOr(v, fallback)"));
        assertFalse(src.contains("\"true\".equalsIgnoreCase(v)"));
        assertFalse(src.contains("Long.parseLong(v.trim())"));
    }

    @Test
    public void helperOwnsTheParsingRules() throws IOException {
        String src = read(HELPER);
        assertTrue(src.contains("public static boolean parseBool(String raw)"));
        assertTrue(src.contains("public static long parseLongOr(String raw, long def)"));
        assertTrue(src.contains("\"true\".equalsIgnoreCase(raw)"));
        assertTrue(src.contains("Long.parseLong(raw.trim())"));
        assertTrue(src.contains("return def;"));
        assertFalse(src.contains("import android."));
    }
}