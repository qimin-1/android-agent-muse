package com.linyuan.app.groupchat;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

/** 锁住 r389：群聊运行期通知改走 GmRunNotices。 */
public class GmRunNoticesStructureTest {

    private static final Path MANAGER =
            Path.of("src/main/java/com/linyuan/app/groupchat/GroupChatManager.java");
    private static final Path HELPER =
            Path.of("src/main/java/com/linyuan/app/groupchat/GmRunNotices.java");

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    public void managerDelegatesAllRunNotices() throws IOException {
        String src = read(MANAGER);
        assertTrue(src.contains("GmRunNotices.orderNotice("));
        assertTrue(src.contains("GmRunNotices.retryToast(failed, left)"));
        assertTrue(src.contains("GmRunNotices.callSkipped(cur.name, err)"));
        assertTrue(src.contains("GmRunNotices.repeatSummary(res.repeatCount)"));
        assertTrue(src.contains("GmRunNotices.repeatRetry(repeatRetryCount + 1, speakLimits.repeatRetry)"));
        assertFalse(src.contains("本轮有 \" + orders.size()"));
        assertFalse(src.contains("\"已重试：\""));
        assertFalse(src.contains("调用失败，已按「停止」跳过：\" + err"));
        assertFalse(src.contains("生成退化重复：同一片段重复约 \""));
        assertFalse(src.contains("\" 次重跑（参数不变）\""));
    }

    @Test
    public void helperOwnsAllRunNotices() throws IOException {
        String src = read(HELPER);
        assertTrue(src.contains("static String orderNotice(int count, String names)"));
        assertTrue(src.contains("static String retryToast(String failedName, long leftMs)"));
        assertTrue(src.contains("static String callSkipped(String role, String err)"));
        assertTrue(src.contains("static String repeatSummary(int repeatCount)"));
        assertTrue(src.contains("static String repeatRetry(int next, int max)"));
        assertTrue(src.contains("DurationText.cooldown"));
        assertFalse(src.contains("import android."));
    }
}