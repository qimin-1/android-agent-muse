package com.linyuan.app.groupchat;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

/** 锁住 r386：失败角色判定改走 GmResumeAnchor.pendingFailureRole。 */
public class GroupChatManagerPendingFailureStructureTest {

    private static final Path MANAGER =
            Path.of("src/main/java/com/linyuan/app/groupchat/GroupChatManager.java");
    private static final Path ANCHOR =
            Path.of("src/main/java/com/linyuan/app/groupchat/GmResumeAnchor.java");

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    public void managerDelegatesAndKeepsNoInlineScan() throws IOException {
        String src = read(MANAGER);
        assertTrue(src.contains("GmResumeAnchor.pendingFailureRole("));
        assertTrue(src.contains("GmResumeAnchor.unrecoveredFailureMember("));
        assertTrue(src.contains("this.db.listGmMessages(roomId, 200), this.db.listGmMembers(roomId)"));
        assertFalse(src.contains("boolean recovered = false;"));
        assertFalse(src.contains("c.contains(\"请求失败\")"));
        assertFalse(src.contains("findMemberByName("));
        assertFalse(src.contains("roleNameFromFailureNotice("));
    }

    @Test
    public void anchorOwnsTheRecoveryRules() throws IOException {
        String src = read(ANCHOR);
        assertTrue(src.contains("static String pendingFailureRole(List<AppDatabase.GmMessage> msgs,"));
        assertTrue(src.contains("static AppDatabase.GmMember unrecoveredFailureMember(List<AppDatabase.GmMessage> msgs,"));
        assertTrue(src.contains("if (!\"system\".equals(kind)) {"));
        assertTrue(src.contains("roleNameFromFailureNotice(c)"));
        assertTrue(src.contains("spokeAfterIgnoringThought(msgs, m.id, failed.id) ? null : failed.name"));
        assertTrue(src.contains("if (memberSpokeAfter(msgs, m.id, failed.id)) {"));
        assertTrue(src.contains("!m.isThought"));
        assertFalse(src.contains("import android."));
    }
}