package com.linyuan.app.groupchat;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

/**
 * Locks the r353 responsibility extraction: GroupChatManager must delegate the
 * administrator escalation notices to the pure GmAdminNotices helper.
 */
public class GmAdminNoticesStructureTest {

    private static final Path MANAGER =
            Path.of("src/main/java/com/linyuan/app/groupchat/GroupChatManager.java");
    private static final Path NOTICES =
            Path.of("src/main/java/com/linyuan/app/groupchat/GmAdminNotices.java");

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    public void managerDelegatesAllEscalationNotices() throws IOException {
        String src = read(MANAGER);
        assertTrue(src.contains("GmAdminNotices.repeatPausedBody("));
        assertTrue(src.contains("GmAdminNotices.repeatAlertTitle("));
        assertTrue(src.contains("GmAdminNotices.repeatAlertBody("));
        assertTrue(src.contains("GmAdminNotices.failurePausedBody("));
        assertTrue(src.contains("GmAdminNotices.failureAlertTitle("));
        assertTrue(src.contains("GmAdminNotices.failureAlertBody("));
        assertTrue(src.contains("GmAdminNotices.failureAnswerFallback("));
        assertTrue(src.contains("GmAdminNotices.basicInfoNote("));
        assertFalse(src.contains("次出现生成循环（重复片段："));
        assertFalse(src.contains("反复请求失败的通知"));
        assertFalse(src.contains("管理员已清空本群的基础信息公告"));
        assertFalse(src.contains("个 id 在基础信息库里不存在"));
    }

    @Test
    public void helperOwnsTheNoticeText() throws IOException {
        String src = read(NOTICES);
        assertTrue(src.contains("static String repeatPausedBody("));
        assertTrue(src.contains("static String failureAnswerFallback("));
        assertTrue(src.contains("static String basicInfoNote("));
        assertTrue(src.contains("已暂停等管理员核验"));
        assertTrue(src.contains("管理员会给你发消息说明情况"));
        assertTrue(src.contains("管理员已清空本群的基础信息公告"));
    }
}