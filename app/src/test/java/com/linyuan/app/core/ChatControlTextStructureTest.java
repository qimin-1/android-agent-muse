package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

/** 锁住 r412：对话控制提示改走 ChatControlText。 */
public class ChatControlTextStructureTest {

    private static final Path ACTIVITY = Path.of("src/main/java/com/linyuan/app/MainActivity.java");
    /** V3-030：相关实现已外提。 */
    private static final Path EDIT = Path.of("src/main/java/com/linyuan/app/ChatEditResend.java");
    private static final Path HELPER = Path.of("src/main/java/com/linyuan/app/core/ChatControlText.java");

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    public void activityDelegatesChatControlTexts() throws IOException {
        String src = read(ACTIVITY) + read(EDIT);
        assertTrue(src.contains("toast(com.linyuan.app.core.ChatControlText.stoppedGenerating());"));
        assertTrue(src.contains("toast(com.linyuan.app.core.ChatControlText.busyNewChat());"));
        assertTrue(src.contains("statusText.setText(com.linyuan.app.core.ChatControlText.newChatStatus());"));
        assertTrue(src.contains("toast(com.linyuan.app.core.ChatControlText.newChatStarted());"));
        assertEquals(2, count(src, "toast(com.linyuan.app.core.ChatControlText.busyEdit());"));
        assertTrue(src.contains("toast(com.linyuan.app.core.ChatControlText.deleteOldFailed(e.getMessage()));"));

        assertFalse(src.contains("toast(\"已暂停生成\");"));
        assertFalse(src.contains("toast(\"正在生成回复，请稍后再开新对话\");"));
        assertFalse(src.contains("statusText.setText(\"新对话\");"));
        assertFalse(src.contains("toast(\"已开启新对话\");"));
        assertFalse(src.contains("\"正在生成回复，请先停止再编辑\""));
        assertFalse(src.contains("\"删除旧消息失败：\" + e.getMessage()"));
    }

    @Test
    public void helperOwnsChatControlTexts() throws IOException {
        String src = read(HELPER);
        assertTrue(src.contains("public static String stoppedGenerating()"));
        assertTrue(src.contains("public static String busyNewChat()"));
        assertTrue(src.contains("public static String newChatStatus()"));
        assertTrue(src.contains("public static String newChatStarted()"));
        assertTrue(src.contains("public static String busyEdit()"));
        assertTrue(src.contains("public static String deleteOldFailed(String message)"));
        assertTrue(src.contains("已开启新对话"));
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