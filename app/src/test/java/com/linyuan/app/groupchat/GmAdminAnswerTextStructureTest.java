package com.linyuan.app.groupchat;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

/** 锁住 r378：管理员回合正文改走 GmAdminAnswerText，管理器只留一行调用。 */
public class GmAdminAnswerTextStructureTest {

    private static final Path MANAGER =
            Path.of("src/main/java/com/linyuan/app/groupchat/GroupChatManager.java");
    private static final Path HELPER =
            Path.of("src/main/java/com/linyuan/app/groupchat/GmAdminAnswerText.java");

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    public void managerDelegatesAndKeepsNoInlineCopy() throws IOException {
        String src = read(MANAGER);
        assertTrue(src.contains("GmAdminAnswerText.choose("));
        assertFalse(src.contains("（管理员没有返回内容）"));
        assertFalse(src.contains("（已暂停：本轮只生成了思考，还没有正文）"));
        assertFalse(src.contains("⏸ （已暂停，内容未生成完）"));
    }

    @Test
    public void helperOwnsAllThreeTexts() throws IOException {
        String src = read(HELPER);
        assertTrue(src.contains("static String choose(String content, String streamed, boolean paused)"));
        assertTrue(src.contains("（管理员没有返回内容）"));
        assertTrue(src.contains("（已暂停：本轮只生成了思考，还没有正文）"));
        assertTrue(src.contains("⏸ （已暂停，内容未生成完）"));
        assertTrue(src.contains("startsWith(\"（已暂停\")"));
        assertFalse(src.contains("import android."));
    }
}