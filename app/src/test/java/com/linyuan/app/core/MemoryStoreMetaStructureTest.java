package com.linyuan.app.core;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

/**
 * Locks the r371 extraction: MainActivity must delegate memory title/budget
 * and MemoryStoreMeta must own the formatting and fallback.
 */
public class MemoryStoreMetaStructureTest {

    private static final Path ACTIVITY =
            Path.of("src/main/java/com/linyuan/app/MainActivity.java");
    private static final Path HELPER =
            Path.of("src/main/java/com/linyuan/app/core/MemoryStoreMeta.java");

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    public void activityDelegatesAndKeepsNoInlineRule() throws IOException {
        String src = read(ACTIVITY);
        assertTrue(src.contains("MemoryStoreMeta.title(MemoryDim.USER_DIMS)"));
        assertTrue(src.contains("MemoryStoreMeta.longTermBudget("));
        assertFalse(src.contains("Long-term memory (about the user: "));
        assertFalse(src.contains("if (mm <= 0)"));
    }

    @Test
    public void helperOwnsTheMetadataRules() throws IOException {
        String src = read(HELPER);
        assertTrue(src.contains("public static String title(String[] dims)"));
        assertTrue(src.contains("public static int longTermBudget(int configuredBudget)"));
        assertTrue(src.contains("Long-term memory (about the user: "));
        assertTrue(src.contains("title.append(\" / \")"));
        assertTrue(src.contains("DEFAULT_LONG_TERM_BUDGET = 350000"));
        assertFalse(src.contains("import android."));
    }
}