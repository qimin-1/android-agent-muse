package com.linyuan.app.core;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

/**
 * Locks the r360 responsibility extraction: MainActivity must delegate the
 * assistant token split to AssistantBudget and keep no inline math.
 */
public class AssistantBudgetStructureTest {

    private static final Path ACTIVITY =
            Path.of("src/main/java/com/linyuan/app/MainActivity.java");
    /** L-011：工具派发里的 assistantPartitionBudget 调用在 ToolDispatchPanel。 */
    private static final Path TOOLS = Path.of("src/main/java/com/linyuan/app/ToolDispatchPanel.java");
    private static final Path BUDGET =
            Path.of("src/main/java/com/linyuan/app/core/AssistantBudget.java");

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    public void activityDelegatesWithTheSelfStoreSetting() throws IOException {
        String src = read(ACTIVITY) + read(TOOLS);
        assertTrue(src.contains("int assistantPartitionBudget() {"));
        assertTrue(src.contains("AssistantBudget.partition("));
        assertTrue(src.contains("settings == null ? 0 : settings.selfStoreBudgetTokens"));
        assertFalse(src.contains("Math.max(1, (mm + s) / 3)"));
        assertFalse(src.contains("if (s <= 0) s = 100000;"));
    }

    @Test
    public void helperOwnsTheDefaultAndTheClamp() throws IOException {
        String src = read(BUDGET);
        assertTrue(src.contains("public static int partition(int longTermBudget, int selfStoreBudget)"));
        assertTrue(src.contains("selfStoreBudget > 0 ? selfStoreBudget : 100000"));
        assertTrue(src.contains("return Math.max(1, (longTermBudget + self) / 3);"));
    }
}