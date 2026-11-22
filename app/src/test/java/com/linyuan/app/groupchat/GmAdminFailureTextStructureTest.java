package com.linyuan.app.groupchat;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import org.junit.Test;

/**
 * 锁住第 459 轮把管理员回合异常、生成循环核验与接管失败的四段文案搬到 GmAdminFailureText：
 * 管理器只保留调用与落库。
 */
public class GmAdminFailureTextStructureTest {

    private static final String MANAGER = "src/main/java/com/linyuan/app/groupchat/GroupChatManager.java";

    private static final String HELPER = "src/main/java/com/linyuan/app/groupchat/GmAdminFailureText.java";

    private static File find(String rel) {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, rel);
            if (f.isFile()) {
                return f;
            }
            dir = dir.getParentFile();
        }
        fail(rel + " not found from " + new File("").getAbsolutePath());
        return null;
    }

    private static String read(String rel) {
        try {
            return new String(Files.readAllBytes(find(rel).toPath()), StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    @Test
    public void managerDelegatesEveryAdminFailureText() {
        String src = read(MANAGER);
        assertEquals(4, count(src, "GmAdminFailureText."));
        String[] gone = {
            "❌ 出错了：",
            "生成循环，我已核验",
            "反复请求失败（已试 ",
            "但我在尝试分析时也出错了",
        };
        for (String text : gone) {
            assertFalse("GroupChatManager must delegate: " + text, src.contains(text));
        }
    }

    @Test
    public void helperOwnsAllFourTexts() {
        String src = read(HELPER);
        assertFalse(src.contains("android."));
        String[] methods = {
            "static String turnFailed(String err)",
            "static String phantomReviewed(String who, String answer)",
            "static String takeoverReviewed(String who, int attempts, String answer)",
            "static String takeoverAnalysisFailed(String err)",
        };
        for (String method : methods) {
            assertTrue("missing method: " + method, src.contains(method));
        }
        assertTrue(src.contains("❌ 出错了："));
        assertTrue(src.contains("生成循环，我已核验"));
        assertTrue(src.contains("反复请求失败（已试 "));
        assertTrue(src.contains("未知错误"));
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