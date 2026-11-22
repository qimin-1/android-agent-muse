package com.linyuan.app.groupchat;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

/** 锁住 r392：启停/重试直操作文案改走 GmControlText。 */
public class GmControlTextStructureTest {

    private static final Path MANAGER =
            Path.of("src/main/java/com/linyuan/app/groupchat/GroupChatManager.java");
    private static final Path HELPER =
            Path.of("src/main/java/com/linyuan/app/groupchat/GmControlText.java");

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    public void managerDelegatesAllControlTexts() throws IOException {
        String src = read(MANAGER);
        assertTrue(src.contains("GmControlText.pausedNotice()"));
        assertEquals(2, count(src, "GmControlText.startedNotice(hasAsk, alreadyDiscussed)"));
        assertTrue(src.contains("GmControlText.startedToast()"));
        assertTrue(src.contains("GmControlText.retryNeedsStart()"));
        assertTrue(src.contains("GmControlText.retryRestart()"));
        assertTrue(src.contains("GmControlText.seqNotFound(seq)"));
        assertFalse(src.contains("\"已暂停讨论（重新打开「▶ 讨论」后才能继续）。\""));
        assertFalse(src.contains("alreadyDiscussed ? \"已开启讨论："));
        assertFalse(src.contains("\"已开启讨论：说出你的需求，成员们就会开始讨论。\""));
        assertFalse(src.contains("\"已开启讨论：说出你的需求，他们就会开始\""));
        assertFalse(src.contains("\"先打开「▶ 讨论」开关，再点重试\""));
        assertFalse(src.contains("\"重新开始讨论（从断掉的角色继续）\""));
        assertFalse(src.contains("\"找不到 #\" + seq"));
    }

    @Test
    public void helperOwnsTheControlTexts() throws IOException {
        String src = read(HELPER);
        assertTrue(src.contains("static String pausedNotice()"));
        assertTrue(src.contains("static String startedNotice(boolean hasAsk, boolean alreadyDiscussed)"));
        assertTrue(src.contains("static String startedToast()"));
        assertTrue(src.contains("static String retryNeedsStart()"));
        assertTrue(src.contains("static String retryRestart()"));
        assertTrue(src.contains("static String seqNotFound(int seq)"));
        assertTrue(src.contains("已暂停讨论（重新打开「▶ 讨论」后才能继续）。"));
        assertTrue(src.contains("已开启讨论：接着之前的内容继续。"));
        assertTrue(src.contains("找不到 #"));
        assertFalse(src.contains("import android."));
    }

    private static int count(String text, String needle) {
        int n = 0;
        int at = 0;
        while ((at = text.indexOf(needle, at)) >= 0) {
            n++;
            at += needle.length();
        }
        return n;
    }
}