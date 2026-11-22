package com.linyuan.app.groupchat;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

/** 锁住 r381：失败系统消息与异常摘要改走 GmFailureText。 */
public class GmFailureTextStructureTest {

    private static final Path MANAGER =
            Path.of("src/main/java/com/linyuan/app/groupchat/GroupChatManager.java");
    private static final Path HELPER =
            Path.of("src/main/java/com/linyuan/app/groupchat/GmFailureText.java");

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    public void managerDelegatesAndKeepsNoInlineCopy() throws IOException {
        String src = read(MANAGER);
        assertTrue(src.contains("GmFailureText.systemNotice(cur.name, err)"));
        assertTrue(src.contains("GmFailureText.anomalySummary(rateLimited, cooldownSec, retryCount, canAutoRetry)"));
        assertFalse(src.contains("自动重试已用完，转管理员"));
        assertFalse(src.contains("（限流，冷却 "));
        assertFalse(src.contains("\"⚠️ \" + cur.name"));
    }

    @Test
    public void helperOwnsBothTexts() throws IOException {
        String src = read(HELPER);
        assertTrue(src.contains("static String systemNotice(String role, String err)"));
        assertTrue(src.contains("static String anomalySummary(boolean rateLimited, int cooldownSec,"));
        assertTrue(src.contains("⚠️ "));
        assertTrue(src.contains("请求失败"));
        assertTrue(src.contains("（限流，冷却 "));
        assertTrue(src.contains("（非限流）"));
        assertTrue(src.contains("，第 "));
        assertTrue(src.contains("，将自动重试"));
        assertTrue(src.contains("，自动重试已用完，转管理员"));
        assertFalse(src.contains("import android."));
    }
}