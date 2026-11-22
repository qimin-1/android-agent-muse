package com.linyuan.app.groupchat;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

/**
 * Locks the r352 responsibility extraction: GroupChatManager must delegate the
 * administrator repeat-review text to the pure GmAdminPrompts helper.
 */
public class GmAdminRepeatReviewStructureTest {

    private static final Path MANAGER =
            Path.of("src/main/java/com/linyuan/app/groupchat/GroupChatManager.java");
    private static final Path PROMPTS =
            Path.of("src/main/java/com/linyuan/app/groupchat/GmAdminPrompts.java");

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    public void managerDelegatesRepeatReviewText() throws IOException {
        String src = read(MANAGER);
        assertTrue(src.contains("GmAdminPrompts.repeatReviewSystem("));
        assertTrue(src.contains("GmAdminPrompts.repeatReviewUser(who)"));
        assertFalse(src.contains("生成里检测到**退化重复**"));
        assertFalse(src.contains("连续生成循环，请核验并给我处理建议"));
    }

    @Test
    public void helperOwnsRepeatReviewText() throws IOException {
        String src = read(PROMPTS);
        assertTrue(src.contains("static String repeatReviewSystem("));
        assertTrue(src.contains("static String repeatReviewUser("));
        assertTrue(src.contains("生成里检测到**退化重复**"));
        assertTrue(src.contains("propose_member_config"));
    }
}