package com.linyuan.app.core;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

/**
 * Locks the r365 extraction: MainActivity must delegate the knowledge budget
 * and the helper must own the fallback, division and floor.
 */
public class KnowledgeBudgetStructureTest {

    private static final Path ACTIVITY =
            Path.of("src/main/java/com/linyuan/app/MainActivity.java");
    private static final Path HELPER =
            Path.of("src/main/java/com/linyuan/app/core/KnowledgeBudget.java");

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    public void activityDelegatesAndKeepsNoInlineRule() throws IOException {
        String src = read(ACTIVITY) + "\n" + read(Path.of("src/main/java/com/linyuan/app/MemoryPromptAssembler.java"));
        assertTrue(src.contains("KnowledgeBudget.fromMemoryStore(host.settings().memoryStoreBudgetTokens)"));
        assertFalse(src.contains("if (budget < 500)"));
        assertFalse(src.contains(": 8000) / 5"));
    }

    @Test
    public void helperOwnsTheBudgetRule() throws IOException {
        String src = read(HELPER);
        assertTrue(src.contains("public static int fromMemoryStore(int memoryStoreBudget)"));
        assertTrue(src.contains("memoryStoreBudget > 0 ? memoryStoreBudget : 8000"));
        assertTrue(src.contains("int budget = store / 5;"));
        assertTrue(src.contains("if (budget < 500)"));
        assertTrue(src.contains("budget = 500;"));
        assertFalse(src.contains("import android."));
    }
}