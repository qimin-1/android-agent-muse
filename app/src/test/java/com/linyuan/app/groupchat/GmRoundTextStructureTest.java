package com.linyuan.app.groupchat;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

/** 锁住 r393：轮末与拉回席系统消息改走 GmRoundText。 */
public class GmRoundTextStructureTest {

    private static final Path MANAGER =
            Path.of("src/main/java/com/linyuan/app/groupchat/GroupChatManager.java");
    private static final Path HELPER =
            Path.of("src/main/java/com/linyuan/app/groupchat/GmRoundText.java");

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    public void managerDelegatesAllRoundTexts() throws IOException {
        String src = read(MANAGER);
        assertTrue(src.contains("GmRoundText.resumeSkipped(resumeSkipped, round + 1)"));
        assertTrue(src.contains("GmRoundText.roundSummary(round, conv.confirmed, conv.active)"));
        assertTrue(src.contains("GmRoundText.inquirySummary(pend.size(), urgentQuestion)"));
        assertTrue(src.contains("GmRoundText.done(conv.active)"));
        assertTrue(src.contains("GmRoundText.doneByDefault(conv.confirmed, conv.active,"));
        assertTrue(src.contains("GmRoundText.allSilent(conv.notConfirmed.isEmpty()"));
        assertTrue(src.contains("GmRoundText.pulledBack(mem.name, cand.name, why)"));
        assertFalse(src.contains("\"本轮的 \" + resumeSkipped"));
        assertFalse(src.contains("\"第 \" + round + \" 轮结束 · 已确认 \""));
        assertFalse(src.contains("\"有 \" + pend.size() + \" 个问题需要向你确认"));
        assertFalse(src.contains("\"全员（\" + conv.active + \" 位）都确认了最终方案"));
        assertFalse(src.contains("\" 位已确认，其余 \""));
        assertFalse(src.contains("\"连续两轮所有角色都选择了不发言，讨论结束。\""));
        assertFalse(src.contains("\" 把「\" + cand.name + \"」拉回了讨论\""));
    }

    @Test
    public void helperOwnsTheRoundTexts() throws IOException {
        String src = read(HELPER);
        assertTrue(src.contains("static String resumeSkipped(int count, int nextRound)"));
        assertTrue(src.contains("static String roundSummary(int round, int confirmed, int active)"));
        assertTrue(src.contains("static String inquirySummary(int questions, boolean urgent)"));
        assertTrue(src.contains("static String done(int active)"));
        assertTrue(src.contains("static String doneByDefault("));
        assertTrue(src.contains("static String allSilent(String notConfirmedJoined)"));
        assertTrue(src.contains("static String pulledBack(String puller, String target, String reason)"));
        assertTrue(src.contains("连续两轮所有角色都选择了不发言，讨论结束。"));
        assertTrue(src.contains("视为默认同意，讨论完成。"));
        assertFalse(src.contains("import android."));
    }
}