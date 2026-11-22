package com.linyuan.app.groupchat;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

/** 锁住 r468：反问交互的落库标签与空回复兜底改走 GmClarifyPrompt。 */
public class GmClarifyPromptStructureTest {

    private static final Path MANAGER =
            Path.of("src/main/java/com/linyuan/app/groupchat/GroupChatManager.java");
    private static final Path HELPER =
            Path.of("src/main/java/com/linyuan/app/groupchat/GmClarifyPrompt.java");

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    public void managerDelegatesEveryClarifyText() throws IOException {
        String src = read(MANAGER);
        assertEquals(5, count(src, "GmClarifyPrompt."));
        assertTrue(src.contains("GmClarifyPrompt.emptyReply()"));
        assertTrue(src.contains("GmClarifyPrompt.mine(ask)"));
        assertTrue(src.contains("GmClarifyPrompt.response(reply)"));
        assertFalse(src.contains("（没返回内容）"));
        assertFalse(src.contains("【我的反问】"));
        assertFalse(src.contains("【回应反问】"));
    }

    @Test
    public void helperOwnsEveryClarifyText() throws IOException {
        String src = read(HELPER);
        assertTrue(src.contains("static String emptyReply()"));
        assertTrue(src.contains("static String mine(String ask)"));
        assertTrue(src.contains("static String response(String reply)"));
        assertTrue(src.contains("（没返回内容）"));
        assertTrue(src.contains("【我的反问】"));
        assertTrue(src.contains("【回应反问】"));
        assertFalse(src.contains("import android."));
    }

    private static int count(String s, String needle) {
        int n = 0;
        int at = 0;
        while ((at = s.indexOf(needle, at)) >= 0) {
            n++;
            at += needle.length();
        }
        return n;
    }
}