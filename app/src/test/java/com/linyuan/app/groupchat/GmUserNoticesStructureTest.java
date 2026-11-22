package com.linyuan.app.groupchat;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

/**
 * Locks the r359 responsibility extraction: GroupChatManager must delegate the
 * group-chat entry toasts to GmUserNotices and keep no inline copy.
 */
public class GmUserNoticesStructureTest {

    private static final Path MANAGER =
            Path.of("src/main/java/com/linyuan/app/groupchat/GroupChatManager.java");
    private static final Path NOTICES =
            Path.of("src/main/java/com/linyuan/app/groupchat/GmUserNotices.java");

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    public void managerDelegatesEveryEntryToast() throws IOException {
        String src = read(MANAGER);
        assertTrue(src.contains("GmUserNotices.roomBusy()"));
        assertTrue(src.contains("GmUserNotices.noMembers()"));
        assertTrue(src.contains("GmUserNotices.shouldWarnVision(visionFailed)"));
        assertTrue(src.contains("GmUserNotices.visionFailed(visionFailed)"));
        assertTrue(src.contains("GmUserNotices.requirementsRecorded()"));
        assertFalse(src.contains("这个群正在讨论中…可先暂停"));
        assertFalse(src.contains("先添加成员"));
        assertFalse(src.contains("张图片没识别成功"));
        assertFalse(src.contains("已记下你的需求"));
    }

    @Test
    public void helperOwnsTheTextsAndTheCountRule() throws IOException {
        String src = read(NOTICES);
        assertTrue(src.contains("static String roomBusy()"));
        assertTrue(src.contains("static String noMembers()"));
        assertTrue(src.contains("static boolean shouldWarnVision(int failedCount)"));
        assertTrue(src.contains("return failedCount > 0;"));
        assertTrue(src.contains("static String visionFailed(int failedCount)"));
        assertTrue(src.contains("static String requirementsRecorded()"));
        assertTrue(src.contains("可以点聊天区的「重新识别」再试"));
    }
}