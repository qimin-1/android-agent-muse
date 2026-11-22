package com.linyuan.app.groupchat;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

/**
 * Locks the r367 extraction: GroupChatManager must delegate the admission
 * gates, and GmStartGate must own the thresholds and texts.
 */
public class GmStartGateStructureTest {

    private static final Path MANAGER =
            Path.of("src/main/java/com/linyuan/app/groupchat/GroupChatManager.java");
    private static final Path HELPER =
            Path.of("src/main/java/com/linyuan/app/groupchat/GmStartGate.java");

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    public void managerDelegatesAndKeepsNoInlineText() throws IOException {
        String src = read(MANAGER);
        assertTrue(src.contains("GmStartGate.busy()"));
        assertTrue(src.contains("GmStartGate.shouldWait(tries)"));
        assertTrue(src.contains("GmStartGate.atLimit(this.roomRuns.size(), MAX_PARALLEL_ROOMS)"));
        assertTrue(src.contains("GmStartGate.limitMessage("));
        assertFalse(src.contains("\"这个群正在讨论中\""));
        assertFalse(src.contains("tries <= 20"));
        assertFalse(src.contains("this.roomRuns.size() >= MAX_PARALLEL_ROOMS"));
    }

    @Test
    public void helperOwnsTheGateRules() throws IOException {
        String src = read(HELPER);
        assertTrue(src.contains("static String busy()"));
        assertTrue(src.contains("static boolean shouldWait(int tries)"));
        assertTrue(src.contains("static boolean atLimit(int activeRooms, int maxParallelRooms)"));
        assertTrue(src.contains("MAX_WAIT_TRIES = 20"));
        assertTrue(src.contains("tries <= MAX_WAIT_TRIES"));
        assertTrue(src.contains("activeRooms >= maxParallelRooms"));
        assertTrue(src.contains("请先停一个再开"));
        assertFalse(src.contains("import android."));
    }
}