package com.linyuan.app.groupchat;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

/** 锁住 r469：群聊失败/反馈通知的角色与正文改走 GmNotifyText。 */
public class GmNotifyTextStructureTest {

    private static final Path MANAGER =
            Path.of("src/main/java/com/linyuan/app/groupchat/GroupChatManager.java");
    private static final Path HELPER =
            Path.of("src/main/java/com/linyuan/app/groupchat/GmNotifyText.java");

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    public void managerDelegatesEveryNotifyText() throws IOException {
        String src = read(MANAGER);
        assertEquals(4, count(src, "GmNotifyText."));
        assertTrue(src.contains("GmNotifyText.failureBody(failWhy, cardTip)"));
        assertTrue(src.contains("GmNotifyText.feedbackRole(mem.name, fbCount)"));
        assertTrue(src.contains("GmNotifyText.feedbackBody(fbFirst)"));
        assertTrue(src.contains("GmNotifyText.doneTitle()"));
        assertFalse(src.contains(" 等 \" + fbCount + \" 条反馈"));
        assertFalse(src.contains("在群聊列表点「💬 反馈」查看"));
        assertFalse(src.contains("讨论已结束，回来看结论"));
    }

    @Test
    public void helperOwnsEveryNotifyText() throws IOException {
        String src = read(HELPER);
        assertTrue(src.contains("static String failureBody(String why, String cardTip)"));
        assertTrue(src.contains("static String feedbackRole(String name, int count)"));
        assertTrue(src.contains("static String feedbackBody(String firstTitle)"));
        assertTrue(src.contains("static String doneTitle()"));
        assertTrue(src.contains(" 条反馈"));
        assertTrue(src.contains("在群聊列表点「💬 反馈」查看"));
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