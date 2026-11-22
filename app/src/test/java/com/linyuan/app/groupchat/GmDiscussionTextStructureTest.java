package com.linyuan.app.groupchat;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

/** 锁住 r395：讨论生命周期系统文案改走 GmDiscussionText。 */
public class GmDiscussionTextStructureTest {

    private static final Path MANAGER =
            Path.of("src/main/java/com/linyuan/app/groupchat/GroupChatManager.java");
    private static final Path HELPER =
            Path.of("src/main/java/com/linyuan/app/groupchat/GmDiscussionText.java");

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    public void managerDelegatesAllDiscussionTexts() throws IOException {
        String src = read(MANAGER);
        assertTrue(src.contains("GmDiscussionText.startedBanner()"));
        assertTrue(src.contains("GmDiscussionText.resumedFrom(rr0)"));
        assertTrue(src.contains("GmDiscussionText.messageLimit()"));
        assertTrue(src.contains("GmDiscussionText.inquiryResumed(started)"));
        assertTrue(src.contains("GmDiscussionText.noActiveRoles()"));
        assertFalse(src.contains("讨论开始（自由发言，可沉默；一直讨论到全员确认最终方案为止）"));
        assertFalse(src.contains("\"从上次中断处继续：第 \""));
        assertFalse(src.contains("\"已达全群消息上限，讨论结束。\""));
        assertFalse(src.contains("started ? \"已收到你的确认，继续讨论。\""));
        assertFalse(src.contains("\"这个群还没有参战角色\""));
    }

    @Test
    public void helperOwnsTheDiscussionTexts() throws IOException {
        String src = read(HELPER);
        assertTrue(src.contains("static String startedBanner()"));
        assertTrue(src.contains("static String resumedFrom(int round)"));
        assertTrue(src.contains("static String messageLimit()"));
        assertTrue(src.contains("static String inquiryResumed(boolean started)"));
        assertTrue(src.contains("static String noActiveRoles()"));
        assertTrue(src.contains("从上次中断处继续：第 "));
        assertTrue(src.contains("已达全群消息上限"));
        assertFalse(src.contains("import android."));
    }
}