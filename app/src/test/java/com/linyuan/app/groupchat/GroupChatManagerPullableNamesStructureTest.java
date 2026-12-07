package com.linyuan.app.groupchat;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

/** 锁住 r384：少数派可拉取名单改走 GmRoundPlan.pullableNames。 */
public class GroupChatManagerPullableNamesStructureTest {

    private static final Path MANAGER =
            Path.of("src/main/java/com/linyuan/app/groupchat/GroupChatManager.java");
    private static final Path OPS =
            Path.of("src/main/java/com/linyuan/app/groupchat/GmConvergenceOps.java");
    private static final Path PLAN =
            Path.of("src/main/java/com/linyuan/app/groupchat/GmRoundPlan.java");

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    public void managerDelegatesAndKeepsNoInlineFiltering() throws IOException {
        String manager = read(MANAGER);
        assertTrue(manager.contains("GmConvergenceOps.pullableNames(this.db, roomId, run)"));
        assertFalse(manager.contains("run.pulledMemberIds.contains(m.id)"));
        assertFalse(manager.contains("sb.append(m.name).append(\"\\n\")"));

        String ops = read(OPS);
        assertTrue(ops.contains(
                "GmRoundPlan.pullableNames(all, c.notConfirmed, run.pulledMemberIds)"));
        assertFalse(ops.contains("run.pulledMemberIds.contains(m.id)"));
        assertFalse(ops.contains("sb.append(m.name).append(\"\\n\")"));
    }

    @Test
    public void planOwnsTheFilteringRules() throws IOException {
        String src = read(PLAN);
        assertTrue(src.contains("static String pullableNames(List<AppDatabase.GmMember> orderedMembers,"));
        assertTrue(src.contains("if (!m.active) {"));
        assertTrue(src.contains("if (notConfirmed.indexOf(m.name) >= 0) {"));
        assertTrue(src.contains("if (pulledIds.contains(m.id)) {"));
        assertTrue(src.contains("sb.append(m.name).append(\"\\n\")"));
        assertTrue(src.contains("return sb.length() == 0 ? null : sb.toString();"));
        assertFalse(src.contains("import android."));
    }
}