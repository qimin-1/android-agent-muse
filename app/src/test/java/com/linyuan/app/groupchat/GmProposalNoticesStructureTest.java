package com.linyuan.app.groupchat;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

/**
 * Locks the r368 extraction: GroupChatManager must delegate batch-proposal
 * texts, and GmProposalNotices must own the wording.
 */
public class GmProposalNoticesStructureTest {

    private static final Path MANAGER =
            Path.of("src/main/java/com/linyuan/app/groupchat/GroupChatManager.java");
    private static final Path HELPER =
            Path.of("src/main/java/com/linyuan/app/groupchat/GmProposalNotices.java");

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    public void managerDelegatesAndKeepsNoInlineText() throws IOException {
        String src = read(MANAGER);
        assertTrue(src.contains("GmProposalNotices.confirmTitle(total)"));
        assertTrue(src.contains("GmProposalNotices.confirmBody()"));
        assertTrue(src.contains("GmProposalNotices.failedAt(done + 1, err)"));
        assertTrue(src.contains("GmProposalNotices.appliedAll(done)"));
        assertFalse(src.contains("\"确认应用全部 \""));
        assertFalse(src.contains("后面的没有应用"));
        assertFalse(src.contains("\"已应用全部 \""));
    }

    @Test
    public void helperOwnsTheWording() throws IOException {
        String src = read(HELPER);
        assertTrue(src.contains("static String confirmTitle(int total)"));
        assertTrue(src.contains("static String confirmBody()"));
        assertTrue(src.contains("static String failedAt(int itemNumber, String error)"));
        assertTrue(src.contains("static String appliedAll(int total)"));
        assertTrue(src.contains("先添加角色 → 再排发言顺序 → 最后改配置"));
        assertTrue(src.contains("后面的不会继续"));
        assertTrue(src.contains("（后面的没有应用）"));
        assertFalse(src.contains("import android."));
    }
}